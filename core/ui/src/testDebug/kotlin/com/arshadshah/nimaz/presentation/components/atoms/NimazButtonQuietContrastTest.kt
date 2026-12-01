package com.arshadshah.nimaz.presentation.components.atoms

import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.arshadshah.nimaz.testing.allPixels
import com.arshadshah.nimaz.testing.drawToBitmap
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The QUIET (medium-emphasis) button must read as a button you can press.
 *
 * Diagnostics' "Test all five prayers" looked disabled on a phone (build 3.0.160): it was enabled,
 * but QUIET drew a #757575 label on a #F5F5F5 fill — 4.2:1, under the 4.5:1 that WCAG asks of
 * 14sp text, and the same grey Material uses for a disabled label. Measured from the rendered
 * pixels (drawn through `drawToBitmap`, over its black backdrop): the fill is the commonest
 * colour that is not the backdrop, the label's solid ink the next commonest.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h400dp-xxhdpi")
class NimazButtonQuietContrastTest(private val mode: ThemeMode) {

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun modes() = listOf(arrayOf<Any>(ThemeMode.LIGHT), arrayOf<Any>(ThemeMode.DARK))
    }

    @Suppress("DEPRECATION")
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun contrast(a: Color, b: Color): Double {
        val la = a.luminance() + 0.05
        val lb = b.luminance() + 0.05
        return (maxOf(la, lb) / minOf(la, lb)).toDouble()
    }

    @Test
    fun `the quiet label reads at 4_5 to 1 on its fill`() {
        val bitmap = composeRule.drawToBitmap {
            NimazTheme(themeMode = mode) {
                NimazButton(
                    text = "Test all five prayers",
                    onClick = {},
                    variant = NimazButtonVariant.QUIET,
                    fullWidth = true,
                )
            }
        }
        val counts = HashMap<Color, Int>()
        bitmap.allPixels().filter { it != android.graphics.Color.BLACK }.forEach {
            val c = Color(it)
            counts[c] = (counts[c] ?: 0) + 1
        }
        // Solid fill first, solid label second; anti-aliased edges are each a handful of pixels.
        val (fill, label) = counts.entries.sortedByDescending { it.value }.take(2).map { it.key }
        assertWithMessage("$mode: label $label on fill $fill")
            .that(contrast(label, fill)).isAtLeast(4.5)
    }
}
