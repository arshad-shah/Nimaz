package com.arshadshah.nimaz.presentation.components.atoms

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.performClick
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NimazIconButtonTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `icon button enums are complete`() {
        assertThat(NimazIconButtonStyle.entries).hasSize(4)
        assertThat(NimazIconButtonSize.entries).hasSize(4)
    }

    private fun assertIconButton(style: NimazIconButtonStyle) {
        var clicked = false
        composeRule.setThemedContent {
            NimazIconButton(
                icon = Icons.Default.Star,
                onClick = { clicked = true },
                contentDescription = "btn",
                style = style,
                size = NimazIconButtonSize.LARGE
            )
        }
        composeRule.onNodeWithContentDescription("btn").performClick()
        assertThat(clicked).isTrue()
    }

    @Test
    fun `standard icon button fires click`() = assertIconButton(NimazIconButtonStyle.STANDARD)

    @Test
    fun `filled icon button fires click`() = assertIconButton(NimazIconButtonStyle.FILLED)

    @Test
    fun `filled tonal icon button fires click`() =
        assertIconButton(NimazIconButtonStyle.FILLED_TONAL)

    @Test
    fun `outlined icon button fires click`() = assertIconButton(NimazIconButtonStyle.OUTLINED)

    @Test
    fun `icon button accepts custom colors and disabled state`() {
        composeRule.setThemedContent {
            NimazIconButton(
                icon = Icons.Default.Star,
                onClick = {},
                contentDescription = "custom-btn",
                enabled = false,
                colors = IconButtonDefaults.iconButtonColors()
            )
        }
        composeRule.onNodeWithContentDescription("custom-btn").assertExists()
    }

    @Test
    fun `every style and size reserves a 48dp touch target in the layout`() {
        // Material extends a small button's *touch* bounds to 48dp, but only into space the
        // layout gave it: a 40dp NimazIconButton next to another control had its extra touch area
        // overlapped, while a raw IconButton reserves the full 48dp. The shared button must
        // reserve it too, or migrating to it shrinks the target (U15).
        composeRule.setThemedContent {
            // Scrollable, so sixteen buttons are never squeezed by the screen's width.
            Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                NimazIconButtonStyle.entries.forEach { style ->
                    NimazIconButtonSize.entries.forEach { size ->
                        // The Box wraps whatever space the button takes in the layout.
                        Box(modifier = Modifier.testTag("${style.name}-${size.name}")) {
                            NimazIconButton(
                                icon = Icons.Filled.Star,
                                onClick = {},
                                style = style,
                                size = size,
                                contentDescription = "${style.name}-${size.name}",
                            )
                        }
                    }
                }
            }
        }

        NimazIconButtonStyle.entries.forEach { style ->
            NimazIconButtonSize.entries.forEach { size ->
                composeRule.onNodeWithTag("${style.name}-${size.name}")
                    .assertWidthIsAtLeast(48.dp)
                    .assertHeightIsAtLeast(48.dp)
            }
        }
    }
}
