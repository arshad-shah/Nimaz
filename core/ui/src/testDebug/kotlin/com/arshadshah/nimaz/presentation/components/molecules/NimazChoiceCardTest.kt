package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardLevel
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NimazChoiceCardTest {
    @get:Rule
    val composeRule = createComponentComposeRule()

    private fun radio(text: String) =
        hasText(text) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)

    @Test
    fun `every card is a radio, and only the chosen one is selected`() {
        composeRule.setThemedContent {
            NimazChoiceList(items = listOf("Light", "Dark")) { item ->
                NimazChoiceCard(title = item, selected = item == "Dark", onClick = {})
            }
        }
        composeRule.onNode(radio("Dark")).assertIsSelected()
        composeRule.onNode(radio("Light")).assertIsNotSelected()
    }

    @Test
    fun `tapping a card calls onClick`() {
        var clicked = false
        composeRule.setThemedContent {
            NimazChoiceCard(title = "Hanafi", selected = false, onClick = { clicked = true })
        }
        composeRule.onNodeWithText("Hanafi").performClick()
        assertThat(clicked).isTrue()
    }

    @Test
    fun `the stack is a selectable group that says how many choices it holds`() {
        composeRule.setThemedContent {
            NimazChoiceList(
                items = listOf("A", "B", "C", "D", "E"),
                modifier = Modifier.testTag("list"),
            ) { item ->
                NimazChoiceCard(title = item, selected = item == "B", onClick = {})
            }
        }
        val group = composeRule.onNodeWithTag("list").fetchSemanticsNode().config
        assertThat(group[SemanticsProperties.SelectableGroup]).isEqualTo(Unit)
        assertThat(group[SemanticsProperties.CollectionInfo].rowCount).isEqualTo(5)
        // "B, selected, 2 of 5": the second card knows it is row index 1.
        val b = composeRule.onNode(radio("B")).fetchSemanticsNode().config
        assertThat(b[SemanticsProperties.CollectionItemInfo].rowIndex).isEqualTo(1)
    }

    @Test
    fun `a chosen card is exactly as tall and wide as an unchosen one`() {
        composeRule.setThemedContent {
            NimazChoiceList(items = listOf(false, true)) { chosen ->
                NimazChoiceCard(
                    title = "Same words",
                    subtitle = "Same subtitle",
                    icon = Icons.Default.DarkMode,
                    selected = chosen,
                    onClick = {},
                    modifier = Modifier.testTag("card-$chosen"),
                )
            }
        }
        val off = composeRule.onNodeWithTag("card-false").getBoundsInRoot()
        val on = composeRule.onNodeWithTag("card-true").getBoundsInRoot()
        assertThat(on.bottom - on.top).isEqualTo(off.bottom - off.top)
        assertThat(on.right - on.left).isEqualTo(off.right - off.left)
    }

    @Test
    fun `the chosen tint is opaque, so an elevated card never shows a shadow through it`() {
        var chosen = Color.Unspecified
        var base = Color.Unspecified
        var primary = Color.Unspecified
        composeRule.setThemedContent {
            base = NimazChoiceDefaults.containerColor(NimazCardLevel.RAISED)
            chosen = NimazChoiceDefaults.selectedContainerColor(NimazCardLevel.RAISED)
            primary = MaterialTheme.colorScheme.primary
        }
        assertThat(chosen.alpha).isEqualTo(1f)
        assertThat(chosen).isNotEqualTo(base)
        assertThat(chosen).isNotEqualTo(primary)
    }

    @Test
    fun `trailing content handles its own taps without choosing the card`() {
        var cardClicks = 0
        var playClicks = 0
        composeRule.setThemedContent {
            NimazChoiceCard(
                title = "Mishary",
                selected = false,
                onClick = { cardClicks++ },
                trailing = {
                    com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton(
                        icon = Icons.Default.DarkMode,
                        contentDescription = "Play",
                        onClick = { playClicks++ },
                    )
                },
            )
        }
        composeRule.onNode(
            SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Play"))
        ).performClick()
        assertThat(playClicks).isEqualTo(1)
        assertThat(cardClicks).isEqualTo(0)
    }

    @Test
    fun `a wide adaptive list lays its cards two to a row`() {
        composeRule.setThemedContent {
            NimazChoiceList(
                items = listOf("One", "Two", "Three"),
                adaptiveColumns = true,
                // Robolectric's default screen is a phone; force the list wider than it.
                modifier = Modifier.requiredWidth(720.dp),
            ) { item ->
                NimazChoiceCard(
                    title = item,
                    selected = false,
                    onClick = {},
                    modifier = Modifier.testTag(item),
                )
            }
        }
        val one = composeRule.onNodeWithTag("One").getBoundsInRoot()
        val two = composeRule.onNodeWithTag("Two").getBoundsInRoot()
        val three = composeRule.onNodeWithTag("Three").getBoundsInRoot()
        assertThat(two.top).isEqualTo(one.top)
        assertThat(two.left).isGreaterThan(one.left)
        assertThat(three.top).isGreaterThan(one.top)
        // Second row, first column: TalkBack hears "row 2, column 1".
        val info = composeRule.onNode(radio("Three")).fetchSemanticsNode()
            .config[SemanticsProperties.CollectionItemInfo]
        assertThat(info.rowIndex).isEqualTo(1)
        assertThat(info.columnIndex).isEqualTo(0)
    }

    @Test
    fun `a narrow adaptive list stays one column`() {
        composeRule.setThemedContent {
            NimazChoiceList(
                items = listOf("One", "Two"),
                adaptiveColumns = true,
                modifier = Modifier.requiredWidth(400.dp),
            ) { item ->
                NimazChoiceCard(title = item, selected = false, onClick = {}, modifier = Modifier.testTag(item))
            }
        }
        val one = composeRule.onNodeWithTag("One").getBoundsInRoot()
        val two = composeRule.onNodeWithTag("Two").getBoundsInRoot()
        assertThat(two.top).isGreaterThan(one.top)
    }

    @Test
    fun `a custom leading slot renders`() {
        composeRule.setThemedContent {
            NimazChoiceCard(
                title = "English",
                subtitle = "English",
                selected = true,
                onClick = {},
                leading = { Text("EN") },
            )
        }
        composeRule.onNodeWithText("EN").assertExists()
    }

    @Test
    fun `a disabled card keeps its radio semantics and cannot be chosen`() {
        // Moved from NimazRowGeometryTest when pick-one rows left NimazMenuItem.
        var picked = 0
        composeRule.setThemedContent {
            NimazChoiceList(items = listOf("On", "Off")) { item ->
                NimazChoiceCard(
                    title = item,
                    selected = item == "On",
                    enabled = false,
                    onClick = { picked++ },
                    icon = if (item == "On") Icons.Default.DarkMode else null,
                    leading = if (item == "Off") ({ Text("TR") }) else null,
                )
            }
        }
        composeRule.onNode(radio("On")).assertIsSelected().assertIsNotEnabled()
        composeRule.onNode(radio("Off")).assertIsNotSelected()
        composeRule.onNodeWithText("Off").performClick()
        assertThat(picked).isEqualTo(0)
    }

    @Test
    fun `a picture tile is a radio that says whether it is chosen, and taps choose it`() {
        var picked: String? = null
        composeRule.setThemedContent {
            androidx.compose.foundation.layout.Row {
                listOf("Wood", "Pearl").forEach { name ->
                    NimazChoiceTile(
                        label = name,
                        selected = name == "Pearl",
                        onClick = { picked = name },
                    ) {}
                }
            }
        }
        composeRule.onNode(radio("Pearl")).assertIsSelected()
        composeRule.onNode(radio("Wood")).assertIsNotSelected()
        composeRule.onNodeWithText("Wood").performClick()
        assertThat(picked).isEqualTo("Wood")
    }
}
