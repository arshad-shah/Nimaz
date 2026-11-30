package com.arshadshah.nimaz.presentation.screens.dua

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The Dua category title on its hero card (U2).
 *
 * The hero is a gradient of the theme's `primary`, and the Arabic title and description were
 * hard-coded white. Dark theme's primary is a light teal, so white on it measured about 1.9:1 —
 * the title almost disappeared. The text is `onPrimary` now, and the gradient's second stop moves
 * *away* from that text colour rather than fading toward the background, so both stops hold 4.5:1.
 */
@RunWith(RobolectricTestRunner::class)
class DuaCategoryHeroContrastTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private fun contrast(a: Color, b: Color): Double {
        val la = a.luminance() + 0.05
        val lb = b.luminance() + 0.05
        return maxOf(la, lb).toDouble() / minOf(la, lb)
    }

    private fun schemes(): Map<ThemeMode, ColorScheme> {
        val out = mutableMapOf<ThemeMode, ColorScheme>()
        composeRule.setContent {
            NimazTheme(themeMode = ThemeMode.LIGHT) { out[ThemeMode.LIGHT] = MaterialTheme.colorScheme }
            NimazTheme(themeMode = ThemeMode.DARK) { out[ThemeMode.DARK] = MaterialTheme.colorScheme }
        }
        composeRule.waitForIdle()
        return out
    }

    @Test
    fun `the title reads at 4_5 to 1 on both stops, in light and dark`() {
        schemes().forEach { (mode, scheme) ->
            val (stops, text) = categoryHeroColors(scheme)
            stops.forEach { stop ->
                assertWithMessage("$mode").that(contrast(text, stop)).isAtLeast(4.5)
            }
        }
    }

    @Test
    fun `white on dark theme's primary was the bug`() {
        val dark = schemes().getValue(ThemeMode.DARK)
        assertThat(contrast(Color.White, dark.primary)).isLessThan(3.0)
    }
}
