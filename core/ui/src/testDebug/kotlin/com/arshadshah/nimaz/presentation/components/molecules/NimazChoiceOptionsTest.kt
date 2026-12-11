package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardLevel
import com.arshadshah.nimaz.presentation.components.organisms.NimazMenuAction
import com.arshadshah.nimaz.presentation.components.organisms.NimazOverflowMenu
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The option sweep for the stacked choice card family: every slot and flag of
 * [NimazChoiceCard] in both selection states, the compact menu form, the picture tile, the bare
 * mark, and the menus that render choices — the dropdown choice row and an overflow menu that
 * mixes options with commands.
 */
@RunWith(RobolectricTestRunner::class)
class NimazChoiceOptionsTest {
    @get:Rule
    val composeRule = createComponentComposeRule()

    private fun radio(text: String) =
        hasText(text) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)

    @Test
    fun `every slot renders, chosen and not, in both card sizes`() {
        composeRule.setThemedContent {
            Column {
                listOf(true, false).forEach { compact ->
                    listOf(true, false).forEach { chosen ->
                        val tag = "c$compact-s$chosen"
                        NimazChoiceCard(
                            title = buildAnnotatedString { append("Annotated $tag") },
                            selected = chosen,
                            onClick = {},
                            subtitle = "Sub $tag",
                            titleFontFamily = FontFamily.Serif,
                            subtitleStyle = MaterialTheme.typography.labelSmall,
                            icon = if (compact) Icons.Default.DarkMode else null,
                            leading = { Text("L$tag") },
                            trailing = { Text("T$tag") },
                            supporting = { Text("S$tag") },
                            enabled = !chosen || !compact,
                            level = if (compact) NimazCardLevel.RAISED else NimazCardLevel.NESTED,
                            compact = compact,
                            subtitleMaxLines = 1,
                        )
                    }
                }
                NimazChoiceCard(
                    title = "Leading only",
                    selected = false,
                    onClick = {},
                    leading = { Text("LO") },
                    compact = true,
                )
                NimazChoiceMark(selected = false)
                NimazChoiceMark(selected = true)
            }
        }
        composeRule.onNode(radio("Annotated cfalse-strue")).assertIsSelected()
        composeRule.onNode(radio("Annotated ctrue-sfalse")).assertIsNotSelected()
        composeRule.onNode(radio("Annotated ctrue-strue")).assertIsNotEnabled()
        composeRule.onNodeWithText("Sctrue-strue", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("Tcfalse-sfalse", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("Lcfalse-sfalse", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("LO", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `a circular picture tile renders its picture, chosen or not`() {
        composeRule.setThemedContent {
            Column {
                listOf(true, false).forEach { chosen ->
                    NimazChoiceTile(
                        label = "Bead $chosen",
                        selected = chosen,
                        onClick = {},
                        pictureModifier = Modifier.size(40.dp),
                        pictureShape = CircleShape,
                    ) { Text("P$chosen") }
                }
            }
        }
        composeRule.onNode(radio("Bead true")).assertIsSelected()
        composeRule.onNodeWithText("Pfalse", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `a dropdown choice row carries its icon, description and disabled state`() {
        var picked = 0
        composeRule.setThemedContent {
            NimazDropdownMenu(expanded = true, onDismissRequest = {}) {
                NimazDropdownChoiceList(items = listOf("Page", "List")) { mode ->
                    NimazDropdownChoiceRow(
                        text = mode,
                        selected = mode == "Page",
                        onClick = { picked++ },
                        description = "$mode view",
                        leadingIcon = if (mode == "Page") Icons.Default.LightMode else null,
                        enabled = mode == "Page",
                    )
                }
            }
        }
        composeRule.onNode(radio("Page")).assertIsSelected()
        composeRule.onNode(radio("List")).assertIsNotEnabled().performClick()
        assertThat(picked).isEqualTo(0)
    }

    @Test
    fun `an overflow menu renders its options as choices and its commands as rows`() {
        var chosen: String? = null
        var shared = 0
        composeRule.setThemedContent {
            NimazOverflowMenu(
                actions = listOf(
                    NimazMenuAction("Translation", Icons.Default.LightMode, { chosen = "t" }, selected = true),
                    NimazMenuAction("Mushaf", Icons.Default.DarkMode, { chosen = "m" }, selected = false),
                    NimazMenuAction("Share", Icons.Default.LightMode, { shared++ }),
                    NimazMenuAction("Delete", Icons.Default.DarkMode, {}, destructive = true, enabled = false),
                ),
                contentDescription = "More",
            )
        }
        composeRule.onNodeWithContentDescription("More").performClick()
        composeRule.onNode(radio("Translation")).assertIsSelected()
        composeRule.onNode(radio("Mushaf")).assertIsNotSelected().performClick()
        assertThat(chosen).isEqualTo("m")
        composeRule.onNodeWithContentDescription("More").performClick()
        composeRule.onNodeWithText("Share").performClick()
        assertThat(shared).isEqualTo(1)
    }

    @Test
    fun `a select field with an icon and no label titles its sheet with the placeholder`() {
        composeRule.setThemedContent {
            NimazDropdownField(
                items = listOf(
                    NimazDropdownItem("std", "Standard", "Shafi'i", leadingIcon = Icons.Default.LightMode),
                    NimazDropdownItem("han", "Hanafi", textFontFamily = FontFamily.Serif),
                ),
                selected = "std",
                onSelected = {},
                placeholder = "Asr method",
            )
        }
        composeRule.onNodeWithText("Standard").performClick()
        composeRule.onNodeWithText("Asr method").assertExists()
        composeRule.onNode(radio("Hanafi")).assertIsNotSelected()
    }
}
