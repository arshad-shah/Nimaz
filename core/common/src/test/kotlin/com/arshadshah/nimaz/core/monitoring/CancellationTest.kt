package com.arshadshah.nimaz.core.monitoring

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertThrows
import org.junit.Test

class CancellationTest {

    @Test
    fun `a value is returned as success`() {
        assertThat(runCatchingCancellable { 42 }.getOrNull()).isEqualTo(42)
    }

    @Test
    fun `an ordinary failure is captured`() {
        val result = runCatchingCancellable<Int> { throw IllegalStateException("boom") }
        assertThat(result.exceptionOrNull()).isInstanceOf(IllegalStateException::class.java)
    }

    @Test
    fun `cancellation is rethrown, not captured`() {
        assertThrows(CancellationException::class.java) {
            runCatchingCancellable { throw CancellationException("stop") }
        }
    }

    @Test
    fun `a timeout is rethrown so the caller can handle it by name`() = runTest {
        var caught: Throwable? = null
        try {
            withTimeout(10) { runCatchingCancellable { delay(1_000) } }
        } catch (t: TimeoutCancellationException) {
            caught = t
        }
        assertThat(caught).isNotNull()
    }

    @Test
    fun `a cancelled coroutine actually stops instead of carrying on`() = runTest {
        var reachedAfter = false
        val job = launch {
            runCatchingCancellable { delay(1_000) }
            reachedAfter = true
        }
        testScheduler.runCurrent()
        job.cancel()
        testScheduler.advanceUntilIdle()
        assertThat(reachedAfter).isFalse()
    }
}
