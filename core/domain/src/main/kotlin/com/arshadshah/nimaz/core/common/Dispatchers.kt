package com.arshadshah.nimaz.core.common

import javax.inject.Qualifier
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.plus

/**
 * The dispatcher for work that is CPU-bound rather than blocking on I/O.
 *
 * Injected rather than referenced as `Dispatchers.Default` so a test can substitute its own
 * scheduler and stay deterministic — without that, a `withContext(Dispatchers.Default)` runs
 * on real threads and `advanceUntilIdle()` has nothing to wait for.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class DefaultDispatcher

/**
 * The dispatcher for work that blocks on I/O — a geocoder round trip, a location fix, a file
 * transfer.
 *
 * Same reason as [DefaultDispatcher]: injected so a test stays deterministic.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

/**
 * The main-thread dispatcher, for the few non-ViewModel classes that own UI-thread work — the
 * Quran player (ExoPlayer is main-thread only) and its foreground service.
 *
 * A ViewModel never needs it: `viewModelScope` is already on the main thread.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class MainDispatcher

/**
 * The process-wide scope for work that must outlive whatever started it: a receiver's
 * `goAsync()` window, app start-up, a widget tap, a settings watcher that lives as long as the
 * process.
 *
 * `SupervisorJob() + @IoDispatcher`, provided once in `TimeModule`. It is the **only**
 * `CoroutineScope(...)` production code constructs. A class that built its own — eight did —
 * ran on real threads that no test could drive, which is what the `Thread.sleep` loops in their
 * tests were waiting out. Injected, a test hands it a `TestScope` and calls `advanceUntilIdle()`.
 *
 * A class that has to **cancel** its work (a `Service` in `onDestroy`) takes a [childScope] of it
 * rather than launching on it directly: cancelling the child stops that class's coroutines and
 * leaves the rest of the process alone.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

/**
 * A cancellable child of this scope: its own [SupervisorJob] parented to this scope's job, plus
 * [context] (typically a dispatcher).
 *
 * Cancelling the child cancels only what was launched on it; cancelling the parent — the
 * application scope, or a test's `TestScope` — cancels the child too.
 */
fun CoroutineScope.childScope(context: CoroutineContext = EmptyCoroutineContext): CoroutineScope =
    this + SupervisorJob(coroutineContext[Job]) + context

// The qualifiers moved down from `core/di/TimeModule.kt` in #560, and from `:core:common` to
// `:core:domain` (keeping the `core.common` package) in the audit's PR C: the domain's
// `RescheduleNotificationsUseCase` injects `@IoDispatcher`, and `:core:domain` cannot see
// `:core:common`. Hilt matches a qualifier by annotation type, not by where it is declared, so
// nothing about the DI graph changed — and `:core:common` re-exports `:core:domain` through
// `api`, so every existing import still resolves.
