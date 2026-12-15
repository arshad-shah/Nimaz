package com.arshadshah.nimaz.core.common

import com.arshadshah.nimaz.domain.model.PrayerType
import kotlin.time.Instant

/**
 * Pure, clock-derived views over a day's prayer instants.
 *
 * ## Why this exists
 *
 * "Which prayer is next", "has this one passed" and "how far through the day are we" are not
 * *state* — they are continuously varying functions of `now`. Modelling them as `StateFlow` fields
 * forced a 1 Hz ViewModel loop to push a whole new UI state every second, which is what coupled the
 * countdown to the expensive recompute path.
 *
 * These helpers take the cached instants plus a `now` and return the derived view, so the
 * derivation can happen at the leaf (from the shared ticker) at whatever resolution the caller
 * needs. They are pure and `Instant`-based, so they are exhaustively unit-testable.
 *
 * ## The bug this also fixes
 *
 * The previous derivation compared **times of day**, not instants:
 *
 * ```kotlin
 * isPassed = prayerLocalTime.time < localTime.time   // LocalTime — the date is dropped
 * ```
 *
 * After Isha, `indexOfFirst { !isPassed }` returned `-1`, so no row highlighted while the header
 * counted down to tomorrow's Fajr; before Fajr, the current-prayer index fell through to
 * `lastIndex`, so today's not-yet-happened Isha rendered as "current". Comparing instants — as
 * below — removes both.
 */

/**
 * The two rules on which surfaces legitimately disagree about "which prayer is next", named.
 *
 * Until #717 each disagreement was a separate copy of the function: the widgets had their own
 * `nextPrayerIndex` over epoch millis, the Next Prayer widget's data source a third inline
 * `firstOrNull { it > now }`, and which rule a surface followed was implied by which entries its
 * caller happened to put in the list. Now there is one implementation, [nextPrayerIndexAt], and
 * a surface states its rules.
 *
 * @property countSunrise whether Sunrise can be "next". It is a time, not a prayer — the end of
 *   Fajr's window — so a five-prayer grid skips it; a countdown widget names it, because "sunrise
 *   in 20 min" is what a reader still inside Fajr wants to know.
 * @property rollToTomorrow whether, once today's last prayer has passed, the next one is
 *   tomorrow's first. A countdown needs something to count to all evening; a grid of *today's*
 *   prayers has nothing to highlight after Isha, and highlighting today's Fajr would be wrong.
 *   Entries flagged as tomorrow's are only ever chosen under this rule.
 */
data class NextPrayerRules(
    val countSunrise: Boolean,
    val rollToTomorrow: Boolean,
) {
    companion object {
        /**
         * Every entry as given, nothing after the last — the timetable on Home and the prayer
         * times screen, which list exactly what they show.
         */
        val Timetable = NextPrayerRules(countSunrise = true, rollToTomorrow = false)

        /** The Next Prayer widget: Sunrise counts, and after Isha it counts down to tomorrow's Fajr. */
        val NextPrayerWidget = NextPrayerRules(countSunrise = true, rollToTomorrow = true)

        /** The Prayer Times widget: the five prayers only, and nothing highlighted after Isha. */
        val PrayerTimesWidget = NextPrayerRules(countSunrise = false, rollToTomorrow = false)
    }
}

/**
 * One entry a [nextPrayerIndexAt] call chooses from.
 *
 * @property type null when the caller has only instants; such an entry is never treated as Sunrise.
 * @property isTomorrow true for an entry from the following day, which only
 *   [NextPrayerRules.rollToTomorrow] may pick.
 */
data class PrayerSlot(
    val at: Instant,
    val type: PrayerType? = null,
    val isTomorrow: Boolean = false,
)

/**
 * **The** "which prayer is next" rule: the index in [slots] (ascending by instant) of the first
 * entry [rules] allow that has not yet started, or `-1` when none is left.
 *
 * "Not yet started" is strictly after [now]: at exactly Dhuhr the next prayer is Asr. An instant
 * at or before the epoch — the widgets persist `0L` for "unknown" — is therefore never chosen.
 */
fun nextPrayerIndexAt(slots: List<PrayerSlot>, now: Instant, rules: NextPrayerRules): Int =
    slots.indexOfFirst { slot ->
        slot.at > now &&
            (rules.countSunrise || slot.type != PrayerType.SUNRISE) &&
            (rules.rollToTomorrow || !slot.isTomorrow)
    }

/**
 * [nextPrayerIndexAt] for a caller holding only instants, under [NextPrayerRules.Timetable]:
 * the index of the first one that has not yet started, or `-1` once every one has passed.
 */
fun nextPrayerIndexAt(sorted: List<Instant>, now: Instant): Int =
    nextPrayerIndexAt(sorted.map { PrayerSlot(it) }, now, NextPrayerRules.Timetable)

/**
 * Index of the prayer currently in effect: the last one that has started. Returns `-1` before the
 * day's first prayer — deliberately, so a caller can distinguish "before Fajr" from "in Fajr"
 * instead of wrapping around to Isha the way the old time-of-day comparison did.
 */
fun currentPrayerIndexAt(sorted: List<Instant>, now: Instant): Int {
    val next = nextPrayerIndexAt(sorted, now)
    return when {
        next < 0 -> sorted.lastIndex   // everything has passed → the last one is in effect
        else -> next - 1               // -1 before the first prayer
    }
}

/**
 * Fractional position of [now] along the day's timeline, 0f at the first instant and 1f at the
 * last, interpolated *within* the current interval so the value advances smoothly rather than
 * stepping at each prayer.
 *
 * Returns 0f for fewer than two instants rather than dividing by zero. [instants] must be sorted
 * ascending.
 */
fun prayerTimelineProgressAt(instants: List<Instant>, now: Instant): Float {
    if (instants.size < 2) return 0f
    if (now <= instants.first()) return 0f
    if (now >= instants.last()) return 1f
    for (k in 0 until instants.size - 1) {
        val start = instants[k]
        val end = instants[k + 1]
        if (now in start..<end) {
            val span = (end - start).inWholeSeconds.toFloat()
            if (span <= 0f) return (k.toFloat() / (instants.size - 1)).coerceIn(0f, 1f)
            val frac = (now - start).inWholeSeconds.toFloat() / span
            return ((k + frac) / (instants.size - 1)).coerceIn(0f, 1f)
        }
    }
    return 1f
}
