package com.arshadshah.nimaz.core.navigation

import android.content.Intent
import com.arshadshah.nimaz.core.util.BootReceiver
import com.arshadshah.nimaz.data.announcement.AnnouncementPayloadMapper
import com.arshadshah.nimaz.data.audio.QuranAudioService
import com.arshadshah.nimaz.domain.model.Announcement
import com.arshadshah.nimaz.domain.model.AnnouncementType
import com.arshadshah.nimaz.widget.hijricalendar.HijriCalendarWidget
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * What an intent that opens the app is asking for, read without an activity.
 *
 * Each entry point is its own shape of intent — extras copied by the OS from an FCM message, a
 * flag on the prayer notification, an action on the audio notification and the calendar widget,
 * the reminder's type on a worship notification — and each has to be recognised as itself and
 * nothing else, or a notification opens the wrong thing or nothing.
 */
@RunWith(RobolectricTestRunner::class)
class LaunchEntriesTest {

    private val mapper = AnnouncementPayloadMapper()

    private fun read(intent: Intent?) = LaunchEntries.read(intent, mapper)

    @Test
    fun `no intent, or a plain launch, asks for nothing`() {
        assertThat(read(null)).isEqualTo(LaunchEntries())
        assertThat(read(Intent(Intent.ACTION_MAIN))).isEqualTo(LaunchEntries())
    }

    private fun announcementIntent(id: String = "eid", route: String = "calendar") = Intent().apply {
        putExtra("id", id)
        putExtra("type", "feature")
        putExtra("title", "Eid Mubarak")
        putExtra("body", "From all of us")
        putExtra("route", route)
    }

    private fun stored(id: String = "eid", route: String? = "calendar") = Announcement(
        id = id,
        type = AnnouncementType.FEATURE,
        title = "Eid Mubarak",
        body = "From all of us",
        route = route,
    )

    @Test
    fun `a tapped announcement carries its id and nothing else from the intent`() {
        assertThat(read(announcementIntent()).announcementId).isEqualTo("eid")
    }

    /**
     * MainActivity is exported: any installed app can start it with these extras. A tap is
     * honoured only for the announcement the messaging service stored, and only with *that*
     * announcement's route — so a planted intent can neither show a banner nor open a link.
     */
    @Test
    fun `a tap goes where the stored announcement says, never where the intent says`() {
        assertThat(LaunchEntries.routeForTappedAnnouncement("eid", stored())).isEqualTo("calendar")
        assertThat(LaunchEntries.routeForTappedAnnouncement("eid", stored(route = null))).isNull()
    }

    @Test
    fun `a tap naming an announcement that was never delivered goes nowhere`() {
        val planted = read(announcementIntent(id = "phish", route = "https://evil.example"))

        assertThat(LaunchEntries.routeForTappedAnnouncement(planted.announcementId!!, stored()))
            .isNull()
        assertThat(LaunchEntries.routeForTappedAnnouncement(planted.announcementId!!, null))
            .isNull()
    }

    @Test
    fun `an intent is read once — re-reading it asks for nothing`() {
        val intent = Intent(HijriCalendarWidget.ACTION_OPEN_ISLAMIC_CALENDAR).apply {
            putExtra(BootReceiver.EXTRA_STOP_ADHAN, true)
            putExtras(announcementIntent())
        }

        val first = read(intent)
        assertThat(first.openIslamicCalendar).isTrue()
        assertThat(first.stopAdhan).isTrue()
        assertThat(first.announcementId).isEqualTo("eid")

        assertThat(read(intent)).isEqualTo(LaunchEntries())
    }

    @Test
    fun `a configuration change re-delivering the opening intent asks for nothing`() {
        val intent = Intent(HijriCalendarWidget.ACTION_OPEN_ISLAMIC_CALENDAR)

        assertThat(LaunchEntries.read(intent, mapper, restoring = true)).isEqualTo(LaunchEntries())
        // …and it is still there for a genuine first read.
        assertThat(read(intent).openIslamicCalendar).isTrue()
    }

    @Test
    fun `a launch from recents replays nothing`() {
        val intent = Intent(HijriCalendarWidget.ACTION_OPEN_ISLAMIC_CALENDAR)
            .putExtra(BootReceiver.EXTRA_STOP_ADHAN, true)
            .addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)

        assertThat(read(intent)).isEqualTo(LaunchEntries())
    }

    @Test
    fun `a prayer notification stops the adhan`() {
        assertThat(read(Intent().putExtra(BootReceiver.EXTRA_STOP_ADHAN, true)).stopAdhan).isTrue()
    }

    @Test
    fun `the quran audio notification asks for the playing surah`() {
        assertThat(read(Intent(QuranAudioService.ACTION_OPEN_PLAYING_SURAH)).openPlayingSurah).isTrue()
    }

    @Test
    fun `the calendar widget asks for the calendar`() {
        assertThat(read(Intent(HijriCalendarWidget.ACTION_OPEN_ISLAMIC_CALENDAR)).openIslamicCalendar)
            .isTrue()
    }

    @Test
    fun `a worship reminder resolves to its destination, once`() {
        val intent = Intent().putExtra(BootReceiver.EXTRA_OPEN_WORSHIP, "tahajjud")

        assertThat(read(intent).worshipDestination).isEqualTo(Route.NightWorship)
        // Consumed: the same intent re-delivered on a configuration change navigates nowhere.
        assertThat(read(intent).worshipDestination).isNull()
    }

    @Test
    fun `an unknown worship key resolves to nothing`() {
        assertThat(read(Intent().putExtra(BootReceiver.EXTRA_OPEN_WORSHIP, "nope")).worshipDestination)
            .isNull()
    }
}
