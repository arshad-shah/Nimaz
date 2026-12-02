package com.arshadshah.nimaz.presentation.components.atoms

import android.graphics.Bitmap
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/**
 * The pill's states, asserted on pixels: "on" is a fill, and a fill is invisible to semantics.
 *
 * mdpi, so one dp is one pixel. The pill sits at the top-left corner: 6dp padding, then 48dp
 * buttons 4dp apart — so the first button's circle is centred at (30, 30) and the second's at
 * (82, 30). Each sample is taken at 18dp above a button's centre: inside its 24dp-radius circle,
 * outside its 22dp icon.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-mdpi")
class NimazActionPillRenderTest {

    @Suppress("DEPRECATION")
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var scheme: ColorScheme

    private fun draw(content: @androidx.compose.runtime.Composable () -> Unit): Bitmap {
        composeRule.setContent {
            NimazTheme(themeMode = ThemeMode.DARK) {
                scheme = MaterialTheme.colorScheme
                Box(
                    modifier = Modifier.fillMaxSize().background(scheme.background),
                    contentAlignment = Alignment.TopStart,
                ) { content() }
            }
        }
        composeRule.waitForIdle()
        val root = composeRule.activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
        return Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888).also {
            root.draw(android.graphics.Canvas(it))
        }
    }

    private fun close(actual: Int, expected: Color, tolerance: Int = 6): Boolean {
        val e = expected.toArgb()
        return abs(android.graphics.Color.red(actual) - android.graphics.Color.red(e)) <= tolerance &&
            abs(android.graphics.Color.green(actual) - android.graphics.Color.green(e)) <= tolerance &&
            abs(android.graphics.Color.blue(actual) - android.graphics.Color.blue(e)) <= tolerance
    }

    @Test
    fun `an on button is a filled circle in the primary, an off one is the bare pill`() {
        val bitmap = draw {
            NimazActionPill {
                NimazPillActionButton(Icons.Default.Bookmark, "On", {}, active = true, toggle = true)
                NimazPillActionButton(Icons.Default.Bookmark, "Off", {}, active = false, toggle = true)
            }
        }
        assertThat(close(bitmap.getPixel(30, 12), scheme.primary)).isTrue()
        assertThat(close(bitmap.getPixel(82, 12), scheme.surfaceContainerHigh)).isTrue()
        // And the padding above the buttons is pill, not button: the even 6dp.
        assertThat(close(bitmap.getPixel(30, 3), scheme.surfaceContainerHigh)).isTrue()
    }

    @Test
    fun `an on button with its own accent fills with that accent`() {
        val bitmap = draw {
            NimazActionPill {
                NimazPillActionButton(
                    Icons.Default.Bookmark, "Sound", {},
                    active = true, activeColor = NimazColors.Gold500, toggle = true,
                )
            }
        }
        assertThat(close(bitmap.getPixel(30, 12), NimazColors.Gold500)).isTrue()
    }

    @Test
    fun `a destructive action is error-tinted and never filled, even when active`() {
        val bitmap = draw {
            NimazActionPill {
                NimazPillActionButton(
                    Icons.Default.Refresh, "Reset", {},
                    active = true, style = NimazPillActionStyle.DESTRUCTIVE,
                )
            }
        }
        // No fill.
        assertThat(close(bitmap.getPixel(30, 12), scheme.surfaceContainerHigh)).isTrue()
        // The icon (19..41 square) is drawn in the error colour.
        var errorInk = 0
        for (x in 19..41) for (y in 19..41) if (close(bitmap.getPixel(x, y), scheme.error, 10)) errorInk++
        assertThat(errorInk).isGreaterThan(20)
    }
}
