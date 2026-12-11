package com.arshadshah.nimaz.core.util

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class NotificationContentHelperTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    // ── getPrayerTitle ──────────────────────────────────────────────

    @Test
    fun `getPrayerTitle returns the prayer name`() {
        assertThat(NotificationContentHelper.getPrayerTitle(context, "FAJR")).isEqualTo("Fajr")
        assertThat(NotificationContentHelper.getPrayerTitle(context, "ISHA")).isEqualTo("Isha")
    }

    @Test
    fun `getPrayerTitle appends the time when provided`() {
        val title = NotificationContentHelper.getPrayerTitle(context, "FAJR", "5:30 AM")
        assertThat(title).isEqualTo("Fajr · 5:30 AM")
    }

    // ── displayPrayerTime (#695) ────────────────────────────────────

    @Test
    fun `the scheduler's ISO extra is shown as a clock time, not as ISO text`() {
        // What the scheduler really stores: LocalDateTime.toString(), seconds and millis included.
        val stored = java.time.LocalDateTime.of(2026, 12, 11, 12, 47, 13, 512_000_000).toString()

        assertThat(NotificationContentHelper.displayPrayerTime(stored, use24Hour = true))
            .isEqualTo("12:47")
        assertThat(NotificationContentHelper.displayPrayerTime(stored, use24Hour = false))
            .startsWith("12:47")
        assertThat(NotificationContentHelper.displayPrayerTime(stored, use24Hour = false))
            .doesNotContain("2026")
    }

    @Test
    fun `an already human-readable time is left as it is`() {
        // The "test all notifications" action sends display strings, not ISO.
        assertThat(NotificationContentHelper.displayPrayerTime("05:30 AM", use24Hour = true))
            .isEqualTo("05:30 AM")
        assertThat(NotificationContentHelper.displayPrayerTime("", use24Hour = true)).isEmpty()
    }

    @Test
    fun `getPrayerTitle is case insensitive`() {
        assertThat(NotificationContentHelper.getPrayerTitle(context, "fajr")).isEqualTo("Fajr")
    }

    @Test
    fun `getPrayerTitle title-cases an unknown prayer`() {
        val title = NotificationContentHelper.getPrayerTitle(context, "UNKNOWN")
        assertThat(title).isEqualTo("Unknown")
    }

    // ── getPrayerMessage ────────────────────────────────────────────

    @Test
    fun `getPrayerMessage returns non-empty string for all prayers`() {
        val prayers = listOf("FAJR", "SUNRISE", "DHUHR", "ASR", "MAGHRIB", "ISHA")
        for (prayer in prayers) {
            val message = NotificationContentHelper.getPrayerMessage(context, prayer)
            assertThat(message).isNotEmpty()
        }
    }

    @Test
    fun `getPrayerMessage returns fallback for unknown prayer`() {
        val message = NotificationContentHelper.getPrayerMessage(context, "TAHAJJUD")
        assertThat(message).isEqualTo("It's time for Tahajjud prayer.")
    }

    // ── getShortMessage ─────────────────────────────────────────────

    @Test
    fun `getShortMessage returns non-empty string for all prayers`() {
        val prayers = listOf("FAJR", "SUNRISE", "DHUHR", "ASR", "MAGHRIB", "ISHA")
        for (prayer in prayers) {
            val message = NotificationContentHelper.getShortMessage(context, prayer)
            assertThat(message).isNotEmpty()
        }
    }

    @Test
    fun `getShortMessage returns deterministic values`() {
        // Short messages are not randomized - they should be stable
        val first = NotificationContentHelper.getShortMessage(context, "FAJR")
        val second = NotificationContentHelper.getShortMessage(context, "FAJR")
        assertThat(first).isEqualTo(second)
    }

    @Test
    fun `getShortMessage returns fallback for unknown prayer`() {
        val message = NotificationContentHelper.getShortMessage(context, "WITR")
        assertThat(message).isEqualTo("It's time for Witr prayer.")
    }

    // ── getPreReminderTitle / getPreReminderMessage ─────────────────

    @Test
    fun `getPreReminderTitle includes prayer name and minutes`() {
        val title = NotificationContentHelper.getPreReminderTitle(context, "Fajr", 15)
        assertThat(title).isEqualTo("Fajr in 15 minutes")
    }

    @Test
    fun `getPreReminderMessage returns non-empty string`() {
        val message = NotificationContentHelper.getPreReminderMessage(context, "Fajr")
        assertThat(message).isNotEmpty()
    }

    // ── getDailySummaryContent ───────────────────────────────────────

    @Test
    fun `getDailySummaryContent all prayers completed is positive`() {
        val summary = NotificationContentHelper.getDailySummaryContent(
            context = context,
            prayedCount = 5,
            missedCount = 0,
            missedPrayers = emptyList()
        )
        assertThat(summary.isPositive).isTrue()
        assertThat(summary.title).containsMatch("(?i)all.*complete")
    }

    @Test
    fun `getDailySummaryContent all prayers missed is not positive`() {
        val summary = NotificationContentHelper.getDailySummaryContent(
            context = context,
            prayedCount = 0,
            missedCount = 5,
            missedPrayers = listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha")
        )
        assertThat(summary.isPositive).isFalse()
    }

    @Test
    fun `getDailySummaryContent some prayers missed shows count`() {
        val summary = NotificationContentHelper.getDailySummaryContent(
            context = context,
            prayedCount = 3,
            missedCount = 2,
            missedPrayers = listOf("Fajr", "Isha")
        )
        assertThat(summary.isPositive).isTrue() // 3 > 2
        assertThat(summary.message).contains("3 of 5")
    }

    @Test
    fun `getDailySummaryContent more missed than prayed is not positive`() {
        val summary = NotificationContentHelper.getDailySummaryContent(
            context = context,
            prayedCount = 1,
            missedCount = 4,
            missedPrayers = listOf("Fajr", "Dhuhr", "Asr", "Maghrib")
        )
        assertThat(summary.isPositive).isFalse()
    }

    @Test
    fun `getDailySummaryContent bigText includes missed prayer names`() {
        val summary = NotificationContentHelper.getDailySummaryContent(
            context = context,
            prayedCount = 3,
            missedCount = 2,
            missedPrayers = listOf("Fajr", "Isha")
        )
        assertThat(summary.bigText).contains("Fajr")
        assertThat(summary.bigText).contains("Isha")
    }

    // ── getTimeBasedGreeting ────────────────────────────────────────

    private fun at(hour: Int, minute: Int = 0): () -> java.time.Clock {
        val zone = java.time.ZoneId.of("Europe/London")
        val fixed = java.time.Clock.fixed(
            java.time.LocalDate.of(2026, 10, 14).atTime(hour, minute).atZone(zone).toInstant(),
            zone,
        )
        return { fixed }
    }

    @Test
    fun `the greeting follows the hour, at each boundary`() {
        fun greetingAt(hour: Int, minute: Int = 0) =
            NotificationContentHelper.getTimeBasedGreeting(context, at(hour, minute))
        fun s(id: Int) = context.getString(id)

        assertThat(greetingAt(5, 59)).isEqualTo(s(com.arshadshah.nimaz.core.ui.R.string.notif_greeting_predawn))
        assertThat(greetingAt(6)).isEqualTo(s(com.arshadshah.nimaz.core.ui.R.string.notif_greeting_morning))
        assertThat(greetingAt(11, 59)).isEqualTo(s(com.arshadshah.nimaz.core.ui.R.string.notif_greeting_morning))
        assertThat(greetingAt(12)).isEqualTo(s(com.arshadshah.nimaz.core.ui.R.string.notif_greeting_afternoon))
        assertThat(greetingAt(17)).isEqualTo(s(com.arshadshah.nimaz.core.ui.R.string.notif_greeting_evening))
        assertThat(greetingAt(20)).isEqualTo(s(com.arshadshah.nimaz.core.ui.R.string.notif_greeting_night))
    }

    // ── Language (D10) ──────────────────────────────────────────────

    @Test
    @Config(qualifiers = "tr")
    fun `the title names the prayer in the device language`() {
        assertThat(NotificationContentHelper.getPrayerTitle(context, "FAJR", "05:30"))
            .isEqualTo("Sabah · 05:30")
    }

    @Test
    @Config(qualifiers = "de")
    fun `the reflection under a prayer notification is in the device language`() {
        val german = context.resources
            .getStringArray(com.arshadshah.nimaz.core.ui.R.array.notif_reflections_fajr).toList()
        assertThat(german.first()).startsWith("„Das Gebet")
        assertThat(german).contains(NotificationContentHelper.getPrayerMessage(context, "FAJR"))
    }

    @Test
    @Config(qualifiers = "de")
    fun `the daily summary's expanded text follows the device language`() {
        val summary = NotificationContentHelper.getDailySummaryContent(
            context = context,
            prayedCount = 3,
            missedCount = 2,
            missedPrayers = listOf("Fajr", "Isha")
        )
        assertThat(summary.bigText).contains("Heutiger Fortschritt: 3/5 Gebete")
        assertThat(summary.bigText).contains("Versäumt: Fajr, Isha")
    }

    @Test
    @Config(qualifiers = "tr")
    fun `the summary's encouragement line is in the device language`() {
        val summary = NotificationContentHelper.getDailySummaryContent(
            context = context, prayedCount = 5, missedCount = 0, missedPrayers = emptyList(),
        )
        val turkish = listOf(
            "Maşallah! Bugün bütün namazlarınızı kıldınız.",
            "Elhamdülillah! Mükemmel bir namaz günü.",
            "Tebrikler! Bugün 5 vakit namazın hepsi kılındı.",
            "Allah namazlarını koruyanlardan razıdır.",
            "Barekallahu fik! Bugün görevinizi yerine getirdiniz.",
        )
        assertThat(turkish).contains(summary.message)
    }
}
