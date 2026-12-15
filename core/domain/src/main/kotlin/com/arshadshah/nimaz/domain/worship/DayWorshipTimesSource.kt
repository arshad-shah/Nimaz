package com.arshadshah.nimaz.domain.worship

import com.arshadshah.nimaz.domain.model.PrayerCalculationSettings
import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.domain.repository.PrayerRepository
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.time.Instant

/**
 * The `timesFor` a [WorshipReminderCalculator] walks: one day's prayer times plus the start of the
 * last third of that night, as wall-clock times in [zone], computed through [PrayerRepository] under
 * one resolved [settings] snapshot.
 *
 * Two callers used to build this by hand — the alarm scheduler in `:app` and
 * [NextWorshipResolver] — each calling `PrayerTimeCalculator` directly with settings it had
 * re-read from preferences itself, and each asking for the night window *without* the per-prayer
 * adjustments it passed for the prayers. Home and the widgets compute through the repository. So
 * a Tahajjud reminder, the Home "next worship" card and the night-worship screen could each put
 * the last third of the night at a different minute (#717). Going through the repository's
 * `getDaySchedule` / `getSunnahNightTimes` is what makes them one path rather than three copies
 * that happen to agree today.
 *
 * Memoised per instance: the night-worship branches ask for the *next* day too (to close their
 * window), so one search would otherwise recompute a day's astronomy several times over.
 */
fun dayWorshipTimesSource(
    prayerRepository: PrayerRepository,
    settings: PrayerCalculationSettings,
    zone: ZoneId,
): (LocalDate) -> DayWorshipTimes? {
    val cache = mutableMapOf<LocalDate, DayWorshipTimes?>()
    fun Instant.toLocal(): LocalDateTime =
        java.time.Instant.ofEpochMilli(toEpochMilliseconds()).atZone(zone).toLocalDateTime()

    return { date ->
        cache.getOrPut(date) {
            val byType = prayerRepository.getDaySchedule(date, settings)
                .associate { it.type to it.time.toLocal() }
            val fajr = byType[PrayerType.FAJR]
            val sunrise = byType[PrayerType.SUNRISE]
            val dhuhr = byType[PrayerType.DHUHR]
            val asr = byType[PrayerType.ASR]
            val maghrib = byType[PrayerType.MAGHRIB]
            val isha = byType[PrayerType.ISHA]
            if (fajr != null && sunrise != null && dhuhr != null && asr != null &&
                maghrib != null && isha != null
            ) {
                DayWorshipTimes(
                    fajr = fajr,
                    sunrise = sunrise,
                    dhuhr = dhuhr,
                    asr = asr,
                    maghrib = maghrib,
                    isha = isha,
                    lastThirdOfNight = prayerRepository.getSunnahNightTimes(date, settings)
                        .lastThirdOfTheNight.toLocal(),
                )
            } else {
                null
            }
        }
    }
}
