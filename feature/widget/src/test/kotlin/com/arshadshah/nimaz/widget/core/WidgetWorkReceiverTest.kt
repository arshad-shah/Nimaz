package com.arshadshah.nimaz.widget.core

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.glance.ExperimentalGlanceApi
import androidx.glance.appwidget.GlanceAppWidget
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.widget.hijridate.HijriDateWidget
import com.google.common.truth.Truth.assertThat
import io.mockk.mockk
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The shared receiver lifecycle. `onUpdate` re-arming everything is the recovery channel for a
 * schedule the app lost — a force-stop drops WorkManager jobs, and AlarmManager alarms do not
 * survive a reboot at all. A receiver that only armed in `onEnabled` left those widgets dead
 * until they were removed and placed again.
 */
@RunWith(RobolectricTestRunner::class)
class WidgetWorkReceiverTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    /**
     * Where Glance launches the redraw that `super.onUpdate` starts.
     *
     * Glance runs it through its own `goAsync`, which takes the broadcast's `PendingResult` and
     * calls `finish()` on it when the redraw ends. Called directly, as this test does, there is
     * no broadcast and so no `PendingResult`: on Glance's default `Dispatchers.Default` the
     * coroutine finished on a worker thread *after* this test, threw a NullPointerException, and
     * Robolectric pinned it on whichever test was running by then — the "uncaught exceptions
     * before the test started" flake in the Hijri render tests.
     *
     * A test dispatcher that is never advanced keeps that coroutine queued instead, and
     * [dropGlanceWork] cancels it before it can start. Nothing leaves this test.
     */
    private val glanceWork = Job()
    private val glanceContext: CoroutineContext = StandardTestDispatcher() + glanceWork

    @After
    fun dropGlanceWork() = glanceWork.cancel()

    // `coroutineContext` is Glance's documented seam for choosing where a receiver's work runs;
    // it is marked experimental, and this test is the only place that overrides it.
    @OptIn(ExperimentalGlanceApi::class)
    private class RecordingReceiver(
        override val coroutineContext: CoroutineContext,
    ) : WidgetWorkReceiver() {
        val calls = mutableListOf<String>()
        override val glanceAppWidget: GlanceAppWidget = HijriDateWidget()
        override fun enqueueWork(context: Context, force: Boolean) {
            calls += "enqueue(force=$force)"
        }

        override fun refreshNow(context: Context) {
            calls += "refreshNow"
        }

        override fun cancelWork(context: Context) {
            calls += "cancel"
        }

        override fun onWidgetPresent(context: Context) {
            calls += "present"
        }

        override fun onWidgetAbsent(context: Context) {
            calls += "absent"
        }
    }

    /** Placing the first instance forces a restart so the widget is not blank for a period. */
    @Test
    fun `onEnabled forces the schedule and refreshes straight away`() {
        val receiver = RecordingReceiver(glanceContext)

        receiver.onEnabled(context)

        assertThat(receiver.calls)
            .containsExactly("enqueue(force=true)", "refreshNow", "present")
            .inOrder()
    }

    /**
     * `onUpdate` arrives on boot, after a package update and every `updatePeriodMillis`, whatever
     * state WorkManager is in. It re-arms without forcing, so it is idempotent.
     */
    @Test
    fun `onUpdate re-arms without forcing and still refreshes`() {
        val receiver = RecordingReceiver(glanceContext)

        receiver.onUpdate(context, mockk<AppWidgetManager>(relaxed = true), intArrayOf(1, 2))

        assertThat(receiver.calls)
            .containsExactly("enqueue(force=false)", "refreshNow", "present")
            .inOrder()
        // Glance's own redraw was handed to the test's scope, not to Dispatchers.Default.
        assertThat(glanceWork.children.count()).isEqualTo(1)
    }

    @Test
    fun `onDisabled cancels the work and reports the widget gone`() {
        val receiver = RecordingReceiver(glanceContext)

        receiver.onDisabled(context)

        assertThat(receiver.calls).containsExactly("cancel", "absent").inOrder()
    }

    /** The two hooks are optional — a receiver with nothing extra to do must still work. */
    @Test
    fun `a receiver that overrides neither hook runs the lifecycle unchanged`() {
        val calls = mutableListOf<String>()
        val receiver = object : WidgetWorkReceiver() {
            override val glanceAppWidget: GlanceAppWidget = HijriDateWidget()
            override fun enqueueWork(context: Context, force: Boolean) {
                calls += "enqueue"
            }

            override fun refreshNow(context: Context) {
                calls += "refreshNow"
            }

            override fun cancelWork(context: Context) {
                calls += "cancel"
            }
        }

        receiver.onEnabled(context)
        receiver.onDisabled(context)

        assertThat(calls).containsExactly("enqueue", "refreshNow", "cancel").inOrder()
    }
}
