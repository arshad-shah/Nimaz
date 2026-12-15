package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.components.atoms.NimazProgressLineThickness
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The reader's position row: page arrows that stop at the book's ends, a label that is the way
 * into Go to, and a row that folds to a 3dp line while the reader reads on — taking its height
 * with it, so nothing is drawn over the text.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
class NimazReaderPositionRowTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private fun str(id: Int) = context.getString(id)

    private var labelClicks = 0
    private var previous = 0
    private var next = 0

    private fun render(
        previousEnabled: Boolean = true,
        nextEnabled: Boolean = true,
        collapsed: Boolean = false,
    ) {
        composeRule.setThemedContent {
            NimazReaderPositionRow(
                label = "Juz 1 • Page 4",
                progress = 0.3f,
                onLabelClick = { labelClicks++ },
                onPrevious = { previous++ },
                onNext = { next++ },
                goToContentDescription = "Go to, Juz 1, Page 4",
                previousEnabled = previousEnabled,
                nextEnabled = nextEnabled,
                collapsed = collapsed,
            )
        }
    }

    @Test
    fun `the arrows move a page each way and say which`() {
        render()

        composeRule.onNodeWithContentDescription(str(R.string.cd_previous_page)).performClick()
        composeRule.onNodeWithContentDescription(str(R.string.cd_next_page)).performClick()
        composeRule.onNodeWithContentDescription(str(R.string.cd_next_page)).performClick()

        assertThat(previous).isEqualTo(1)
        assertThat(next).isEqualTo(2)
    }

    @Test
    fun `an arrow at the end of the book is disabled`() {
        render(previousEnabled = false, nextEnabled = true)

        composeRule.onNodeWithContentDescription(str(R.string.cd_previous_page)).assertIsNotEnabled()
        composeRule.onNodeWithContentDescription(str(R.string.cd_next_page)).assertIsEnabled()

        composeRule.onNodeWithContentDescription(str(R.string.cd_previous_page)).performClick()
        assertThat(previous).isEqualTo(0)
    }

    @Test
    fun `the last page disables next`() {
        render(previousEnabled = true, nextEnabled = false)

        composeRule.onNodeWithContentDescription(str(R.string.cd_next_page)).assertIsNotEnabled()
    }

    @Test
    fun `the label is one button that reads as Go to and opens it`() {
        render()

        composeRule.onNodeWithContentDescription("Go to, Juz 1, Page 4")
            .assertHasClickAction()
            .performClick()

        assertThat(labelClicks).isEqualTo(1)
    }

    @Test
    fun `the open row is 44dp tall`() {
        render()

        composeRule.onNodeWithTag(NimazReaderPositionRowTags.ROW).assertHeightIsEqualTo(NimazReaderPositionRowHeight)
        composeRule.onNodeWithTag(NimazReaderPositionRowTags.LINE).assertDoesNotExist()
    }

    @Test
    fun `a folded row is only its progress line, and offers no controls`() {
        render(collapsed = true)

        composeRule.onNodeWithTag(NimazReaderPositionRowTags.ROW).assertHeightIsEqualTo(NimazProgressLineThickness)
        composeRule.onNodeWithTag(NimazReaderPositionRowTags.LINE).assertExists()
        composeRule.onNodeWithContentDescription("Go to, Juz 1, Page 4").assertDoesNotExist()
        composeRule.onNodeWithContentDescription(str(R.string.cd_next_page)).assertDoesNotExist()
        // The line is the row's only content now, so it speaks for it.
        composeRule.onNodeWithContentDescription(str(R.string.reader_position_surah_progress)).assertExists()
    }

    @Test
    fun `folding and unfolding animates the height between the two`() {
        var collapsed by mutableStateOf(false)
        composeRule.setThemedContent {
            NimazReaderPositionRow(
                label = "Juz 1 • Page 4",
                progress = 0.3f,
                onLabelClick = {},
                onPrevious = {},
                onNext = {},
                goToContentDescription = "Go to, Juz 1, Page 4",
                collapsed = collapsed,
            )
        }

        collapsed = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(NimazReaderPositionRowTags.ROW).assertHeightIsEqualTo(NimazProgressLineThickness)

        collapsed = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(NimazReaderPositionRowTags.ROW).assertHeightIsEqualTo(NimazReaderPositionRowHeight)
        composeRule.onNodeWithContentDescription("Go to, Juz 1, Page 4").assertIsDisplayed()
    }

    @Test
    fun `the label, both arrows and the track fit a 360dp phone`() {
        render()

        val next = composeRule.onNodeWithContentDescription(str(R.string.cd_next_page)).getUnclippedBoundsInRoot()
        assertThat(next.right.value).isAtMost(360f - 12f + 0.5f)
        composeRule.onNodeWithContentDescription("Go to, Juz 1, Page 4").assertIsDisplayed()
    }
}
