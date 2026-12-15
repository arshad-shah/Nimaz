package com.arshadshah.nimaz.presentation.screens.prayer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.core.common.countdownOf
import com.arshadshah.nimaz.core.common.dayFraction
import com.arshadshah.nimaz.core.common.formatClock
import com.arshadshah.nimaz.core.common.formatFullDate
import com.arshadshah.nimaz.domain.calendar.HijriDateCalculator
import com.arshadshah.nimaz.domain.model.PrayerName
import com.arshadshah.nimaz.domain.model.PrayerStatus
import com.arshadshah.nimaz.domain.model.PrayerTimes
import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.presentation.model.PrayerDisplayStatus
import com.arshadshah.nimaz.presentation.model.dotSpec
import com.arshadshah.nimaz.presentation.model.featureColor
import com.arshadshah.nimaz.presentation.model.isDone
import com.arshadshah.nimaz.presentation.model.tone
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadge
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeEmphasis
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeSize
import com.arshadshah.nimaz.presentation.components.atoms.PrayerStatusBadge
import com.arshadshah.nimaz.presentation.components.atoms.label
import com.arshadshah.nimaz.presentation.components.atoms.NimazButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazButtonSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazButtonVariant
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazDivider
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazOption
import com.arshadshah.nimaz.presentation.components.atoms.NimazOptionGroup
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.components.atoms.countdownText
import com.arshadshah.nimaz.presentation.components.molecules.NimazAccordion
import com.arshadshah.nimaz.presentation.components.molecules.NimazAccordionStyle
import com.arshadshah.nimaz.presentation.components.molecules.NimazPrayerDayStrip
import com.arshadshah.nimaz.presentation.components.molecules.prayerDayPoint
import com.arshadshah.nimaz.presentation.theme.LocalUse24HourFormat
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.time.toKotlinDuration

/** The four assertions a user can make, in picker order. */
private val PICKER_STATUSES = listOf(
    PrayerStatus.PRAYED,
    PrayerStatus.LATE,
    PrayerStatus.MISSED,
    PrayerStatus.QADA,
)

/**
 * The selected day: what its schedule was, how far through it you are, and what you logged.
 *
 * @param expandedPrayer the one open row, or `null`. Hoisted so exactly one can be open — see
 *   [NimazAccordion]'s hoisted overload.
 * @param onSetLocation opens the Location screen. Offered when there are no [times]: without a
 *   location there is no schedule, and the card used to say so with no way to fix it.
 */
@Composable
fun PrayerTrackerDayCard(
    selectedDate: LocalDate,
    statuses: Map<PrayerName, PrayerDisplayStatus>,
    times: PrayerTimes?,
    now: LocalDateTime,
    streak: Int,
    expandedPrayer: PrayerName?,
    onExpandedChange: (PrayerName?) -> Unit,
    onSetStatus: (PrayerName, PrayerStatus?) -> Unit,
    onSetLocation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val use24Hour = LocalUse24HourFormat.current
    val isToday = selectedDate == now.toLocalDate()
    val doneCount = TRACKED_PRAYERS.count { statuses[it]?.isDone() == true }

    NimazCard(style = NimazCardStyle.FILLED, modifier = modifier.fillMaxWidth()) {
        // 16dp, not 18: the prayer rows below are NimazAccordion headers, which inset their
        // content 16dp, and the header sat 2dp out of line with every row under it.
        Column(modifier = Modifier.padding(top = CardInset)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CardInset),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = selectedDate.formatFullDate(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    // The Hijri date, as the fasting card has under its own: the two trackers' day
                    // cards read the same way, and a prayer day is a Hijri day too.
                    val hijri = remember(selectedDate) { HijriDateCalculator.toHijri(selectedDate) }
                    Text(
                        text = hijri.formatted(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (streak > 0) {
                            NimazBadge(
                                // Shares its text with the Khatam widget's streak badge --
                                // "N-day streak" is the same claim regardless of what is
                                // streaking, and a locale that translated it once should not
                                // have to translate the identical sentence twice.
                                text = pluralStringResource(
                                    R.plurals.khatam_widget_streak,
                                    streak,
                                    streak,
                                ),
                                icon = Icons.Default.LocalFireDepartment,
                                size = NimazBadgeSize.SMALL,
                                tone = NimazTone.WARNING,
                                emphasis = NimazBadgeEmphasis.SOFT,
                            )
                        }
                        Text(
                            text = stringResource(
                                R.string.prayer_recorded_count_format,
                                doneCount,
                                TRACKED_PRAYERS.size,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            DayLede(
                selectedDate = selectedDate,
                times = times,
                now = now,
                doneCount = doneCount,
                onSetLocation = onSetLocation,
                modifier = Modifier.padding(horizontal = CardInset, vertical = 10.dp),
            )

            if (times != null) {
                DayTimeline(
                    statuses = statuses,
                    times = times,
                    now = now,
                    isToday = isToday,
                    // One sentence for TalkBack in place of six ticks and twelve labels: the
                    // count already shown above, then each prayer's time and status.
                    recordedSentence = stringResource(
                        R.string.prayer_recorded_count_format,
                        doneCount,
                        TRACKED_PRAYERS.size,
                    ),
                    modifier = Modifier.padding(start = CardInset, end = CardInset, top = 8.dp),
                )
            }

            NimazDivider(modifier = Modifier.padding(top = 16.dp))

            // Whether a prayer's own time has passed -- not whether it currently carries a
            // status. `status != UPCOMING` looked equivalent but wasn't: marking an upcoming
            // prayer PRAYED early (the app allows it) flips its status away from UPCOMING without
            // its time having arrived, which used to make QADA selectable for a prayer that
            // hasn't happened yet. Mirrors resolvePrayerStatuses' own "day is over, or this
            // prayer's time is behind now" test.
            val dayIsOver = selectedDate.isBefore(now.toLocalDate())

            TRACKED_PRAYERS.forEachIndexed { index, prayer ->
                if (index > 0) NimazDivider()
                val status = statuses[prayer] ?: PrayerDisplayStatus.UPCOMING
                val timeHasPassed = dayIsOver ||
                        times?.timeFor(prayer)?.let { now.isAfter(it) } == true
                PrayerRow(
                    prayer = prayer,
                    status = status,
                    time = times?.timeFor(prayer)?.formatClock(use24Hour),
                    canBeMadeUp = timeHasPassed,
                    expanded = expandedPrayer == prayer,
                    onExpandedChange = { open -> onExpandedChange(if (open) prayer else null) },
                    onSetStatus = { newStatus -> onSetStatus(prayer, newStatus) },
                )
            }
        }
    }
}

/**
 * The lede line under the header: the next prayer with a live countdown for today, or a plain
 * summary for any other day.
 *
 * A day in the past reads what was recorded, not the schedule -- it has already happened, so a
 * countdown to it would be meaningless. A future day has no records to summarize yet, so it gets
 * a neutral line instead of claiming a status nobody could have set.
 */
@Composable
private fun DayLede(
    selectedDate: LocalDate,
    times: PrayerTimes?,
    now: LocalDateTime,
    doneCount: Int,
    onSetLocation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = now.toLocalDate()
    val text = when {
        // No schedule is not the same claim as no prayers left, and this said the second when
        // it meant the first: without a location the whole `times?.let` collapsed to null, so
        // the card announced "Day complete" at breakfast -- over five rows the very same null
        // makes it call UPCOMING (see resolvePrayerStatuses). Whatever is missing, it is the
        // times, and that is what it now says.
        selectedDate == today && times == null ->
            stringResource(R.string.prayer_day_no_schedule)

        selectedDate == today -> {
            val next = TRACKED_PRAYERS.firstNotNullOfOrNull { prayer ->
                times?.timeFor(prayer)?.takeIf { it.isAfter(now) }?.let { prayer to it }
            }
            if (next == null) {
                // Every time has passed, which is not the same as the day being done: "Day
                // complete" under "1 of 5 recorded" read as praise for a day mostly unlogged.
                if (doneCount >= TRACKED_PRAYERS.size) stringResource(R.string.prayer_day_complete)
                else stringResource(R.string.prayer_day_times_passed)
            } else {
                val (prayer, at) = next
                val duration = countdownText(
                    countdownOf(Duration.between(now, at).toKotlinDuration()),
                    showSeconds = false,
                )
                stringResource(R.string.prayer_next_in, prayer.displayName(), duration)
            }
        }

        // Never "complete" unless it is, and never the count again: "3 of 5 recorded" is the
        // line directly above. This used to read "Day complete · 3 of 5 prayed" under it.
        selectedDate.isBefore(today) ->
            if (doneCount >= TRACKED_PRAYERS.size) stringResource(R.string.prayer_day_complete)
            else stringResource(R.string.prayer_day_past_hint)

        else -> stringResource(R.string.prayer_day_upcoming)
    }

    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NimazIcon(
                imageVector = Icons.Default.Schedule,
                contentDescription = null,
                size = NimazIconSize.SMALL,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // No schedule means no location. Saying "Prayer times unavailable" and stopping there
        // left the user nowhere to go; the Location screen is the one thing that fixes it.
        if (times == null && !selectedDate.isAfter(today)) {
            NimazButton(
                text = stringResource(R.string.location_set_prompt),
                onClick = onSetLocation,
                variant = NimazButtonVariant.TONAL,
                size = NimazButtonSize.SMALL,
                leadingIcon = Icons.Default.LocationOn,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/**
 * The day on the Prayer Times strip — the same `NimazPrayerDayStrip` that screen draws, with what
 * was recorded as a status dot under each prayer. Sunrise is a time, not a prayer, so it is a tick
 * with no dot.
 *
 * On today the strip also carries "now" and the window the reader is inside, outlined, exactly as
 * Prayer Times does — except after Isha, whose window runs to *tomorrow's* Fajr, which this card
 * does not have; there it draws no window rather than a wrong one.
 *
 * @param recordedSentence "3 of 5 recorded" — the strip's spoken description leads with it, then
 *   says each prayer's time and status, which the dots alone cannot.
 */
@Composable
private fun DayTimeline(
    statuses: Map<PrayerName, PrayerDisplayStatus>,
    times: PrayerTimes,
    now: LocalDateTime,
    isToday: Boolean,
    recordedSentence: String,
    modifier: Modifier = Modifier,
) {
    val day = PrayerName.entries.map { prayer ->
        val at = times.timeFor(prayer) ?: times.sunrise
        val status = if (prayer == PrayerName.SUNRISE) {
            null
        } else {
            statuses[prayer] ?: PrayerDisplayStatus.UPCOMING
        }
        Triple(prayer, at, status)
    }
    val points = day.map { (prayer, at, status) ->
        prayerDayPoint(
            type = PrayerType.valueOf(prayer.name),
            at = at.toLocalTime(),
            status = status?.dotSpec(),
        )
    }
    val spoken = points.zip(day) { point, (_, _, status) ->
        listOfNotNull("${point.name} ${point.time}", status?.label()).joinToString(", ")
    }

    // The window is the last time reached and the next one, as Prayer Times draws it.
    val currentIndex = if (isToday) day.indexOfLast { (_, at, _) -> !at.isAfter(now) } else -1
    val window = day.getOrNull(currentIndex + 1)
        ?.takeIf { currentIndex >= 0 }
        ?.let { (_, until, _) -> points[currentIndex].position..until.toLocalTime().dayFraction() }

    NimazPrayerDayStrip(
        points = points,
        sunriseFraction = times.sunrise.toLocalTime().dayFraction(),
        sunsetFraction = times.maghrib.toLocalTime().dayFraction(),
        contentDescription = recordedSentence + ". " +
            stringResource(R.string.prayer_strip_times_cd, spoken.joinToString("; ")),
        nowPosition = if (isToday) now.toLocalTime().dayFraction() else null,
        window = window,
        // The rows directly below print every time; the strip printing them too said each one
        // twice. It keeps the names, the sky and the status dots, and still speaks the times.
        showTimes = false,
        modifier = modifier,
    )
}

@Composable
private fun PrayerRow(
    prayer: PrayerName,
    status: PrayerDisplayStatus,
    time: String?,
    canBeMadeUp: Boolean,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSetStatus: (PrayerStatus?) -> Unit,
) {
    val options = PICKER_STATUSES
        .filter { canBeMadeUp || it != PrayerStatus.QADA }

    NimazAccordion(
        title = prayer.displayName(),
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        subtitle = time,
        style = NimazAccordionStyle.FLAT,
        trailing = {
            PrayerStatusBadge(
                status = status,
                size = NimazBadgeSize.LARGE,
            )        },
    ) {
        // A value, not a tab: the connected option buttons, the chosen one filled in its
        // status colour (#830).
        NimazOptionGroup(
            options = options.map { candidate ->
                NimazOption(
                    label = candidate.pickerLabel(),
                    selectedTone = candidate.displayed().tone(),
                    // Made up is the qada purple, as its badge and dot are: by tone alone it
                    // resolved to primary, the same as Late beside it.
                    selectedColor = candidate.displayed().featureColor(),
                )
            },
            selectedIndex = options.indexOfFirst { it.displayed() == status }.takeIf { it >= 0 },
            // The group reports a tap even on the selected button, which is how tap-to-clear
            // reaches us: choosing what you already chose withdraws the assertion.
            onSelect = { index ->
                val chosen = options[index]
                onSetStatus(if (chosen.displayed() == status) null else chosen)
            },
        )
        if (status == PrayerDisplayStatus.NOT_RECORDED) {
            Text(
                text = stringResource(R.string.prayer_not_recorded_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
    }
}

/** The display status a stored status maps to, for matching the picker against the row. */
private fun PrayerStatus.displayed(): PrayerDisplayStatus = when (this) {
    PrayerStatus.PRAYED -> PrayerDisplayStatus.PRAYED
    PrayerStatus.LATE -> PrayerDisplayStatus.LATE
    PrayerStatus.MISSED -> PrayerDisplayStatus.MISSED
    PrayerStatus.QADA -> PrayerDisplayStatus.QADA
    PrayerStatus.PENDING, PrayerStatus.NOT_PRAYED -> PrayerDisplayStatus.NOT_RECORDED
}

@Composable
private fun PrayerStatus.pickerLabel(): String = when (this) {
    // Its own string, not `on_time`: four cells share the card's width, and Malay's "Tepat pada
    // masa" truncated to "Tepat pa…". The picker sits under a row that already names the prayer,
    // so the short form loses nothing.
    PrayerStatus.PRAYED -> stringResource(R.string.prayer_picker_on_time)
    PrayerStatus.LATE -> stringResource(R.string.late)
    PrayerStatus.MISSED -> stringResource(R.string.missed)
    PrayerStatus.QADA -> stringResource(R.string.made_up)
    PrayerStatus.PENDING, PrayerStatus.NOT_PRAYED -> stringResource(R.string.prayer_status_not_recorded)
}

/** The card's own inset — the same 16dp [NimazAccordion] gives its header row. */
private val CardInset = 16.dp
