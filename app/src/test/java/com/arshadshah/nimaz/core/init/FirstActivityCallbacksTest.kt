package com.arshadshah.nimaz.core.init

import android.app.Activity
import com.google.common.truth.Truth.assertThat
import io.mockk.mockk
import org.junit.Test

/** D9: the screen-only half of startup runs when a screen appears, and only the first time. */
class FirstActivityCallbacksTest {

    @Test
    fun `nothing runs until an activity is created, then it runs once`() {
        var runs = 0
        val callbacks = FirstActivityCallbacks { runs++ }
        val activity = mockk<Activity>(relaxed = true)

        // A receiver or widget start: the process exists, no activity does.
        assertThat(runs).isEqualTo(0)

        callbacks.onActivityCreated(activity, null)
        callbacks.onActivityStarted(activity)
        callbacks.onActivityDestroyed(activity)
        // A rotation or a second activity is not a new start.
        callbacks.onActivityCreated(activity, null)

        assertThat(runs).isEqualTo(1)
    }
}
