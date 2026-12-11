package com.arshadshah.nimaz.data.announcement

import android.content.Intent
import com.arshadshah.nimaz.domain.model.Announcement
import com.arshadshah.nimaz.domain.repository.AnnouncementRepository
import com.google.firebase.messaging.RemoteMessage
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * An FCM message arriving — in the foreground or, since the store moved into `handleIntent`, in
 * the background too, where `onMessageReceived` is never called.
 *
 * It runs headless — no screen, no one to see a failure — so what is pinned is that a valid
 * payload is stored for the Home banner, an invalid one is dropped quietly, and a failing store
 * is reported rather than thrown into the Firebase callback.
 */
@RunWith(RobolectricTestRunner::class)
class NimazMessagingServiceTest {

    private val repository = mockk<AnnouncementRepository>(relaxed = true)

    private fun service() = NimazMessagingService().also {
        it.repository = repository
        it.mapper = AnnouncementPayloadMapper()
    }

    private fun message(data: Map<String, String>) =
        RemoteMessage.Builder("nimaz@fcm.googleapis.com").setData(data).build()

    /** A delivery as the SDK hands it to the service: the data keys as string extras. */
    private fun delivery(data: Map<String, String>, action: String = NimazMessagingService.ACTION_RECEIVE) =
        Intent(action).apply {
            putExtra("google.message_id", "0:1")
            putExtra("from", "/topics/announcements")
            data.forEach { (k, v) -> putExtra(k, v) }
        }

    private val valid = mapOf(
        "id" to "ramadan-2027",
        "type" to "feature",
        "title" to "Ramadan is near",
        "body" to "Set your suhoor reminder",
        "route" to "settings/worship",
    )

    @Test
    fun `a valid announcement is stored for the home banner`() {
        service().storeDelivered(delivery(valid))

        coVerify { repository.setAnnouncement(match<Announcement> { it.id == "ramadan-2027" && it.route == "settings/worship" }) }
    }

    @Test
    fun `a payload that is not an announcement is dropped`() {
        service().storeDelivered(delivery(mapOf("id" to "x")))

        coVerify(exactly = 0) { repository.setAnnouncement(any()) }
    }

    @Test
    fun `a store that fails is reported, not thrown into the callback`() {
        coEvery { repository.setAnnouncement(any()) } throws IllegalStateException("disk full")

        service().storeDelivered(delivery(valid))
    }

    @Test
    fun `an intent that is not a message delivery stores nothing`() {
        service().storeDelivered(delivery(valid, action = "com.google.firebase.messaging.NEW_TOKEN"))

        coVerify(exactly = 0) { repository.setAnnouncement(any()) }
    }

    /**
     * The foreground callback must not store a second time — the delivery already has. Two writes
     * of the same value were harmless, but the store has exactly one entry point now, and this
     * pins it there.
     */
    @Test
    fun `the foreground callback stores nothing of its own`() {
        service().onMessageReceived(message(valid))

        coVerify(exactly = 0) { repository.setAnnouncement(any()) }
    }

    @Test
    fun `a rotated token is noted and nothing more`() {
        service().onNewToken("token")
    }
}
