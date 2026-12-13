package com.arshadshah.nimaz.core.common

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * The formatting helpers' edges — the arms the happy-path tests never reach.
 *
 * Every one of these is a branch that only fires in a situation a developer does not have: a
 * currency the device has no symbol for, a countdown that has just run out, a widget rendering
 * at 00:00, a Spanish date pattern. They are one line each and none of them is checked anywhere
 * else, which is the combination that lets a wrong one ship.
 *
 * `formatWidgetTime` is the sharpest. Widgets render through Glance, so a throw inside one does
 * not surface as a crash the user can report — the widget just stops updating and keeps showing
 * whatever it last drew. An out-of-range hour reaching `LocalTime.of` would do exactly that,
 * which is why the coercion is there and why it is worth a test.
 */
class FormattingEdgesTest {

    // ---- Widget clock ----

    @Test
    fun `a 12-hour widget time carries no am pm marker, because the grid is too narrow`() {
        val formatted = formatWidgetTime(hour = 13, minute = 5)

        assertThat(formatted).isEqualTo("1:05")
    }

    @Test
    fun `a 24-hour widget time is zero-padded`() {
        assertThat(formatWidgetTime(hour = 5, minute = 5, use24Hour = true)).isEqualTo("05:05")
    }

    @Test
    fun `asking for the marker overrides the bare form`() {
        val withMarker = formatWidgetTime(hour = 13, minute = 5, includeAmPm = true)

        assertThat(withMarker).isNotEqualTo("1:05")
        assertThat(withMarker).contains("1:05")
    }

    @Test
    fun `24-hour wins over the marker, because it has no marker to show`() {
        assertThat(formatWidgetTime(hour = 13, minute = 5, includeAmPm = true, use24Hour = true))
            .isEqualTo("13:05")
    }

    @Test
    fun `midnight and the last minute of the day both render`() {
        assertThat(formatWidgetTime(hour = 0, minute = 0)).isEqualTo("12:00")
        assertThat(formatWidgetTime(hour = 23, minute = 59, use24Hour = true)).isEqualTo("23:59")
    }

    @Test
    fun `an impossible time is clamped rather than thrown`() {
        // A throw inside a Glance widget is not a crash the user can report — the widget simply
        // stops updating and keeps showing whatever it last drew.
        assertThat(formatWidgetTime(hour = 99, minute = 99, use24Hour = true)).isEqualTo("23:59")
        assertThat(formatWidgetTime(hour = -5, minute = -5, use24Hour = true)).isEqualTo("00:00")
    }

    // ---- Widget countdown ----
    //
    // D8: the widgets redraw about once a minute, so a seconds figure ("14m 37s") sat still and
    // was wrong by up to a minute. The countdown is whole minutes, rounded **up**, so it never
    // claims less time than is left: it cannot say "0m" while a prayer is still ahead.
    //
    // The words are the caller's (the widgets read them from their strings in each language);
    // these use the English set so the arithmetic reads plainly.

    /** The widget's path: whole seconds left, decomposed, then written in [units]. */
    private fun widgetCountdown(totalSeconds: Long, units: CountdownUnits) =
        formatMinuteCountdown(countdownOf(totalSeconds.seconds), units)

    // #726: the widget and the in-app minute countdowns rounded differently ("2h 6m" against
    // "2 h 5 m", and "0 m" in the app's last minute). Both now read [minuteCountdown], so the
    // shape each surface shows for the same time left is one decision.
    @Test
    fun `every minute countdown takes its shape from one rule`() {
        assertThat(minuteCountdown(countdownOf(59.seconds))).isEqualTo(MinuteCountdown.UnderAMinute)
        assertThat(minuteCountdown(countdownOf(60.seconds))).isEqualTo(MinuteCountdown.Minutes(1))
        assertThat(minuteCountdown(countdownOf(2.hours + 5.minutes + 30.seconds)))
            .isEqualTo(MinuteCountdown.HoursAndMinutes(2, 6))
        assertThat(minuteCountdown(CountdownParts.ZERO)).isEqualTo(MinuteCountdown.Elapsed)

        assertThat(widgetCountdown(59, English)).isEqualTo("<1m")
        assertThat(widgetCountdown(60, English)).isEqualTo("1m")
        assertThat(widgetCountdown(2 * 3600 + 5 * 60 + 30, English)).isEqualTo("2h 6m")
    }

    private object English : CountdownUnits {
        override fun hoursAndMinutes(hours: Long, minutes: Long) = "${hours}h ${minutes}m"
        override fun minutes(minutes: Long) = "${minutes}m"
        override val underAMinute = "<1m"
    }

    private object German : CountdownUnits {
        override fun hoursAndMinutes(hours: Long, minutes: Long) = "$hours Std. $minutes Min."
        override fun minutes(minutes: Long) = "$minutes Min."
        override val underAMinute = "<1 Min."
    }

    @Test
    fun `a countdown is written in the units it is given`() {
        assertThat(widgetCountdown(2 * 3600 + 5 * 60, German)).isEqualTo("2 Std. 5 Min.")
        assertThat(widgetCountdown(14 * 60, German)).isEqualTo("14 Min.")
        assertThat(widgetCountdown(30, German)).isEqualTo("<1 Min.")
        // The dash is not a word, so it does not change with the language.
        assertThat(widgetCountdown(0, German)).isEqualTo("—")
    }

    @Test
    fun `a countdown over an hour shows hours and minutes, rounded up`() {
        assertThat(widgetCountdown(2 * 3600 + 30 * 60 + 15, English)).isEqualTo("2h 31m")
        assertThat(widgetCountdown(2 * 3600 + 5 * 60, English)).isEqualTo("2h 5m")
    }

    @Test
    fun `a countdown under an hour shows minutes alone, rounded up`() {
        assertThat(widgetCountdown(15 * 60 + 42, English)).isEqualTo("16m")
        assertThat(widgetCountdown(14 * 60, English)).isEqualTo("14m")
    }

    @Test
    fun `a countdown never shows seconds`() {
        listOf(1L, 30L, 59L, 61L, 15L * 60 + 42, 3599L, 2L * 3600 + 15).forEach {
            assertThat(widgetCountdown(it, English)).doesNotContain("s")
        }
    }

    @Test
    fun `a countdown under a minute reads less than a minute, never zero`() {
        assertThat(widgetCountdown(30, English)).isEqualTo("<1m")
        assertThat(widgetCountdown(1, English)).isEqualTo("<1m")
        assertThat(widgetCountdown(59, English)).isEqualTo("<1m")
    }

    @Test
    fun `a countdown that has run out shows a dash, not a zero or a negative`() {
        assertThat(widgetCountdown(0, English)).isEqualTo("—")
        assertThat(widgetCountdown(-90, English)).isEqualTo("—")
    }

    @Test
    fun `the boundaries between the shapes fall the right way`() {
        assertThat(widgetCountdown(3600, English)).isEqualTo("1h 0m")
        assertThat(widgetCountdown(3599, English)).isEqualTo("1h 0m")
        assertThat(widgetCountdown(3540, English)).isEqualTo("59m")
        assertThat(widgetCountdown(61, English)).isEqualTo("2m")
        assertThat(widgetCountdown(60, English)).isEqualTo("1m")
        assertThat(widgetCountdown(59, English)).isEqualTo("<1m")
    }

    // ---- Countdown decomposition ----

    @Test
    fun `the lead unit is the coarsest one that is not zero`() {
        // It drives which units a renderer shows, so an hour-long wait must not read as minutes.
        assertThat(countdownOf(2.hours).leadUnit).isEqualTo(CountdownUnit.HOURS)
        assertThat(countdownOf(20.minutes).leadUnit).isEqualTo(CountdownUnit.MINUTES)
        assertThat(countdownOf(20.seconds).leadUnit).isEqualTo(CountdownUnit.SECONDS)
    }

    @Test
    fun `an elapsed countdown leads with seconds rather than nothing`() {
        assertThat(CountdownParts.ZERO.leadUnit).isEqualTo(CountdownUnit.SECONDS)
        assertThat(CountdownParts.ZERO.elapsed).isTrue()
    }

    @Test
    fun `the parts add back up to the duration they came from`() {
        val parts = countdownOf(2.hours + 30.minutes + 15.seconds)

        assertThat(parts.totalSeconds).isEqualTo(2 * 3600 + 30 * 60 + 15)
    }

    @Test
    fun `a duration that has just elapsed clamps rather than going negative`() {
        // The `isPassed` check and the render happen at different points in a frame, so an
        // instant can elapse between them.
        assertThat(countdownOf((-1).seconds)).isEqualTo(CountdownParts.ZERO)
    }

    // ---- Currency ----

    @Test
    fun `a currency the device knows renders its symbol`() {
        assertThat(currencySymbolOf("USD")).isNotEmpty()
        assertThat(currencyLabel("USD")).contains("(")
    }

    @Test
    fun `a code that is not a currency renders as itself rather than throwing`() {
        // The picker is fed ISO codes from settings, which a restored backup can carry from a
        // build that knew more of them than this device does.
        assertThat(currencySymbolOf("NOTACODE")).isEqualTo("NOTACODE")
        assertThat(currencyLabel("NOTACODE")).isEqualTo("NOTACODE")
    }

    @Test
    fun `a currency with no symbol on this device is not written twice`() {
        // `Currency` returns the code as the symbol when it has none, and "Cayman Islands Dollar
        // (KYD)" is the shape that gets avoided.
        val label = currencyLabel("KYD")

        if (currencySymbolOf("KYD") == "KYD") {
            assertThat(label).doesNotContain("(KYD)")
        } else {
            assertThat(label).contains("(")
        }
    }

    @Test
    fun `grouped numbers carry their separators`() {
        val grouped = formatGrouped(1_234_567)

        assertThat(grouped).isNotEqualTo("1234567")
        assertThat(grouped.filter { it.isDigit() }).hasLength(7)
    }

    @Test
    fun `zero and a negative both format`() {
        assertThat(formatGrouped(0)).isEqualTo("0")
        assertThat(formatGrouped(-1000)).contains("1")
    }

    // ---- Date patterns ----

    @Test
    fun `every date shape renders for a fixed date`() {
        val date = LocalDate.of(2026, 3, 20)

        assertThat(date.formatFullDate(Locale.UK)).isNotEmpty()
        assertThat(date.formatLongDate(Locale.UK)).isNotEmpty()
        assertThat(date.formatMediumDate(Locale.UK)).isNotEmpty()
        assertThat(date.formatMonthYear(Locale.UK)).isNotEmpty()
        assertThat(date.formatDayMonth(Locale.UK)).isNotEmpty()
        assertThat(date.formatWeekdayDayMonth(Locale.UK)).isNotEmpty()
        assertThat(YearMonth.of(2026, 3).formatMonthYear(Locale.UK)).isNotEmpty()
    }

    @Test
    fun `each shape is asked without a locale too, taking the device's`() {
        // The default-argument overloads are what every call site actually uses.
        val date = LocalDate.of(2026, 3, 20)

        assertThat(date.formatLongDate()).isNotEmpty()
        assertThat(date.formatMediumDate()).isNotEmpty()
        assertThat(date.formatMonthYear()).isNotEmpty()
        assertThat(date.formatDayMonth()).isNotEmpty()
        assertThat(date.formatWeekdayDayMonth()).isNotEmpty()
        assertThat(YearMonth.of(2026, 3).formatMonthYear()).isNotEmpty()
    }

    @Test
    fun `a locale whose pattern quotes literals keeps them as words`() {
        // Spanish writes "d 'de' MMMM 'de' y"; treating that quoted `d` as a day field mangles it.
        val spanish = LocalDate.of(2026, 3, 20).formatLongDate(Locale.forLanguageTag("es"))

        assertThat(spanish).contains("de")
        assertThat(spanish).contains("2026")
    }

    @Test
    fun `a day-and-month shape drops the year, whatever the locale writes`() {
        val date = LocalDate.of(2026, 3, 20)

        assertThat(date.formatDayMonth(Locale.UK)).doesNotContain("2026")
        assertThat(date.formatDayMonth(Locale.US)).doesNotContain("2026")
        assertThat(date.formatDayMonth(Locale.forLanguageTag("es"))).doesNotContain("2026")
    }

    @Test
    fun `midnight of a date is the same instant whichever way it is asked`() {
        val date = LocalDate.of(2026, 3, 20)

        assertThat(date.toUtcMidnightMillis()).isEqualTo(date.toEpochDay() * 86_400_000L)
    }
}
