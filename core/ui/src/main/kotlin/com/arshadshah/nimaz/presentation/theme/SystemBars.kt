package com.arshadshah.nimaz.presentation.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Light status-bar icons for as long as the calling screen is composed, whatever the theme — for
 * a screen that paints something dark under the status bar in light mode too (the onboarding's
 * illustrations, Learn to Pray's posture stage). Leaving the screen hands the icons back to the theme.
 *
 * [enabled] follows a scroll: a screen whose dark art only sometimes sits under the bar (Home's
 * and Prayer Times' sky) passes `true` while it does and `false` once it has scrolled away, and
 * the icons go back to what the theme wants for the surface now under them.
 *
 * It has to be a `SideEffect`, not a one-off effect. [NimazTheme] sets the icon contrast from the
 * theme in a `SideEffect` on every recomposition, and a remembered effect runs *before* side
 * effects in the same pass — so a one-off override loses as soon as the theme recomposes
 * (switching to light mode with the screen open, for one). A caller's `SideEffect` is registered
 * after the theme's and so applies last.
 */
@Composable
fun LightStatusBarIcons(enabled: Boolean = true) {
    val view = LocalView.current
    // What the theme wants when nothing dark is under the bar: dark icons on a light surface.
    // Read here rather than left to the theme, because the theme only re-applies on its own
    // recomposition, and a scroll that hands the bar back does not recompose it.
    val themeWantsDarkIcons = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    if (view.isInEditMode) return
    val window = (view.context as? Activity)?.window ?: return
    val controller = remember(window, view) { WindowCompat.getInsetsController(window, view) }
    // Leaving hands the bar back to the theme. Not to a snapshot taken on arrival: remember
    // observers run before side effects, so on a first frame the snapshot was the window's
    // untouched default rather than the theme's choice, and leaving restored the wrong icons.
    val restoreDarkIcons by rememberUpdatedState(themeWantsDarkIcons)
    DisposableEffect(controller) {
        onDispose { controller.isAppearanceLightStatusBars = restoreDarkIcons }
    }
    SideEffect { controller.isAppearanceLightStatusBars = !enabled && themeWantsDarkIcons }
}
