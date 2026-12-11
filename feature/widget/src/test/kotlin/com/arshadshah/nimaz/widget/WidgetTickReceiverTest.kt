package com.arshadshah.nimaz.widget

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.updateAll
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.widget.nextprayer.NextPrayerWidget
import com.arshadshah.nimaz.widget.prayertimes.PrayerTimesWidget
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.just
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import android.os.Looper

/**
 * The per-minute tick that redraws the two countdown widgets.
 *
 * Both redraws are wrapped separately on purpose: one widget throwing must not stop the other
 * from updating, and neither may take the receiver down — a `BroadcastReceiver` that throws is an
 * ANR-adjacent crash on a path the user never triggered.
 */
@RunWith(RobolectricTestRunner::class)
class WidgetTickReceiverTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val receiver = WidgetTickReceiver()
    private val action = "com.arshadshah.nimaz.ACTION_WIDGET_TICK"

    /** The application scope the receiver asks [WidgetEntryPoint] for. */
    private val testScope = TestScope()

    @Before
    fun stubGlance() {
        mockkStatic("androidx.glance.appwidget.GlanceAppWidgetKt")
        mockkStatic(EntryPointAccessors::class)
        every {
            EntryPointAccessors.fromApplication(any<Context>(), WidgetEntryPoint::class.java)
        } returns mockk<WidgetEntryPoint> { every { applicationScope() } returns testScope }
        context.registerReceiver(receiver, IntentFilter(action), Context.RECEIVER_NOT_EXPORTED)
    }

    @After
    fun tearDown() {
        context.unregisterReceiver(receiver)
        unmockkAll()
    }

    private fun tick() {
        context.sendBroadcast(Intent(action))
        shadowOf(Looper.getMainLooper()).idle()
        testScope.advanceUntilIdle()
    }

    @Test
    fun `a tick redraws both countdown widgets`() {
        coEvery { any<GlanceAppWidget>().updateAll(any()) } just Runs

        tick()

        coVerify { any<NextPrayerWidget>().updateAll(any()) }
        coVerify { any<PrayerTimesWidget>().updateAll(any()) }
    }

    /**
     * The first widget failing must not cost the second its redraw — that is the whole reason
     * each `updateAll` sits in its own try.
     */
    @Test
    fun `one widget failing still lets the other redraw`() {
        coEvery { any<NextPrayerWidget>().updateAll(any()) } throws
            IllegalStateException("host busy")
        coEvery { any<PrayerTimesWidget>().updateAll(any()) } just Runs

        tick()

        coVerify { any<PrayerTimesWidget>().updateAll(any()) }
    }

    @Test
    fun `both widgets failing does not take the receiver down`() {
        coEvery { any<GlanceAppWidget>().updateAll(any()) } throws IllegalStateException("gone")

        tick()

        coVerify { any<PrayerTimesWidget>().updateAll(any()) }
    }

    @Test
    fun `the refresh helper runs every refresh even when one throws`() = kotlinx.coroutines.test.runTest {
        val ran = mutableListOf<String>()

        refreshTickWidgets(
            { ran += "first"; throw IllegalStateException("host busy") },
            { ran += "second" },
        )

        org.junit.Assert.assertEquals(listOf("first", "second"), ran)
    }

    /** A cancelled tick stops; it is not logged as a widget failure and carried on past. */
    @Test(expected = kotlinx.coroutines.CancellationException::class)
    fun `the refresh helper does not swallow cancellation`() = kotlinx.coroutines.test.runTest {
        refreshTickWidgets({ throw kotlinx.coroutines.CancellationException("tick cancelled") })
    }
}
