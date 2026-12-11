package com.arshadshah.nimaz.core.monitoring

import kotlinx.coroutines.CancellationException

/**
 * [runCatching] that lets coroutine cancellation through.
 *
 * `runCatching { suspendingCall() }` — and `catch (e: Exception)` — also catch
 * [CancellationException], which is how a coroutine is told to stop. Swallowing it turns a
 * normal stop (WorkManager ending a job, the user leaving a screen, a `withTimeout` firing)
 * into a "failure": it is reported as a crash, retried, or the coroutine keeps running after it
 * was cancelled.
 *
 * This is the drop-in replacement wherever the block can suspend. It is `inline`, so the block
 * may call suspend functions whenever the caller can.
 *
 * A timeout that is an *expected* outcome should be caught by name, before this or any
 * catch-all — `TimeoutCancellationException` is a `CancellationException`, so this rethrows it:
 *
 * ```kotlin
 * val done = withTimeoutOrNull(LIMIT) { work() } != null   // or catch TimeoutCancellationException
 * ```
 */
inline fun <T> runCatchingCancellable(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (cancellation: CancellationException) {
    throw cancellation
} catch (throwable: Throwable) {
    Result.failure(throwable)
}
