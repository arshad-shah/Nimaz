package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.presentation.components.atoms.NimazPillActionButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazPillSize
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

@RunWith(RobolectricTestRunner::class)
class NimazReaderBottomBarTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `renders pill action content`() {
        composeRule.setThemedContent {
            NimazReaderBottomBar(
                currentPage = 1,
                pageCount = 4,
                onPrev = {},
                onNext = {},
                prevContentDescription = "Previous page",
                nextContentDescription = "Next page"
            ) {
                Text("Highlight")
            }
        }
        composeRule.onNodeWithText("Highlight").assertExists()
    }

    @Test
    fun `chevrons render when pager has multiple pages`() {
        composeRule.setThemedContent {
            NimazReaderBottomBar(
                currentPage = 1,
                pageCount = 4,
                onPrev = {},
                onNext = {},
                prevContentDescription = "Previous page",
                nextContentDescription = "Next page"
            ) { Text("Pill") }
        }
        composeRule.onNodeWithContentDescription("Previous page").assertExists()
        composeRule.onNodeWithContentDescription("Next page").assertExists()
    }

    @Test
    fun `prev chevron fires when enabled`() {
        var fired = false
        composeRule.setThemedContent {
            NimazReaderBottomBar(
                currentPage = 2,
                pageCount = 4,
                onPrev = { fired = true },
                onNext = {},
                prevContentDescription = "Previous page",
                nextContentDescription = "Next page"
            ) { Text("Pill") }
        }
        composeRule.onNodeWithContentDescription("Previous page").performClick()
        assertThat(fired).isTrue()
    }

    @Test
    fun `next chevron fires when enabled`() {
        var fired = false
        composeRule.setThemedContent {
            NimazReaderBottomBar(
                currentPage = 0,
                pageCount = 4,
                onPrev = {},
                onNext = { fired = true },
                prevContentDescription = "Previous page",
                nextContentDescription = "Next page"
            ) { Text("Pill") }
        }
        composeRule.onNodeWithContentDescription("Next page").performClick()
        assertThat(fired).isTrue()
    }

    @Test
    fun `prev chevron disabled on first page`() {
        composeRule.setThemedContent {
            NimazReaderBottomBar(
                currentPage = 0,
                pageCount = 4,
                onPrev = {},
                onNext = {},
                prevContentDescription = "Previous page",
                nextContentDescription = "Next page"
            ) { Text("Pill") }
        }
        composeRule.onNodeWithContentDescription("Previous page").assertIsNotEnabled()
    }

    @Test
    fun `next chevron disabled on last page`() {
        composeRule.setThemedContent {
            NimazReaderBottomBar(
                currentPage = 3,
                pageCount = 4,
                onPrev = {},
                onNext = {},
                prevContentDescription = "Previous page",
                nextContentDescription = "Next page"
            ) { Text("Pill") }
        }
        composeRule.onNodeWithContentDescription("Next page").assertIsNotEnabled()
    }

    @Test
    fun `single page hides chevrons`() {
        composeRule.setThemedContent {
            NimazReaderBottomBar(
                currentPage = 0,
                pageCount = 1,
                onPrev = {},
                onNext = {},
                prevContentDescription = "Previous page",
                nextContentDescription = "Next page"
            ) { Text("Pill") }
        }
        composeRule.onNodeWithText("Pill").assertExists()
        composeRule.onNodeWithContentDescription("Previous page").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Next page").assertDoesNotExist()
    }

    @Test
    fun `long pager shows counter indicator`() {
        composeRule.setThemedContent {
            NimazReaderBottomBar(
                currentPage = 7,
                pageCount = 30,
                onPrev = {},
                onNext = {},
                prevContentDescription = "Previous page",
                nextContentDescription = "Next page"
            ) { Text("Pill") }
        }
        composeRule.onNodeWithText("8 / 30").assertExists()
    }

    @Test
    fun `a short pager says where you are in words, not in dots`() {
        // Dua's two-page reader showed two dots; every reader now shows "current / total".
        composeRule.setThemedContent {
            NimazReaderBottomBar(
                currentPage = 0,
                pageCount = 2,
                onPrev = {},
                onNext = {},
                prevContentDescription = "Previous page",
                nextContentDescription = "Next page"
            ) { Text("Pill") }
        }
        composeRule.onNodeWithText("1 / 2").assertExists()
    }

    @Test
    fun `a caller can name its own position and its own limits`() {
        // Tafseer: the arrows move through commentary pages first and then on to the next
        // verse, so "can go back" is not "is past the first verse", and the indicator names the
        // verse, not the page.
        var prev = 0
        composeRule.setThemedContent {
            NimazReaderBottomBar(
                currentPage = 0,
                pageCount = 286,
                onPrev = { prev++ },
                onNext = {},
                prevContentDescription = "Previous page",
                nextContentDescription = "Next page",
                canGoPrevious = true,
                indicator = "255 / 286",
            ) { Text("Pill") }
        }
        composeRule.onNodeWithText("255 / 286").assertExists()
        composeRule.onNodeWithContentDescription("Previous page").performClick()
        assertThat(prev).isEqualTo(1)
    }

    @Test
    fun `the arrows sit inside the pill, as tall as its actions and on their centre line`() {
        composeRule.setThemedContent {
            NimazReaderBottomBar(
                currentPage = 1,
                pageCount = 4,
                onPrev = {},
                onNext = {},
                prevContentDescription = "Previous page",
                nextContentDescription = "Next page"
            ) {
                NimazPillActionButton(Icons.Default.Share, "Share", {})
            }
        }
        // One floating toolbar (#830): the arrows are pill buttons beside the actions, not
        // pill-height circles either side of it.
        val action = composeRule.onNodeWithContentDescription("Share").getUnclippedBoundsInRoot()
        val prev = composeRule.onNodeWithContentDescription("Previous page")
        prev.assertHeightIsEqualTo(NimazPillSize.REGULAR.button)
        composeRule.onNodeWithContentDescription("Next page").assertHeightIsEqualTo(NimazPillSize.REGULAR.button)
        val arrow = prev.getUnclippedBoundsInRoot()
        assertThat((arrow.top + arrow.bottom) / 2).isEqualTo((action.top + action.bottom) / 2)
        // Previous, then the actions, then next: the arrows bracket what the caller supplied.
        val next = composeRule.onNodeWithContentDescription("Next page").getUnclippedBoundsInRoot()
        assertThat(arrow.right).isAtMost(action.left)
        assertThat(next.left).isAtLeast(action.right)
    }

    @Test
    fun `on the first page previous is off and next still works`() {
        var next = 0
        composeRule.setThemedContent {
            NimazReaderBottomBar(
                currentPage = 0, pageCount = 3, onPrev = {}, onNext = { next++ },
                prevContentDescription = "Previous page", nextContentDescription = "Next page",
            ) { NimazPillActionButton(Icons.Default.Share, "Share", {}) }
        }
        composeRule.onNodeWithContentDescription("Previous page").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Next page").performClick()
        assertThat(next).isEqualTo(1)
        composeRule.onNodeWithText("1 / 3").assertExists()
    }

    @Test
    fun `on the last page next is off`() {
        composeRule.setThemedContent {
            NimazReaderBottomBar(
                currentPage = 2, pageCount = 3, onPrev = {}, onNext = {},
                prevContentDescription = "Previous page", nextContentDescription = "Next page",
            ) { NimazPillActionButton(Icons.Default.Share, "Share", {}) }
        }
        composeRule.onNodeWithContentDescription("Next page").assertIsNotEnabled()
    }

    @Test
    fun `a single page shows only the actions, with no arrows and no position`() {
        composeRule.setThemedContent {
            NimazReaderBottomBar(
                currentPage = 0, pageCount = 1, onPrev = {}, onNext = {},
                prevContentDescription = "Previous page", nextContentDescription = "Next page",
            ) { NimazPillActionButton(Icons.Default.Share, "Share", {}) }
        }
        composeRule.onNodeWithContentDescription("Share").assertExists()
        composeRule.onNodeWithContentDescription("Previous page").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Next page").assertDoesNotExist()
        composeRule.onNodeWithText("1 / 1").assertDoesNotExist()
    }

    @Test
    fun `a caller's indicator replaces the counter`() {
        composeRule.setThemedContent {
            NimazReaderBottomBar(
                currentPage = 0, pageCount = 3, onPrev = {}, onNext = {},
                prevContentDescription = "Previous page", nextContentDescription = "Next page",
                indicator = "Verse 4",
            ) { NimazPillActionButton(Icons.Default.Share, "Share", {}) }
        }
        composeRule.onNodeWithText("Verse 4").assertExists()
        composeRule.onNodeWithText("1 / 3").assertDoesNotExist()
    }
}
