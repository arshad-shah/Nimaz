package com.arshadshah.nimaz.testing.compose

import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

/**
 * A fake keyboard (and status and navigation bars) for a Robolectric Compose test.
 *
 * Robolectric draws no system bars and opens no keyboard, so `WindowInsets.ime` and friends read
 * zero and a screen's keyboard handling goes untested. This sends the insets a real window would
 * to the compose root — which is where Compose's `WindowInsets` listen — after putting the window
 * edge-to-edge, as `MainActivity`'s `enableEdgeToEdge()` does.
 *
 * Call [edgeToEdge] before `setContent`, then [sendInsets] whenever the keyboard should open or
 * close. Sizes are in dp; [FakeInsets] hands back the pixel values for assertions.
 */
fun AndroidComposeTestRule<*, out ComponentActivity>.edgeToEdge() {
    WindowCompat.setDecorFitsSystemWindows(activity.window, false)
}

/** The insets [sendInsets] sent, in pixels, plus the root's height to measure the keyboard from. */
data class FakeInsets(val statusBar: Int, val navigationBar: Int, val ime: Int, val rootHeight: Int) {
    /** The keyboard's top edge in root coordinates — where a bottom bar should end when it is open. */
    val imeTop: Int get() = rootHeight - ime
}

fun AndroidComposeTestRule<*, out ComponentActivity>.sendInsets(
    statusBarDp: Int = 24,
    navigationBarDp: Int = 48,
    imeDp: Int = 0,
): FakeInsets {
    val density = activity.resources.displayMetrics.density
    fun px(dp: Int) = (dp * density).toInt()
    val root: View = activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
    val insets = WindowInsetsCompat.Builder()
        .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, px(statusBarDp), 0, 0))
        .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, px(navigationBarDp)))
        // A keyboard's inset is measured from the bottom of the window, so it already covers the
        // navigation bar — the same as on a device.
        .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, px(imeDp)))
        .setVisible(WindowInsetsCompat.Type.ime(), imeDp > 0)
        .build()
    runOnUiThread { ViewCompat.dispatchApplyWindowInsets(root, insets) }
    waitForIdle()
    return FakeInsets(px(statusBarDp), px(navigationBarDp), px(imeDp), root.height)
}
