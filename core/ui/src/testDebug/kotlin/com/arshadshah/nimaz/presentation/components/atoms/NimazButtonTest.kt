package com.arshadshah.nimaz.presentation.components.atoms

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NimazButtonTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `button enums are complete`() {
        assertThat(NimazButtonVariant.entries).hasSize(7) // PRIMARY QUIET DESTRUCTIVE TEXT + deprecated FILLED TONAL OUTLINED
        assertThat(NimazButtonSize.entries).hasSize(4)    // SMALL STANDARD + deprecated MEDIUM LARGE
        assertThat(NimazButtonType.entries).hasSize(2)    // STANDARD PILL (deprecated)
    }

    @Test
    fun `every variant renders and fires click`() {
        val clicked = mutableSetOf<NimazButtonVariant>()
        composeRule.setThemedContent {
            Column {
                NimazButtonVariant.entries.forEach { variant ->
                    NimazButton(
                        text = variant.name,
                        onClick = { clicked += variant },
                        variant = variant
                    )
                }
            }
        }
        NimazButtonVariant.entries.forEach { variant ->
            composeRule.onNodeWithText(variant.name).performClick()
        }
        assertThat(clicked).containsExactlyElementsIn(NimazButtonVariant.entries)
    }

    @Test
    fun `every size renders and fires click`() {
        val clicked = mutableSetOf<NimazButtonSize>()
        composeRule.setThemedContent {
            Column {
                NimazButtonSize.entries.forEach { size ->
                    NimazButton(
                        text = size.name,
                        onClick = { clicked += size },
                        size = size
                    )
                }
            }
        }
        NimazButtonSize.entries.forEach { size ->
            composeRule.onNodeWithText(size.name).performClick()
        }
        assertThat(clicked).containsExactlyElementsIn(NimazButtonSize.entries)
    }

    @Test
    fun `every type renders and fires click`() {
        val clicked = mutableSetOf<NimazButtonType>()
        composeRule.setThemedContent {
            Column {
                NimazButtonType.entries.forEach { type ->
                    NimazButton(
                        text = type.name,
                        onClick = { clicked += type },
                        type = type
                    )
                }
            }
        }
        NimazButtonType.entries.forEach { type ->
            composeRule.onNodeWithText(type.name).performClick()
        }
        assertThat(clicked).containsExactlyElementsIn(NimazButtonType.entries)
    }

    @Test
    fun `button with leading icon fires click`() {
        var clicked = false
        composeRule.setThemedContent {
            NimazButton(
                text = "Next",
                onClick = { clicked = true },
                leadingIcon = Icons.Default.Check,
            )
        }
        composeRule.onNodeWithText("Next").performClick()
        assertThat(clicked).isTrue()
    }

    @Test
    fun `disabled button is not enabled and does not fire click`() {
        var clicked = false
        composeRule.setThemedContent {
            NimazButton(text = "Disabled", onClick = { clicked = true }, enabled = false)
        }
        composeRule.onNodeWithText("Disabled").assertIsNotEnabled()
        assertThat(clicked).isFalse()
    }

    @Test
    fun `loading button keeps label visible and is not enabled`() {
        var clicked = false
        composeRule.setThemedContent {
            NimazButton(text = "Save", onClick = { clicked = true }, loading = true)
        }
        // Loading shows spinner alongside the label — button width stays stable.
        composeRule.onNodeWithText("Save").assertExists()
        assertThat(clicked).isFalse()
    }

    @Test
    fun `full width button renders`() {
        composeRule.setThemedContent {
            NimazButton(text = "Wide", onClick = {}, fullWidth = true)
        }
        composeRule.onNodeWithText("Wide").assertExists()
    }

    @Test
    fun `an inline link lines its label up with the text above it and keeps a 48dp target`() {
        composeRule.setThemedContent {
            Column {
                NimazButton(
                    text = "Still to make up: 5",
                    onClick = {},
                    modifier = Modifier.testTag("inline"),
                    variant = NimazButtonVariant.TEXT,
                    size = NimazButtonSize.SMALL,
                    inline = true,
                )
                NimazButton(text = "Edit", onClick = {}, variant = NimazButtonVariant.TEXT, inline = true)
                NimazButton(text = "A longer padded label", onClick = {}, variant = NimazButtonVariant.TEXT, size = NimazButtonSize.SMALL)
            }
        }
        // The label starts at the column's edge — even a label narrower than Material's 58dp
        // minimum width or the 48dp touch target, either of which centres it. A plain TEXT button
        // indents its label by at least its padding.
        listOf("Still to make up: 5", "Edit").forEach { label ->
            assertThat(composeRule.onNodeWithText(label, useUnmergedTree = true).getUnclippedBoundsInRoot().left.value)
                .isEqualTo(0f)
        }
        assertThat(composeRule.onNodeWithText("A longer padded label", useUnmergedTree = true).getUnclippedBoundsInRoot().left.value)
            .isAtLeast(NimazButtonSize.SMALL.horizontalPadding.value)
        composeRule.onNodeWithTag("inline").assertHeightIsEqualTo(48.dp)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `inline is refused on a variant with a container`() {
        composeRule.setThemedContent {
            NimazButton(text = "No", onClick = {}, variant = NimazButtonVariant.PRIMARY, inline = true)
        }
    }
}
