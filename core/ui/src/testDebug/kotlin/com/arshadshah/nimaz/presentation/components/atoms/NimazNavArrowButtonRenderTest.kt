package com.arshadshah.nimaz.presentation.components.atoms

import android.graphics.Bitmap
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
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
 * A disabled arrow is the enabled one at 0.38, not a different, fainter drawing.
 *
 * It used to swap to `outlineVariant` for both its ring and its chevron, which on the dark theme
 * nearly vanished into the background — the reader's first page looked like it had no Back arrow
 * at all rather than a Back arrow that does nothing yet. Measured as how far each arrow's pixels
 * stand from the background: the disabled one should carry roughly 0.38 of the enabled one's ink.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-mdpi")
class NimazNavArrowButtonRenderTest {

    @Suppress("DEPRECATION")
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `a disabled arrow keeps its shape at 0_38 rather than fading out`() {
        var background = 0
        composeRule.setContent {
            NimazTheme(themeMode = ThemeMode.DARK) {
                background = MaterialTheme.colorScheme.background.toArgb()
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        NimazNavArrowButton(NavArrowDirection.NEXT, {}, "on", size = 60.dp)
                        NimazNavArrowButton(
                            NavArrowDirection.NEXT, {}, "off", size = 60.dp, enabled = false,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val root = composeRule.activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
        val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(android.graphics.Canvas(bitmap))

        fun ink(left: Int): Double {
            var total = 0.0
            for (x in left until left + 60) for (y in 0 until 60) {
                val p = bitmap.getPixel(x, y)
                total += abs(android.graphics.Color.red(p) - android.graphics.Color.red(background)) +
                    abs(android.graphics.Color.green(p) - android.graphics.Color.green(background)) +
                    abs(android.graphics.Color.blue(p) - android.graphics.Color.blue(background))
            }
            return total
        }

        val ratio = ink(80) / ink(0)
        assertThat(ratio).isAtLeast(0.30)
        assertThat(ratio).isAtMost(0.46)
    }
}
