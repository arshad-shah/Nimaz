package com.arshadshah.nimaz.data.announcement

import android.content.Intent
import android.util.Log
import com.arshadshah.nimaz.core.monitoring.AppAnalytics
import com.arshadshah.nimaz.core.monitoring.CrashReporter
import com.arshadshah.nimaz.domain.repository.AnnouncementRepository
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.runBlocking
import javax.inject.Inject

/**
 * Receives FCM announcement messages (topic broadcast, sent from the Firebase
 * console) and is **the only place an announcement is stored**.
 *
 * It stores from [handleIntent], not `onMessageReceived`. For notification+data
 * messages `onMessageReceived` fires only while the app is in the FOREGROUND —
 * backgrounded or killed, the SDK posts the tray notification itself and never
 * calls it. Every delivery does pass through `handleIntent`, though, in the app's
 * own process, before the SDK decides which of the two to do. Storing there means
 * the banner is waiting whether or not the notification is tapped, and it means
 * `MainActivity` never has to store anything from a tap intent — which it must not,
 * because it is exported and any app can send it those extras (see `LaunchEntries`).
 *
 * The intent is trustworthy because of how it gets here: the service is not
 * exported, and the SDK's receiver that forwards to it is guarded by the
 * `com.google.android.c2dm.permission.SEND` permission only Google Play services
 * holds.
 *
 * Parse-and-write only: FCM allows a short execution window here, so no
 * network or heavy work. No system notification is posted for foreground
 * receipt — the Home banner is the surface.
 */
@AndroidEntryPoint
class NimazMessagingService : FirebaseMessagingService() {

    @Inject
    lateinit var repository: AnnouncementRepository

    @Inject
    lateinit var mapper: AnnouncementPayloadMapper

    override fun handleIntent(intent: Intent) {
        storeDelivered(intent)
        super.handleIntent(intent)
    }

    /**
     * Stores the announcement in an FCM delivery, foreground or background alike. Anything that
     * is not a message delivery (a token refresh, a notification-open event) is ignored.
     */
    internal fun storeDelivered(intent: Intent) {
        if (intent.action != ACTION_RECEIVE) return
        // This runs headless: an uncaught throw here is invisible, so report it.
        try {
            val announcement = mapper.fromIntentExtras(intent.extras) ?: return
            // Blocking keeps the write inside the callback's execution window — and ahead of the
            // tray notification the SDK posts next, so a tap always finds it stored. A DataStore
            // edit is a fast local disk write.
            runBlocking { repository.setAnnouncement(announcement) }
        } catch (e: Exception) {
            CrashReporter.recordException(e)
            AppAnalytics.logError("announcements", e.javaClass.simpleName, e.message)
        }
    }

    /** Nothing to do: [handleIntent] already stored the message before the SDK got here. */
    override fun onMessageReceived(message: RemoteMessage) = Unit

    override fun onNewToken(token: String) {
        // Topic broadcast only — tokens are never stored or sent anywhere.
        Log.d(TAG, "FCM registration token rotated")
    }

    internal companion object {
        const val TAG = "NimazMessagingService"

        /** The action FCM delivers every message with. */
        const val ACTION_RECEIVE = "com.google.android.c2dm.intent.RECEIVE"
    }
}
