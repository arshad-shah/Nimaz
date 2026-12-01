package com.arshadshah.nimaz

import android.content.ComponentName
import android.view.WindowManager.LayoutParams
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * How the window answers the keyboard (3.0.160: the khatam form, found on device).
 *
 * `MainActivity` is edge-to-edge, and every screen pads itself for the keyboard with
 * `WindowInsets.ime`. With no `windowSoftInputMode` the system resolves the mode itself, and a
 * Compose window — whose one view is not a "scroll container" — resolves to **pan**: the whole
 * window slides up under the status bar, taking the top bar with it, while the screen's own
 * keyboard padding moves its content a second time. `adjustResize` turns the pan off and leaves
 * the keyboard to the insets, which is what the screens are written for.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainActivitySoftInputModeTest {

    @Test
    fun `the main window resizes for the keyboard instead of panning`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val info = context.packageManager.getActivityInfo(
            ComponentName(context, MainActivity::class.java),
            0,
        )

        assertThat(info.softInputMode and LayoutParams.SOFT_INPUT_MASK_ADJUST)
            .isEqualTo(LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
    }
}
