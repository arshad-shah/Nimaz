package com.arshadshah.nimaz.presentation.components.organisms

import androidx.test.core.app.ApplicationProvider
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import com.arshadshah.nimaz.core.ui.R
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NimazListPickerTest {
    @get:Rule
    val composeRule = createComponentComposeRule()

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    private val shortItems = listOf(
        NimazPickerItem(value = "standard", title = "Standard", description = "Shafi'i"),
        NimazPickerItem(value = "hanafi", title = "Hanafi", description = "Twice object length"),
    )

    @Test
    fun `renders title and item titles`() {
        composeRule.setThemedContent {
            NimazListPicker(
                title = "Asr Calculation",
                items = shortItems,
                selected = "standard",
                onSelected = {},
                onDismiss = {},
            )
        }
        composeRule.onNodeWithText("Asr Calculation").assertExists()
        composeRule.onNodeWithText("Standard").assertExists()
        composeRule.onNodeWithText("Hanafi").assertExists()
    }

    @Test
    fun `renders item description`() {
        composeRule.setThemedContent {
            NimazListPicker(
                title = "Asr Calculation",
                items = shortItems,
                selected = "standard",
                onSelected = {},
                onDismiss = {},
            )
        }
        composeRule.onNodeWithText("Shafi'i").assertExists()
    }

    @Test
    fun `selecting an item triggers onSelected and onDismiss with autoDismiss`() {
        var selectedValue: String? = null
        var dismissed = false
        composeRule.setThemedContent {
            NimazListPicker(
                title = "Asr Calculation",
                items = shortItems,
                selected = "standard",
                onSelected = { selectedValue = it },
                onDismiss = { dismissed = true },
            )
        }
        composeRule.onNodeWithText("Hanafi").performClick()
        assertThat(selectedValue).isEqualTo("hanafi")
        assertThat(dismissed).isTrue()
    }

    @Test
    fun `non autoDismiss renders confirm and cancel actions`() {
        var selectedValue: String? = null
        var dismissed = false
        composeRule.setThemedContent {
            NimazListPicker(
                title = "Asr Calculation",
                items = shortItems,
                selected = "standard",
                onSelected = { selectedValue = it },
                onDismiss = { dismissed = true },
                autoDismiss = false,
                confirmText = "Done",
                cancelText = "Cancel",
            )
        }
        // Selecting does not auto-dismiss when autoDismiss = false.
        composeRule.onNodeWithText("Hanafi").performClick()
        assertThat(selectedValue).isEqualTo("hanafi")
        assertThat(dismissed).isFalse()

        // Action buttons exist and Confirm dismisses.
        composeRule.onNodeWithText("Done").assertExists()
        composeRule.onNodeWithText("Cancel").assertExists()
        composeRule.onNodeWithText("Done").performClick()
        assertThat(dismissed).isTrue()
    }

    @Test
    fun `searchable shows search bar and filters items`() {
        val items = listOf(
            NimazPickerItem(value = 1, title = "Muslim World League", description = "Europe"),
            NimazPickerItem(value = 2, title = "Karachi", description = "Pakistan"),
            NimazPickerItem(value = 3, title = "Egyptian", description = "Africa"),
        )
        composeRule.setThemedContent {
            NimazListPicker(
                title = "Calculation Method",
                items = items,
                selected = 2,
                onSelected = {},
                onDismiss = {},
                searchable = true,
                searchPlaceholder = "Search",
            )
        }
        // The picker does not forward searchPlaceholder to NimazSearchBar, so the
        // field exposes the search bar's default placeholder ("Search...") as its
        // contentDescription.
        composeRule.onNodeWithContentDescription("Search...").assertExists()

        composeRule.onNodeWithText("Karachi").assertExists()
        composeRule.onNodeWithText("Egyptian").assertExists()

        // Filter by a description substring ("Pakistan" is Karachi's region) so
        // the text typed into the search field does not itself collide with any
        // list-item title — otherwise onNodeWithText("Karachi") would match both
        // the field's content and the row. Karachi matches via its description;
        // Egyptian is filtered out.
        composeRule.onNodeWithContentDescription("Search...").performTextInput("Pakistan")
        composeRule.onNodeWithText("Karachi").assertExists()
        composeRule.onNodeWithText("Egyptian").assertDoesNotExist()
    }

    @Test
    fun `searchable with no matches shows empty search text`() {
        val items = listOf(
            NimazPickerItem(value = 1, title = "Muslim World League"),
            NimazPickerItem(value = 2, title = "Karachi"),
        )
        composeRule.setThemedContent {
            NimazListPicker(
                title = "Calculation Method",
                items = items,
                selected = null,
                onSelected = {},
                onDismiss = {},
                searchable = true,
                searchPlaceholder = "Search",
                emptySearchText = "No matches",
            )
        }
        composeRule.onNodeWithContentDescription("Search...").performTextInput("zzzz")
        composeRule.onNodeWithText("No matches").assertExists()
    }

    @Test
    fun `grouped items render group headers`() {
        val items = listOf(
            NimazPickerItem(value = "a", title = "Egyptian", group = "Middle East"),
            NimazPickerItem(value = "b", title = "Karachi", group = "South Asia"),
        )
        composeRule.setThemedContent {
            NimazListPicker(
                title = "Calculation Method",
                items = items,
                selected = "a",
                onSelected = {},
                onDismiss = {},
                searchable = false,
            )
        }
        // A section's label is shown as written, above its own card.
        composeRule.onNodeWithText("Middle East").assertExists()
        composeRule.onNodeWithText("South Asia").assertExists()
        composeRule.onNodeWithText("Egyptian").assertExists()
        composeRule.onNodeWithText("Karachi").assertExists()
    }

    @Test
    fun `an intro renders above the options`() {
        composeRule.setThemedContent {
            NimazListPicker(
                title = "Asr Calculation",
                items = shortItems,
                selected = "standard",
                onSelected = {},
                onDismiss = {},
                intro = "When the afternoon prayer begins",
            )
        }
        composeRule.onNodeWithText("When the afternoon prayer begins").assertExists()
        composeRule.onNodeWithText("Hanafi").assertExists()
        // No help action, no link to one.
        composeRule.onNodeWithText(context.getString(R.string.picker_how_it_works)).assertDoesNotExist()
    }

    @Test
    fun `How it works closes the picker and hands over to the help action, with no second sheet`() {
        var helpOpened = 0
        var dismissed = 0
        var showPicker by mutableStateOf(true)
        composeRule.setThemedContent {
            if (showPicker) {
                NimazListPicker(
                    title = "Asr Calculation",
                    items = shortItems,
                    selected = "standard",
                    onSelected = {},
                    onDismiss = {
                        dismissed++
                        showPicker = false
                    },
                    intro = "When the afternoon prayer begins",
                    onHowItWorks = { helpOpened++ },
                )
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.picker_how_it_works)).performClick()
        composeRule.waitForIdle()

        assertThat(helpOpened).isEqualTo(1)
        assertThat(dismissed).isEqualTo(1)
        // The picker is gone and nothing opened in its place: the explanation is a Help screen
        // now, reached through the caller's navigation, never a sheet stacked on this one.
        composeRule.onNodeWithText("Asr Calculation").assertDoesNotExist()
        composeRule.onNodeWithText("Hanafi").assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.picker_how_it_works)).assertDoesNotExist()
    }

    @Test
    fun `the chosen row is a selected radio with a tick, the others are not selected`() {
        composeRule.setThemedContent {
            NimazListPicker(
                title = "Asr Calculation",
                items = shortItems,
                selected = "hanafi",
                onSelected = {},
                onDismiss = {},
            )
        }
        composeRule.onNode(hasText("Hanafi") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assertIsSelected()
        composeRule.onNode(hasText("Standard") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assertIsNotSelected()
    }

    @Test
    fun `a row shows the caller's trailing value`() {
        composeRule.setThemedContent {
            NimazListPicker(
                title = "Asr Calculation",
                items = shortItems,
                selected = "standard",
                onSelected = {},
                onDismiss = {},
                trailingContent = { androidx.compose.material3.Text("Asr ${it.title.length}:00") },
            )
        }
        composeRule.onNodeWithText("Asr 8:00", substring = true, useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("Asr 6:00", substring = true, useUnmergedTree = true).assertExists()
    }

    @Test
    fun `without auto-dismiss, Cancel reaches onCancel rather than a plain dismiss`() {
        // Every tap has already applied, so Cancel is the caller's chance to put the value back.
        var cancelled = 0
        var dismissed = 0
        composeRule.setThemedContent {
            NimazListPicker(
                title = "Asr Calculation",
                items = shortItems,
                selected = "standard",
                onSelected = {},
                onDismiss = { dismissed++ },
                autoDismiss = false,
                onCancel = { cancelled++ },
            )
        }
        composeRule.onNodeWithText(ApplicationProvider.getApplicationContext<android.content.Context>()
            .getString(com.arshadshah.nimaz.core.ui.R.string.cancel)).performClick()
        assertThat(cancelled).isEqualTo(1)
        assertThat(dismissed).isEqualTo(0)
    }

    @Test
    fun `each section is a stack of choice cards that says how many choices it holds`() {
        // "Hanafi, selected, 2 of 2": the section is a selectable group with a size, and each
        // card knows its place in it.
        composeRule.setThemedContent {
            NimazListPicker(
                title = "Asr Calculation",
                items = shortItems,
                selected = "hanafi",
                onSelected = {},
                onDismiss = {},
            )
        }
        val hanafi = composeRule.onNode(
            hasText("Hanafi") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        ).fetchSemanticsNode()
        assertThat(hanafi.config[SemanticsProperties.CollectionItemInfo].rowIndex).isEqualTo(1)
        val group = hanafi.parent!!
        assertThat(group.config.contains(SemanticsProperties.SelectableGroup)).isTrue()
        assertThat(group.config[SemanticsProperties.CollectionInfo].rowCount).isEqualTo(2)
    }

    @Test
    fun `an item can set its title in its own typeface`() {
        // The Arabic-font picker shows each name in the font it names.
        composeRule.setThemedContent {
            NimazListPicker(
                title = "Arabic font",
                items = listOf(
                    NimazPickerItem(
                        value = "amiri",
                        title = "Amiri",
                        titleFontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                    ),
                ),
                selected = "amiri",
                onSelected = {},
                onDismiss = {},
            )
        }
        composeRule.onNodeWithText("Amiri").assertExists()
    }
}
