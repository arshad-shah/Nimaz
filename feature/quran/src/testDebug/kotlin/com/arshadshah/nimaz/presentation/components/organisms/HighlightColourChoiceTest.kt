package com.arshadshah.nimaz.presentation.components.organisms

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.components.molecules.highlightColors
import com.arshadshah.nimaz.presentation.screens.str
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The highlight editor's colours are a pick-one choice made by eye, so they are the app's
 * picture tiles ([com.arshadshah.nimaz.presentation.components.molecules.NimazChoiceTile]): each
 * a radio that says whether it is chosen, with its colour's name under it, in one selectable
 * group. They used to be bare circles with a 3dp ring and a tick, read out as nothing but
 * "Yellow selected" on the chosen one and silence on the rest.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2200dp")
class HighlightColourChoiceTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val saved = mutableListOf<String>()

    private fun render(initialColor: String = "#FDE68A") {
        composeRule.setThemedContent {
            HighlightEditorSheetContent(
                snippet = "the verse of the throne",
                initialColor = initialColor,
                initialNote = "",
                isEditing = false,
                onSave = { color, _ -> saved += color },
                onDelete = null,
                onCancel = {},
            )
        }
    }

    private val radio = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
    private val inGroup = hasAnyAncestor(SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup))

    private fun swatch(name: String) = composeRule.onNode(radio and hasText(name))

    @Test
    fun `every colour is a named radio in one group, and only the starting colour is chosen`() {
        render(initialColor = "#BFDBFE")

        composeRule.onAllNodes(radio and inGroup).assertCountEquals(highlightColors.size)
        swatch(str(R.string.tafseer_colour_blue)).assertIsSelected()
        listOf(
            R.string.tafseer_colour_yellow,
            R.string.tafseer_colour_green,
            R.string.tafseer_colour_pink,
            R.string.tafseer_colour_orange,
        ).forEach { swatch(str(it)).assertIsNotSelected() }
    }

    @Test
    fun `tapping a colour chooses it, and Save keeps the colour tapped`() {
        render()

        swatch(str(R.string.tafseer_colour_pink)).performClick()

        swatch(str(R.string.tafseer_colour_pink)).assertIsSelected()
        swatch(str(R.string.tafseer_colour_yellow)).assertIsNotSelected()
        composeRule.onNodeWithText(str(R.string.save)).performClick()
        assertThat(saved).containsExactly("#FBCFE8")
    }

    @Test
    fun `a highlight saved in a colour no longer offered chooses nothing rather than the wrong one`() {
        render(initialColor = "#123456")

        composeRule.onAllNodes(radio and inGroup).assertCountEquals(highlightColors.size)
        highlightColors.forEach { (_, name) -> swatch(str(name)).assertIsNotSelected() }
        composeRule.onNodeWithText(str(R.string.save)).performClick()
        assertThat(saved).containsExactly("#123456")
    }

    /**
     * Five equal fifths of a 360dp row at 130% text cut the Malay "Merah jambu" to "Mer…" and
     * "Kuning" to "Kuni…". Each tile is as wide as its name now, and the row wraps instead.
     * Native graphics: the legacy font measures every string as one line.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "ms-w360dp-h800dp", fontScale = 1.3f)
    fun `no colour's name is cut on a narrow phone at large text`() {
        render()

        highlightColors.forEach { (_, name) ->
            val label = str(name)
            val results = mutableListOf<TextLayoutResult>()
            composeRule.onNode(hasText(label), useUnmergedTree = true).fetchSemanticsNode()
                .config[SemanticsActions.GetTextLayoutResult].action!!.invoke(results)
            val layout = results.single()
            assertWithMessage("$label is ellipsized").that(layout.isLineEllipsized(0)).isFalse()
            assertWithMessage("$label runs past its box")
                .that(layout.getLineRight(0)).isAtMost(layout.size.width + 0.5f)
        }
    }
}
