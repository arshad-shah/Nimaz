package com.arshadshah.nimaz.domain.time

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.milliseconds

/**
 * What day it is, and when that changes.
 *
 * `LocalDate.now()` was called directly at 39 sites across 12 ViewModels, always at `init` or
 * collection time, and nothing re-evaluated it. There was no seam to fake in a test and no
 * notion of "the day changed" anywhere in the ViewModel layer, so a whole family of defects
 * shipped together: Home's "fasting today" bound a Room query to a fixed day range forever,
 * the daily hadith and the time-of-day dua froze at whatever they were when the app started,
 * and a month grid generated at 23:59 kept highlighting yesterday.
 *
 * Two things are needed to fix those, and this provides both:
 *
 *  - [today], so a test can decide what day it is. `Clock.fixed(...)` in production terms.
 *  - [todayChanges], so a screen that stays open across midnight is told. It emits the
 *    current date immediately and again at each local midnight, which makes "re-arm
 *    everything that is scoped to today" an ordinary flow collection rather than a
 *    hand-rolled check nobody remembers to write.
 */
interface TodayProvider {

    /** The current local date. */
    fun today(): LocalDate

    /**
     * The current local date, re-emitted at every local midnight.
     *
     * Emits immediately on collection, so a collector never has to seed itself separately.
     */
    val todayChanges: Flow<LocalDate>

    /**
     * Re-read the date now, and tell [todayChanges] collectors if it moved.
     *
     * The midnight wait is a coroutine `delay`, which on Android runs on uptime and stops while
     * the phone sleeps (P2): opened at 22:00 and woken at 07:00, it still has two hours to run.
     * `MainActivity` calls this whenever the app comes to the foreground.
     */
    fun recheck() {}
}

@Singleton
class SystemTodayProvider @Inject constructor(
    private val clock: Clock,
) : TodayProvider {

    override fun today(): LocalDate = LocalDate.now(clock)

    /**
     * Bumped by [recheck]. A counter rather than an event: a collector snapshots it before it
     * waits, so a recheck that lands between its emit and its wait is still seen.
     */
    private val rechecks = MutableStateFlow(0L)

    override fun recheck() {
        rechecks.value += 1
    }

    override val todayChanges: Flow<LocalDate> = flow {
        while (true) {
            val seen = rechecks.value
            emit(today())
            // Sleep to the next local midnight rather than polling — or until [recheck] says the
            // app is back in front, since that sleep does not run while the phone does. Re-read
            // the date after waking instead of assuming `date + 1`: a long doze, a timezone
            // change or a clock correction can land the wake-up on a different day than
            // arithmetic would predict, and the loop re-emits whatever is actually true.
            withTimeoutOrNull(millisUntilNextMidnight().milliseconds) {
                rechecks.first { it != seen }
            }
        }
    }.distinctUntilChanged()

    private fun millisUntilNextMidnight(): Long {
        val now = LocalDate.now(clock).atTime(LocalTime.now(clock))
        val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay()
        return Duration.between(now, nextMidnight).toMillis().coerceAtLeast(MIN_TICK_MILLIS)
    }

    private companion object {
        /**
         * Never schedule a zero-length wait: at exactly midnight the computed delay can round
         * to 0 and spin the loop. A second is far below any resolution a date needs.
         */
        const val MIN_TICK_MILLIS = 1_000L
    }
}
