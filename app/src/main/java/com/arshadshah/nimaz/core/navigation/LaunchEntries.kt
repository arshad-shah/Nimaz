package com.arshadshah.nimaz.core.navigation

import android.content.Intent
import com.arshadshah.nimaz.core.monitoring.AppAnalytics
import com.arshadshah.nimaz.core.util.BootReceiver
import com.arshadshah.nimaz.data.announcement.AnnouncementPayloadMapper
import com.arshadshah.nimaz.data.audio.QuranAudioService
import com.arshadshah.nimaz.domain.model.Announcement
import com.arshadshah.nimaz.domain.model.WorshipReminderType
import com.arshadshah.nimaz.widget.hijricalendar.HijriCalendarWidget

/**
 * Everything an intent that opened (or re-opened) `MainActivity` asks for.
 *
 * Read in one place, as a value, so every entry point's handling can be tested without an
 * activity: a tapped announcement, a prayer notification (which also stops the adhan), the Quran
 * audio notification, a worship reminder, and the Hijri calendar widget. `MainActivity` then does
 * the side effects — stopping playback, looking the announcement up — and `PendingEntryEffects`
 * does the navigating.
 *
 * **A tapped announcement is an id, nothing more.** `MainActivity` is exported — it is the
 * launcher — so *any* installed app can start it with any extras it likes. This used to map the
 * extras to a whole [Announcement] and store it: another app could plant a Home banner with its
 * own title and body, `dismissable=false` and no expiry, pointing at an https link of its
 * choosing. The announcement is now stored only by `NimazMessagingService`, from the FCM delivery
 * itself (which no other app can forge), and a tap is honoured only when its [announcementId]
 * names the announcement that service stored — see [routeForTappedAnnouncement].
 */
data class LaunchEntries(
    val announcementId: String? = null,
    val stopAdhan: Boolean = false,
    val openPlayingSurah: Boolean = false,
    val worshipDestination: Route? = null,
    val openIslamicCalendar: Boolean = false,
) {
    companion object {
        /**
         * Reads [intent] **once**, and strips what it read from it.
         *
         * Returns nothing when [restoring] — `onCreate` with a saved instance state, i.e. a
         * configuration change or a process restore, which re-delivers the intent that opened the
         * activity in the first place — or when the activity was launched from Recents
         * (`FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY`), which replays the original launch intent too.
         * Either used to re-apply it: a rotation re-ran the calendar widget's navigation over
         * wherever the reader had gone since, and re-stopped an adhan that was playing for the
         * next prayer. The consumed extras and action are also removed, so a later `getIntent()`
         * in this process sees a plain launch.
         */
        fun read(
            intent: Intent?,
            mapper: AnnouncementPayloadMapper,
            restoring: Boolean = false,
        ): LaunchEntries {
            if (intent == null || restoring) return LaunchEntries()
            if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return LaunchEntries()

            // A backgrounded FCM tap: the OS copies the message's data onto the launcher intent as
            // string extras. The mapper accepting them is what identifies the shape as ours; the
            // id is all that is kept, because the extras themselves are not trustworthy.
            val announcementId = mapper.fromIntentExtras(intent.extras)?.id
            val worship = WorshipReminderType.fromKey(intent.getStringExtra(BootReceiver.EXTRA_OPEN_WORSHIP))
            return LaunchEntries(
                announcementId = announcementId,
                stopAdhan = intent.getBooleanExtra(BootReceiver.EXTRA_STOP_ADHAN, false),
                openPlayingSurah = intent.action == QuranAudioService.ACTION_OPEN_PLAYING_SURAH,
                worshipDestination = worship?.let(::worshipCardDestination),
                openIslamicCalendar = intent.action == HijriCalendarWidget.ACTION_OPEN_ISLAMIC_CALENDAR,
            ).also {
                it.logOpened()
                strip(intent)
            }
        }

        /** The actions this reads, which are replaced by a plain `MAIN` once consumed. */
        private val CONSUMED_ACTIONS = setOf(
            QuranAudioService.ACTION_OPEN_PLAYING_SURAH,
            HijriCalendarWidget.ACTION_OPEN_ISLAMIC_CALENDAR,
        )

        private fun strip(intent: Intent) {
            intent.removeExtra(BootReceiver.EXTRA_STOP_ADHAN)
            intent.removeExtra(BootReceiver.EXTRA_OPEN_WORSHIP)
            AnnouncementPayloadMapper.PAYLOAD_KEYS.forEach(intent::removeExtra)
            if (intent.action in CONSUMED_ACTIONS) intent.action = Intent.ACTION_MAIN
        }

        /**
         * Where a tapped announcement goes: the route of the announcement the messaging service
         * stored, when — and only when — [tappedId] names it.
         *
         * [stored] is the active announcement (not dismissed, not expired, inside its version
         * window). A tap for anything else — an announcement since replaced or dismissed, or an id
         * some other app made up — opens the app on Home and nothing more. The route is the
         * stored one, never the intent's, so an https link can only ever come from FCM.
         */
        fun routeForTappedAnnouncement(tappedId: String, stored: Announcement?): String? =
            stored?.takeIf { it.id == tappedId }?.route
    }

    private fun logOpened() {
        if (announcementId != null) AppAnalytics.logNotificationOpened(source = "announcement")
        if (stopAdhan) AppAnalytics.logNotificationOpened(source = "prayer_notification")
        if (openPlayingSurah) AppAnalytics.logNotificationOpened(source = "quran_audio")
        if (worshipDestination != null) AppAnalytics.logNotificationOpened(source = "worship_reminder")
        if (openIslamicCalendar) AppAnalytics.logNotificationOpened(source = "hijri_calendar_widget")
    }
}
