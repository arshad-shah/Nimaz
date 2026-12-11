package com.arshadshah.nimaz.domain.time

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * P2. The midnight wait is a coroutine `delay`, and on a phone that timer is measured in uptime:
 * it does not advance while the device sleeps. Open at 22:00, sleep until 07:00, and the delay
 * still has two hours to run — so every screen keeps saying it is yesterday until then.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SystemTodayProviderTest {

    /** A wall clock a test can move without moving coroutine (virtual) time. */
    private class MovableClock(var at: LocalDateTime) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId?): Clock = this
        override fun instant(): Instant = at.toInstant(ZoneOffset.UTC)
    }

    private val day1 = LocalDate.of(2026, 3, 14)

    private fun TestScope.collectInto(provider: SystemTodayProvider): MutableList<LocalDate> {
        val seen = mutableListOf<LocalDate>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            provider.todayChanges.collect { seen += it }
        }
        return seen
    }

    @Test
    fun `waking past midnight while the timer slept sends the new date`() = runTest {
        val clock = MovableClock(day1.atTime(22, 0))
        val provider = SystemTodayProvider(clock)
        val seen = collectInto(provider)
        assertThat(seen).containsExactly(day1)

        // Nine hours of wall clock pass; the uptime-based timer has not moved at all.
        clock.at = day1.plusDays(1).atTime(7, 0)
        provider.recheck() // the app comes back to the foreground
        runCurrent()

        assertThat(seen).containsExactly(day1, day1.plusDays(1)).inOrder()
    }

    @Test
    fun `a recheck on the same day sends nothing new`() = runTest {
        val clock = MovableClock(day1.atTime(9, 0))
        val provider = SystemTodayProvider(clock)
        val seen = collectInto(provider)

        clock.at = day1.atTime(10, 0)
        provider.recheck()
        runCurrent()

        assertThat(seen).containsExactly(day1)
    }

    @Test
    fun `the midnight timer still rolls the date on its own`() = runTest {
        val clock = MovableClock(day1.atTime(23, 0))
        val provider = SystemTodayProvider(clock)
        val seen = collectInto(provider)

        clock.at = day1.plusDays(1).atTime(0, 0, 1)
        testScheduler.advanceTimeBy(60 * 60 * 1000L + 1)
        runCurrent()

        assertThat(seen).containsExactly(day1, day1.plusDays(1)).inOrder()
    }
}
