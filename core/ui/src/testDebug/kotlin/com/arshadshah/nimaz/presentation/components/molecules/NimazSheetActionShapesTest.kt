package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The sheet's action grid on the shape its pairing logic is easiest to get wrong: a wide action
 * with nothing pending before it, then a pair that closes with nothing left to flush.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
class NimazSheetActionShapesTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private fun action(label: String, tint: Color? = null, selected: Boolean = false) =
        NimazSheetAction(
            icon = Icons.Filled.Star,
            label = label,
            onClick = {},
            tint = tint,
            selected = selected,
        )

    @Test
    fun `an action grid handles a lone wide action and a trailing pair`() {
        // The row builder's remaining shapes: a wide action with nothing pending before it, and a
        // pair that closes cleanly with nothing left to flush.
        composeRule.setThemedContent {
            NimazSheetActionGrid(
                actions = listOf(
                    action("Wide first").copy(wide = true),
                    action("Left"),
                    action("Right"),
                ),
                modifier = Modifier,
            )
        }

        val wide = composeRule.onNodeWithText("Wide first").fetchSemanticsNode().positionInRoot.y
        val left = composeRule.onNodeWithText("Left").fetchSemanticsNode().positionInRoot.y
        val right = composeRule.onNodeWithText("Right").fetchSemanticsNode().positionInRoot.y

        assertThat(wide).isLessThan(left)
        assertThat(left).isEqualTo(right)
    }
}
