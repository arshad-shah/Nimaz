package com.arshadshah.nimaz.presentation.components.organisms

import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The swipe tray that stands in for a row's `⋮`.
 *
 * What it promises, and what each test pins:
 * - a moderate swipe toward the start **opens** the tray and runs nothing;
 * - a long swipe runs the destructive action **exactly once** — twice would delete two things,
 *   and the `LaunchedEffect` that fires it is the part a refactor most easily re-keys;
 * - `allowFullSwipe = false` makes the same long swipe stop at the tray;
 * - a tap on the content while the tray is open **closes** it rather than opening the item;
 * - a tray button runs its action and closes the tray;
 * - every action is a TalkBack custom action too, so nothing is reachable only by gesture;
 * - a row too short for labelled buttons gets icon-only ones, each still named;
 * - in RTL the gesture mirrors: the start is on the right.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
class NimazSwipeActionsTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val calls = mutableListOf<String>()
    private lateinit var state: NimazSwipeActionsState

    private val actions = listOf(
        NimazMenuAction("Edit", Icons.Default.Edit, { calls += "edit" }),
        NimazMenuAction("Share", Icons.Default.Share, { calls += "share" }),
        NimazMenuAction("Delete", Icons.Default.Delete, { calls += "delete" }, destructive = true),
    )

    private fun setRow(
        allowFullSwipe: Boolean = true,
        initial: NimazSwipeValue = NimazSwipeValue.Closed,
        rtl: Boolean = false,
        rowHeight: Dp = 120.dp,
    ) {
        composeRule.setThemedContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            ) {
                state = rememberNimazSwipeActionsState(initial)
                NimazSwipeActions(
                    actions = actions,
                    allowFullSwipe = allowFullSwipe,
                    state = state,
                    modifier = Modifier.testTag(ROW),
                ) {
                    NimazCard(onClick = closeOr { calls += "open" }, modifier = Modifier.fillMaxWidth().height(rowHeight).testTag(CONTENT)) {
                        Text("Al-Kahf · 10")
                    }
                }
            }
        }
    }

    @Test
    fun `a moderate swipe opens the tray and runs nothing`() {
        setRow()

        composeRule.onNodeWithTag(ROW).performTouchInput {
            swipeLeft(startX = right - 10f, endX = right - 10f - width * 0.45f, durationMillis = 400)
        }
        composeRule.waitForIdle()

        assertThat(state.currentValue).isEqualTo(NimazSwipeValue.Open)
        composeRule.onNodeWithText("Share").assertExists()
        assertThat(calls).isEmpty()
    }

    /** A two-line dhikr row is ~70dp; a labelled tray button needs ~84dp and was cut in half. */
    @Test
    fun `on a short row the tray drops its labels but keeps their names`() {
        setRow(initial = NimazSwipeValue.Open, rowHeight = 64.dp)

        composeRule.onNodeWithText("Share").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Share").performClick()
        composeRule.waitForIdle()

        assertThat(calls).containsExactly("share")
    }

    @Test
    fun `a long swipe runs the destructive action once and comes home`() {
        setRow()

        composeRule.onNodeWithTag(ROW).performTouchInput {
            swipeLeft(startX = right - 5f, endX = left + 5f, durationMillis = 300)
        }
        composeRule.waitForIdle()

        assertThat(calls).containsExactly("delete")
        assertThat(state.currentValue).isEqualTo(NimazSwipeValue.Closed)
    }

    @Test
    fun `with the full swipe off, a long swipe stops at the tray`() {
        setRow(allowFullSwipe = false)

        composeRule.onNodeWithTag(ROW).performTouchInput {
            swipeLeft(startX = right - 5f, endX = left + 5f, durationMillis = 300)
        }
        composeRule.waitForIdle()

        assertThat(calls).isEmpty()
        assertThat(state.currentValue).isEqualTo(NimazSwipeValue.Open)
    }

    @Test
    fun `tapping the content while open closes the tray instead of opening the item`() {
        setRow(initial = NimazSwipeValue.Open)

        composeRule.onNodeWithTag(CONTENT).performClick()
        composeRule.waitForIdle()

        assertThat(calls).isEmpty()
        assertThat(state.currentValue).isEqualTo(NimazSwipeValue.Closed)

        composeRule.onNodeWithTag(CONTENT).performClick()
        assertThat(calls).containsExactly("open")
    }

    @Test
    fun `a tray button runs its action and closes the tray`() {
        setRow(initial = NimazSwipeValue.Open)

        composeRule.onNodeWithText("Share").performClick()
        composeRule.waitForIdle()

        assertThat(calls).containsExactly("share")
        assertThat(state.currentValue).isEqualTo(NimazSwipeValue.Closed)
    }

    @Test
    fun `every action is a TalkBack custom action`() {
        setRow()

        val custom = composeRule.onNodeWithTag(ROW).fetchSemanticsNode()
            .config[SemanticsActions.CustomActions]
        assertThat(custom.map { it.label }).containsExactly("Edit", "Share", "Delete").inOrder()

        custom.first { it.label == "Delete" }.action()
        assertThat(calls).containsExactly("delete")
    }

    @Test
    fun `in RTL the tray opens with a swipe to the right`() {
        setRow(rtl = true)

        composeRule.onNodeWithTag(ROW).performTouchInput {
            swipeLeft(startX = right - 10f, endX = right - 10f - width * 0.45f, durationMillis = 400)
        }
        composeRule.waitForIdle()
        assertThat(state.currentValue).isEqualTo(NimazSwipeValue.Closed)

        composeRule.onNodeWithTag(ROW).performTouchInput {
            swipeRight(startX = left + 10f, endX = left + 10f + width * 0.45f, durationMillis = 400)
        }
        composeRule.waitForIdle()
        assertThat(state.currentValue).isEqualTo(NimazSwipeValue.Open)
        assertThat(calls).isEmpty()
    }

    private companion object {
        const val ROW = "swipe_row"
        const val CONTENT = "swipe_content"
    }
}
