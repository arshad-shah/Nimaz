package com.arshadshah.nimaz.presentation.components.molecules

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardLevel
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import com.arshadshah.nimaz.testing.drawToBitmap
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A divider inside a raised [NimazMenuGroup] can be seen.
 *
 * A raised group (on a bottom sheet: the shared picker, "Adjust by minutes") fills with
 * `surfaceContainer`, and `NimazMenuDivider` drew `outlineVariant` — in dark theme both are
 * Stone800, so the line was the card's own colour, and in light theme Stone200 on Stone100.
 * Measured from drawn pixels (mdpi, so 1dp is 1px): 40px of card, the divider, 40px of card.
 * The line must stand out (at least 1.3:1) and stay a hairline (at most 2:1). A default (BASE)
 * group must keep its `outlineVariant` line exactly as it was.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w300dp-h200dp-mdpi")
class NimazMenuDividerRaisedTest(private val mode: ThemeMode) {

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

    /** (card colour, divider colour), read from the middle of the drawn group. */
    private fun drawn(level: NimazCardLevel): Pair<Color, Color> {
        val bitmap = composeRule.drawToBitmap {
            NimazTheme(themeMode = mode) {
                NimazMenuGroup(level = level) {
                    Spacer(Modifier.height(40.dp))
                    NimazMenuDivider(inset = false)
                    Spacer(Modifier.height(40.dp))
                }
            }
        }
        val x = 150
        return Color(bitmap.getPixel(x, 20)) to Color(bitmap.getPixel(x, 40))
    }

    @Test
    fun `a divider on a raised group stands out from the card`() {
        val (card, divider) = drawn(NimazCardLevel.RAISED)
        assertWithMessage("$mode: divider $divider on raised card $card")
            .that(contrast(divider, card)).isAtLeast(1.3)
    }

    @Test
    fun `a divider on a raised group is still a hairline, not a rule`() {
        // Full-strength onSurface (black in light, near-white in dark) is 15:1 — a line that
        // shouts over the rows it separates. Stay in the band of a quiet divider.
        val (card, divider) = drawn(NimazCardLevel.RAISED)
        assertWithMessage("$mode: divider $divider on raised card $card")
            .that(contrast(divider, card)).isAtMost(2.0)
    }

    @Test
    fun `a divider on a default group is unchanged`() {
        val (_, divider) = drawn(NimazCardLevel.BASE)
        val expected = if (mode == ThemeMode.DARK) NimazColors.OutlineVariantDark else NimazColors.OutlineVariantLight
        assertWithMessage("$mode").that(divider.toArgb()).isEqualTo(expected.toArgb())
    }
}
