package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.arshadshah.nimaz.domain.model.TasbihCategory
import com.arshadshah.nimaz.domain.model.TasbihPreset
import com.arshadshah.nimaz.presentation.components.molecules.tasbih.BeadDesignPickerSheet
import com.arshadshah.nimaz.presentation.components.molecules.tasbih.TasbihTargetSheet
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TasbihSheetsTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private fun samplePreset() = TasbihPreset(
        id = 1L,
        name = "SubhanAllah",
        arabicText = "سُبْحَانَ ٱللَّٰهِ",
        transliteration = "SubhanAllah",
        translation = "Glory be to Allah",
        targetCount = 33,
        category = TasbihCategory.AFTER_PRAYER,
        reference = "Sahih Muslim",
        isDefault = true,
        displayOrder = 0,
        createdAt = 0L,
        updatedAt = 0L
    )

    @Test
    fun `bead design picker sheet renders`() {
        composeRule.setThemedContent {
            BeadDesignPickerSheet(
                selectedKey = "wood",
                onSelect = {},
                leftHanded = false,
                onToggleHanded = {},
                onDismiss = {}
            )
        }
        composeRule.waitForIdle()
        // The modal bottom sheet renders in its own window, so onRoot() is
        // ambiguous; assert a distinctive piece of the sheet's content instead.
        composeRule.onNodeWithText("Left-handed").assertIsDisplayed()
    }

    @Test
    fun `the chosen bead design says it is selected, and a tap picks another`() {
        var picked: String? = null
        composeRule.setThemedContent {
            BeadDesignPickerSheet(
                selectedKey = "wood",
                onSelect = { picked = it },
                leftHanded = false,
                onToggleHanded = {},
                onDismiss = {}
            )
        }
        composeRule.waitForIdle()
        fun bead(label: String) = composeRule.onNode(
            androidx.compose.ui.test.hasText(label) and
                androidx.compose.ui.test.SemanticsMatcher.expectValue(
                    androidx.compose.ui.semantics.SemanticsProperties.Role,
                    androidx.compose.ui.semantics.Role.RadioButton,
                )
        )
        bead("Wood").assertIsSelected()
        bead("Pearl").assertIsNotSelected().performClick()
        assertThat(picked).isEqualTo("pearl")
    }

    @Test
    fun `the target sheet shows the dhikr, Target, Today and Laps`() {
        composeRule.setThemedContent {
            TasbihTargetSheet(
                preset = samplePreset(),
                targetCount = 33,
                totalToday = 66,
                laps = 2,
                onTargetChange = {},
                onDismiss = {}
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("SubhanAllah").assertIsDisplayed()
        composeRule.onNodeWithText("Glory be to Allah").assertIsDisplayed()
        composeRule.onNodeWithText("66").assertIsDisplayed()
        composeRule.onNodeWithText("TODAY").assertIsDisplayed()
        // Changing the dhikr is the header's job now; this sheet no longer offers it.
        composeRule.onNodeWithText("Change Dhikr").assertDoesNotExist()
    }

    @Test
    fun `the target sheet reads as a free count when no dhikr is chosen`() {
        composeRule.setThemedContent {
            TasbihTargetSheet(
                preset = null,
                targetCount = 100,
                totalToday = 0,
                laps = 0,
                onTargetChange = {},
                onDismiss = {}
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Free Count").assertIsDisplayed()
    }

    @Test
    fun `the target sheet shows a preset's reference`() {
        composeRule.setThemedContent {
            TasbihTargetSheet(
                preset = samplePreset(),
                targetCount = 33,
                totalToday = 66,
                laps = 2,
                onTargetChange = {},
                onDismiss = {}
            )
        }
        composeRule.waitForIdle()

        // The reference is what makes a dhikr checkable — "Sahih Muslim" is the difference
        // between a remembrance and a claim about one. It is optional, so it renders only when
        // the preset carries it, which is exactly the arm that goes unnoticed when it breaks.
        composeRule.onNodeWithText("Sahih Muslim").assertIsDisplayed()
    }

    @Test
    fun `a preset with no reference or translation renders neither`() {
        composeRule.setThemedContent {
            TasbihTargetSheet(
                preset = samplePreset().copy(reference = null, translation = null),
                targetCount = 33,
                totalToday = 0,
                laps = 0,
                onTargetChange = {},
                onDismiss = {}
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Sahih Muslim").assertDoesNotExist()
        composeRule.onNodeWithText("Glory be to Allah").assertDoesNotExist()
        composeRule.onNodeWithText("SubhanAllah").assertIsDisplayed()
    }

    @Test
    fun `the target sheet dials the target for a preset too`() {
        var target = 33
        composeRule.setThemedContent {
            TasbihTargetSheet(
                preset = samplePreset(),
                targetCount = 33,
                totalToday = 0,
                laps = 0,
                onTargetChange = { target = it },
                onDismiss = {}
            )
        }
        composeRule.waitForIdle()

        // The stepper used to be offered only for a free count; the chip's sheet offers it for
        // every dhikr, with quick picks.
        composeRule.onNodeWithContentDescription("Increase", substring = true).performClick()
        assertThat(target).isEqualTo(34)

        composeRule.onNodeWithText("99").performClick()
        assertThat(target).isEqualTo(99)
    }

    @Test
    fun `the bead sheet says which way the beads advance`() {
        composeRule.setThemedContent {
            BeadDesignPickerSheet(
                selectedKey = "jade",
                onSelect = {},
                leftHanded = true,
                onToggleHanded = {},
                onDismiss = {}
            )
        }
        composeRule.waitForIdle()

        // The handedness switch has no other confirmation on screen: the strand is a Canvas with
        // no text in it, so this line is the only thing that tells the user what they just
        // changed.
        composeRule.onNodeWithText("Beads advance left → right").assertIsDisplayed()
        composeRule.onNodeWithText("Jade").assertIsDisplayed()
    }
}
