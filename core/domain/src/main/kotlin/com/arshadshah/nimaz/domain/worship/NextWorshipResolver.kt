package com.arshadshah.nimaz.domain.worship

import com.arshadshah.nimaz.domain.calendar.HijriDateCalculator
import com.arshadshah.nimaz.domain.model.WorshipReminderOccurrence
import com.arshadshah.nimaz.domain.model.WorshipReminderType
import com.arshadshah.nimaz.domain.repository.PrayerRepository
import com.arshadshah.nimaz.domain.repository.SettingsRepository
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/**
 * Resolves the single **nearest upcoming enabled** worship reminder for the Home "Next Worship"
 * card (spec §4). Reads all prayer/worship settings itself, computes each enabled reminder's next
 * occurrence via [WorshipReminderCalculator], and returns the earliest one whose event is within a
 * "near" window (so a Tahajjud 20 hours away doesn't sit on Home all day). Returns null when
 * nothing is enabled, no location is set, or nothing is near.
 *
 * Prayer times come through [PrayerRepository] under its resolved settings, via
 * [dayWorshipTimesSource] — the same path the alarm scheduler arms Tahajjud from. This used to
 * re-read the method, school, high-latitude rule and six adjustments itself and call the
 * calculator directly, a third copy of `observeCalculationSettings` (#717).
 */
@Singleton
class NextWorshipResolver @Inject constructor(
    private val prayerRepository: PrayerRepository,
    private val settingsRepository: SettingsRepository
) {
    private val calculator = WorshipReminderCalculator()

    /** Only surface a reminder whose event is within this many hours of now. */
    private val nearWindowHours = 14L

    suspend fun nearest(now: LocalDateTime = LocalDateTime.now()): WorshipReminderOccurrence? {
        val calculation = prayerRepository.observeCalculationSettings().first()
        // The repository resolves an unset location to a fallback city so a *screen* always has
        // something to show; a reminder computed for a city the reader is not in is worse than
        // none, so the fallback is treated as "no location", as it always was here.
        if (calculation.location.isFallback) return null

        val enabledTypes = WorshipReminderType.entries.filter {
            settingsRepository.worshipReminderEnabled(it.key).first()
        }
        if (enabledTypes.isEmpty()) return null

        val hijriOffset = settingsRepository.hijriDayOffset.first()
        val offsets = enabledTypes.associateWith {
            settingsRepository.worshipReminderOffset(it.key, it.defaultOffsetMinutes).first()
        }
        val witrBeforeFajr = settingsRepository.worshipReminderMode(
            WorshipReminderType.WITR.key, WorshipReminderCalculator.WITR_MODE_AFTER_ISHA
        ).first() == WorshipReminderCalculator.WITR_MODE_BEFORE_FAJR

        val timesFor = dayWorshipTimesSource(prayerRepository, calculation, ZoneId.systemDefault())
        val hijriFor: (LocalDate) -> HijriDayInfo = { date ->
            val h = HijriDateCalculator.toHijri(date.plusDays(hijriOffset.toLong()))
            HijriDayInfo(h.month, h.day)
        }

        return enabledTypes
            .mapNotNull { type ->
                // Bound the search: anything "near" (≤ nearWindowHours) resolves within ~2 days,
                // so the frequently-ticking Home path never scans the full 40-day horizon.
                calculator.nextOccurrence(
                    type, now, offsets.getValue(type), timesFor, hijriFor,
                    maxSearchDays = 2, witrBeforeFajr = witrBeforeFajr
                )
            }
            .filter {
                // An active occurrence is always relevant, even if its `eventAt` sits outside the
                // near-window (a night window's Fajr close can be >14 h from a late-evening `now`).
                it.isActiveAt(now) ||
                    Duration.between(now, it.eventAt) <= Duration.ofHours(nearWindowHours)
            }
            .minWithOrNull(
                compareBy(
                    // An open window beats any countdown: at 07:00 "Morning Adhkar — now" must win
                    // over "Evening Adhkar in 11h".
                    { if (it.isActiveAt(now)) 0 else 1 },
                    { it.triggerAt }
                )
            )
    }
}
