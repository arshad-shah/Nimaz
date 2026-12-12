package com.arshadshah.nimaz.presentation.theme

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.view.WindowCompat
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * What the status-bar icons are over art that is only sometimes under the bar.
 *
 * `isAppearanceLightStatusBars` is Android's name for *dark* icons (for a light bar), so `false`
 * below means light icons. Home's and Prayer Times' sky is dark at every hour, and in light mode
 * both used to keep the theme's dark icons over it — the clock and battery all but invisible. The
 * helper follows the scroll through `enabled`, and has to hand the theme's choice back itself:
 * the theme only re-applies on its own recomposition, which a scroll does not cause.
 */
@RunWith(RobolectricTestRunner::class)
class LightStatusBarIconsTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun darkIcons(): Boolean = composeRule.activity.window.let { window ->
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars
    }

    private fun render(mode: ThemeMode, enabled: () -> Boolean) {
        composeRule.setContent {
            NimazTheme(themeMode = mode) { LightStatusBarIcons(enabled = enabled()) }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `in light mode the icons are light over the art and dark once it has scrolled away`() {
        var skyUnderBar by mutableStateOf(true)
        render(ThemeMode.LIGHT) { skyUnderBar }
        assertThat(darkIcons()).isFalse()

        skyUnderBar = false
        composeRule.waitForIdle()
        assertThat(darkIcons()).isTrue()

        skyUnderBar = true
        composeRule.waitForIdle()
        assertThat(darkIcons()).isFalse()
    }

    @Test
    fun `in dark mode the icons stay light whether or not the art is under the bar`() {
        var skyUnderBar by mutableStateOf(true)
        render(ThemeMode.DARK) { skyUnderBar }
        assertThat(darkIcons()).isFalse()

        skyUnderBar = false
        composeRule.waitForIdle()
        assertThat(darkIcons()).isFalse()
    }

    @Test
    fun `leaving the screen restores what the bar had before it`() {
        var onScreen by mutableStateOf(true)
        composeRule.setContent {
            NimazTheme(themeMode = ThemeMode.LIGHT) { if (onScreen) LightStatusBarIcons() }
        }
        composeRule.waitForIdle()
        assertThat(darkIcons()).isFalse()

        onScreen = false
        composeRule.waitForIdle()
        assertThat(darkIcons()).isTrue()
    }
}
