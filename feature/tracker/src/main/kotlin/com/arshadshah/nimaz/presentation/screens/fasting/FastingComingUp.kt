package com.arshadshah.nimaz.presentation.screens.fasting

import android.content.res.Configuration
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.calendar.HijriDateCalculator
import com.arshadshah.nimaz.core.common.formatDayMonth
import com.arshadshah.nimaz.domain.model.FastRecord
import com.arshadshah.nimaz.domain.model.FastStatus
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadge
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuDivider
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuGroup
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuItem
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * One upcoming fast worth knowing about.
 *
 * @param whenLabel already resolved to "Today" / "Tomorrow" / "in 4 days" / a date, because the
 *   phrasing needs `stringResource` and this is built inside composition anyway.
 * @param canLog whether the day has arrived. Only then is the row a control: tapping it selects
 *   the day, and the day card is where it is logged. A future day is a reminder with nothing to
 *   tap — an older card logged next Monday as fasted from a tap, with no way back.
 */
data class ComingUpFast(
    val whenLabel: String,
    val name: String,
    val why: String,
    val date: LocalDate,
    val isLogged: Boolean,
    val canLog: Boolean,
)

/**
 * The upcoming voluntary fasts: the weekly sunnah days, Ayyām al-Bīḍ, and the nearest occurrences
 * of the fixed Hijri ones.
 *
 * The derivation is **moved unchanged** from the old `RecommendedFastsSection`. The redesign
 * rewrites how these are presented, not which days they are — changing the Hijri arithmetic in the
 * same commit as the layout would make any regression impossible to attribute.
 *
 * @param daysUntilAyyamAlBeed counted by the ViewModel, which is where the clock and the user's
 *   Hijri offset both live. Computing it here would read the clock at composition and ignore the
 *   offset, which is the bug it was moved out of this file to fix.
 */
@Composable
fun rememberComingUpFasts(
    records: List<FastRecord>,
    daysUntilAyyamAlBeed: Int,
    today: LocalDate,
): List<ComingUpFast> {
    val todayText = stringResource(R.string.fasting_today)
    val tomorrowText = stringResource(R.string.fasting_tomorrow)

    val fastedDates = remember(records) {
        records.filter { it.status == FastStatus.FASTED }
            .map { LocalDate.ofEpochDay(it.date / MILLIS_PER_DAY) }
            .toSet()
    }

    val nextMonday = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY))
    val mondayText = if (nextMonday == today) todayText else stringResource(
        R.string.fasting_next_format,
        nextMonday.formatDayMonth()
    )

    val nextThursday = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.THURSDAY))
    val thursdayText = if (nextThursday == today) todayText else stringResource(
        R.string.fasting_next_format,
        nextThursday.formatDayMonth()
    )

    val ayyamText = when {
        daysUntilAyyamAlBeed == 0 -> todayText
        daysUntilAyyamAlBeed == 1 -> tomorrowText
        else -> pluralStringResource(
            R.plurals.fasting_in_days_format,
            daysUntilAyyamAlBeed,
            daysUntilAyyamAlBeed
        )
    }

    val ayyamDate = remember(today) { nextAyyamAlBeed(today) }

    val sunnahDesc = stringResource(R.string.fasting_sunnah_desc)
    val mondayName = stringResource(R.string.fasting_monday)
    val thursdayName = stringResource(R.string.fasting_thursday)
    val ayyamName = stringResource(R.string.fasting_ayyam_al_beed)
    val ayyamDesc = stringResource(R.string.fasting_ayyam_desc)

    val ashuraName = stringResource(R.string.fasting_event_ashura_name)
    val ashuraDesc = stringResource(R.string.fasting_event_ashura_description)
    val arafahName = stringResource(R.string.fasting_event_arafah_name)
    val arafahDesc = stringResource(R.string.fasting_event_arafah_description)
    val shawwalName = stringResource(R.string.fasting_event_shawwal_name)
    val shawwalDesc = stringResource(R.string.fasting_event_shawwal_description)
    val midShabanName = stringResource(R.string.fasting_event_mid_shaban_name)
    val midShabanDesc = stringResource(R.string.fasting_event_mid_shaban_description)

    val hijriToday = remember(today) { HijriDateCalculator.toHijri(today) }
    val islamicFasts = remember(hijriToday.year, today) {
        val events = HijriDateCalculator.getIslamicEvents(hijriToday.year) +
                HijriDateCalculator.getIslamicEvents(hijriToday.year + 1)

        buildList {
            // Events span two Hijri years, so keep only the nearest upcoming occurrence of each
            // — otherwise the same day appears twice.
            events.filter { it.name == "Day of Ashura" }
                .map { it.toGregorianDate() }
                .filter { !it.isBefore(today) }
                .minOrNull()
                ?.let { add(Triple(ashuraName, it, ashuraDesc)) }

            events.filter { it.name == "Day of Arafah" }
                .map { it.toGregorianDate() }
                .filter { !it.isBefore(today) }
                .minOrNull()
                ?.let { add(Triple(arafahName, it, arafahDesc)) }

            runCatching { HijriDateCalculator.toGregorian(2, 10, hijriToday.year) }
                .getOrNull()
                ?.takeIf { !it.isBefore(today) }
                ?.let { add(Triple(shawwalName, it, shawwalDesc)) }

            runCatching { HijriDateCalculator.toGregorian(15, 8, hijriToday.year) }
                .getOrNull()
                ?.takeIf { !it.isBefore(today) }
                ?.let { add(Triple(midShabanName, it, midShabanDesc)) }
        }.sortedBy { it.second }.take(3)
    }

    // Sorted, because "Coming up" is a promise about order. Built unsorted, this listed next
    // Monday before today — the weekly days are added in fixed Mon/Thu sequence, which is only
    // chronological for part of the week.
    return buildList {
        add(
            ComingUpFast(
                whenLabel = mondayText,
                name = mondayName,
                why = sunnahDesc,
                date = nextMonday,
                isLogged = nextMonday in fastedDates,
                canLog = !nextMonday.isAfter(today),
            )
        )
        add(
            ComingUpFast(
                whenLabel = thursdayText,
                name = thursdayName,
                why = sunnahDesc,
                date = nextThursday,
                isLogged = nextThursday in fastedDates,
                canLog = !nextThursday.isAfter(today),
            )
        )
        add(
            ComingUpFast(
                whenLabel = ayyamText,
                name = ayyamName,
                why = ayyamDesc,
                date = ayyamDate,
                isLogged = ayyamDate in fastedDates,
                canLog = !ayyamDate.isAfter(today),
            )
        )
        islamicFasts.forEach { (name, date, why) ->
            val daysUntil = ChronoUnit.DAYS.between(today, date).toInt()
            add(
                ComingUpFast(
                    whenLabel = when (daysUntil) {
                        0 -> todayText
                        1 -> tomorrowText
                        else -> date.formatDayMonth()
                    },
                    name = name,
                    why = why,
                    date = date,
                    isLogged = date in fastedDates,
                    canLog = !date.isAfter(today),
                )
            )
        }
    }.sortedBy { it.date }
}

/**
 * The next 13th of a Hijri month — the first of the three white days.
 *
 * Falls back to [today] if the conversion throws, which it can near a month boundary: showing the
 * card anchored to today is better than dropping a recommended fast off the list entirely.
 */
private fun nextAyyamAlBeed(today: LocalDate): LocalDate {
    val hijri = HijriDateCalculator.toHijri(today)
    val month = if (hijri.day > 15) {
        if (hijri.month == 12) 1 else hijri.month + 1
    } else {
        hijri.month
    }
    val year = if (hijri.day > 15 && hijri.month == 12) hijri.year + 1 else hijri.year
    return runCatching { HijriDateCalculator.toGregorian(13, month, year) }.getOrDefault(today)
}

private const val MILLIS_PER_DAY = 24L * 60 * 60 * 1000

/**
 * The upcoming fasts as a short list, with the Islamic calendar as its last row.
 *
 * Was a sideways row of cards that cut its third card off at the screen's edge, and whose
 * today's card logged the fast — a second way to do what the day card above already does. These
 * are reminders now: a row for a day that has arrived selects it, so the day card shows it and is
 * where it is logged; a day still to come is a plain row with nothing to tap. "Logged" is said
 * once, as a badge. The rest of the year's virtuous days are one tap away in the calendar.
 *
 * @param limit how many fasts to list; the calendar row holds the rest.
 */
@Composable
fun ComingUpList(
    fasts: List<ComingUpFast>,
    onSelectDay: (LocalDate) -> Unit,
    onOpenCalendar: () -> Unit,
    modifier: Modifier = Modifier,
    limit: Int = ComingUpLimit,
) {
    NimazMenuGroup(modifier = modifier) {
        fasts.take(limit).forEach { fast ->
            NimazMenuItem(
                title = fast.name,
                subtitle = "${fast.whenLabel} · ${fast.why}",
                subtitleMaxLines = 2,
                icon = if (fast.isLogged) Icons.Default.Check else Icons.Default.Star,
                // NimazColors.Success, not colorScheme.tertiary: this theme's tertiary is a deep
                // purple, and "Logged" has to match the green the day card uses for the same fact.
                iconTint = if (fast.isLogged) NimazColors.Success else MaterialTheme.colorScheme.primary,
                onClick = if (fast.canLog) ({ onSelectDay(fast.date) }) else null,
                trailing = if (fast.isLogged) {
                    {
                        NimazBadge(
                            text = stringResource(R.string.fasting_logged),
                            tone = NimazTone.SUCCESS,
                            size = NimazBadgeSize.SMALL,
                        )
                    }
                } else {
                    null
                },
            )
            NimazMenuDivider()
        }
        NimazMenuItem(
            title = stringResource(R.string.islamic_calendar),
            subtitle = stringResource(R.string.fasting_islamic_calendar_row),
            icon = Icons.Default.CalendarMonth,
            iconTint = MaterialTheme.colorScheme.primary,
            onClick = onOpenCalendar,
        )
    }
}

/** How many upcoming fasts the list shows before handing over to the calendar. */
private const val ComingUpLimit = 3

// ==================== PREVIEWS ====================

@Composable
private fun ComingUpShowcase() {
    val today = LocalDate.of(2026, 8, 13)
    ComingUpList(
        fasts = listOf(
            ComingUpFast(
                "Today", "Thursday fast", "Weekly sunnah", today,
                isLogged = true, canLog = true,
            ),
            ComingUpFast(
                "Mon 17 Aug", "Monday fast", "Weekly sunnah",
                today.plusDays(4), isLogged = false, canLog = false,
            ),
            ComingUpFast(
                "In 4 days", "Ayyām al-Bīḍ", "13th, 14th and 15th of the lunar month",
                today.plusDays(4), isLogged = false, canLog = false,
            ),
        ),
        onSelectDay = {},
        onOpenCalendar = {},
        modifier = Modifier.padding(16.dp),
    )
}

@Preview(showBackground = true, widthDp = 400, name = "ComingUpList — Light")
@Composable
private fun ComingUpListLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) { ComingUpShowcase() }
}

@Preview(
    showBackground = true, widthDp = 400, name = "ComingUpList — Dark",
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
@Composable
private fun ComingUpListDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) { ComingUpShowcase() }
}
