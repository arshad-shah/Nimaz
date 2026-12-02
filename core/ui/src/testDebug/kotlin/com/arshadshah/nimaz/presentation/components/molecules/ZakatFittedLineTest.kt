package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * U23: a zakat tile at 360dp is about 100dp wide, and "PKR 1,234,567.89" did not fit — the plain
 * one-line `Text` cut the last digits off with no sign anything was missing.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ZakatFittedLineTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `a long amount in a tile-sized space is shown in full, smaller, not cut`() {
        val amount = "PKR 1,234,567.89"
        var plain: TextLayoutResult? = null
        var fitted: TextLayoutResult? = null
        composeRule.setThemedContent {
            val style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            Column {
                // What the tile used to draw.
                Text(
                    text = amount,
                    style = style,
                    maxLines = 1,
                    modifier = Modifier.width(TileWidth),
                    onTextLayout = { plain = it },
                )
                FittedLine(
                    text = amount,
                    style = style,
                    color = Color.Unspecified,
                    modifier = Modifier.width(TileWidth),
                    maxLines = 2,
                    onTextLayout = { fitted = it },
                )
            }
        }
        composeRule.waitForIdle()

        // The old tile overflowed its width — digits lost off the edge.
        assertThat(plain!!.hasVisualOverflow).isTrue()
        // The fitted line does not: the whole figure is drawn, no smaller than 11sp (U24).
        assertThat(fitted!!.hasVisualOverflow).isFalse()
        assertThat((0 until fitted!!.lineCount).none { fitted!!.isLineEllipsized(it) }).isTrue()
        assertThat(fitted!!.layoutInput.style.fontSize.value).isAtLeast(11f)
    }
}

/** A hero tile on a 360dp phone: a third of the row, less the tile's padding. */
private val TileWidth = 80.dp
