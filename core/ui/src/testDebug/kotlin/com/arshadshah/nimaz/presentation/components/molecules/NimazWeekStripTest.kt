package com.arshadshah.nimaz.presentation.components.molecules

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

/**
 * The week strip both trackers share: seven days ending on today, paging back, with a Today pill.
 */
@RunWith(RobolectricTestRunner::class)
class NimazWeekStripTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    // Thursday 13 August 2026.
    private val today = LocalDate.of(2026, 8, 13)

    private fun cell(date: LocalDate) = NimazDayRailItem(
        weekdayLabel = date.dayOfWeek.name.take(1),
        dayLabel = date.dayOfMonth.toString(),
        marker = null,
        isToday = date == today,
        enabled = !date.isAfter(today),
        contentDescription = "day $date",
    )

    private fun render(
        selected: LocalDate = today,
        onSelect: (LocalDate) -> Unit = {},
        onOpenMonth: (() -> Unit)? = null,
        onVisible: (List<LocalDate>) -> Unit = {},
    ) {
        composeRule.setThemedContent {
            NimazWeekStrip(
                anchor = today,
                selectedDate = selected,
                onSelect = onSelect,
                item = { cell(it) },
                onOpenMonth = onOpenMonth,
                onVisibleDaysChange = onVisible,
            )
        }
    }

    @Test
    fun `the first page is the seven days that end on today`() {
        render()

        (0..6L).forEach {
            composeRule.onNodeWithContentDescription("day ${today.minusDays(it)}").assertIsDisplayed()
        }
        composeRule.onNodeWithContentDescription("day ${today.plusDays(1)}").assertDoesNotExist()
        // The week before is composed beside it, ready to swipe to, but not on screen.
        composeRule.onNodeWithContentDescription("day ${today.minusDays(7)}").assertIsNotDisplayed()
    }

    @Test
    fun `it reports the days it settled on`() {
        var visible: List<LocalDate> = emptyList()
        render(onVisible = { visible = it })
        composeRule.waitForIdle()

        assertThat(visible).containsExactlyElementsIn((6 downTo 0).map { today.minusDays(it.toLong()) })
            .inOrder()
    }

    @Test
    fun `the header names the month and the Hijri months`() {
        render()

        composeRule.onNodeWithText("August 2026").assertExists()
        composeRule.onNodeWithText(
            weekStripHijriLabel((6 downTo 0).map { today.minusDays(it.toLong()) })
        ).assertExists()
    }

    @Test
    fun `there is no later week than this one, and an earlier one a tap away`() {
        var visible: List<LocalDate> = emptyList()
        render(onVisible = { visible = it })

        composeRule.onNodeWithContentDescription(context.getString(R.string.tracker_later_week))
            .assertIsNotEnabled()
        composeRule.onNodeWithContentDescription(context.getString(R.string.tracker_earlier_week))
            .assertIsEnabled()
            .performClick()
        composeRule.waitForIdle()

        assertThat(visible.last()).isEqualTo(today.minusDays(7))
        composeRule.onNodeWithContentDescription("day ${today.minusDays(7)}").assertIsDisplayed()
    }

    @Test
    fun `the Today pill shows only away from today, and goes back to it`() {
        var selected = today.minusDays(2)
        var current by mutableStateOf(selected)
        composeRule.setThemedContent {
            NimazWeekStrip(
                anchor = today,
                selectedDate = current,
                onSelect = { selected = it; current = it },
                item = { cell(it) },
            )
        }

        composeRule.onNodeWithText(context.getString(R.string.today)).performClick()
        composeRule.waitForIdle()

        assertThat(selected).isEqualTo(today)
        composeRule.onNodeWithText(context.getString(R.string.today)).assertDoesNotExist()
    }

    @Test
    fun `paging away from today offers the pill even with today selected`() {
        render()

        composeRule.onNodeWithText(context.getString(R.string.today)).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(context.getString(R.string.tracker_earlier_week))
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(context.getString(R.string.today)).assertExists()
    }

    @Test
    fun `a selection on an earlier page opens the strip on that page`() {
        val old = today.minusDays(20)
        render(selected = old)

        composeRule.onNodeWithContentDescription("day $old").assertIsDisplayed()
    }

    @Test
    fun `tapping a day selects it`() {
        var picked: LocalDate? = null
        render(onSelect = { picked = it })

        composeRule.onNodeWithContentDescription("day ${today.minusDays(3)}").performClick()

        assertThat(picked).isEqualTo(today.minusDays(3))
    }

    @Test
    fun `the header opens the month when there is one to open`() {
        var opened = false
        render(onOpenMonth = { opened = true })

        composeRule.onNodeWithText("August 2026").performClick()

        assertThat(opened).isTrue()
    }

    @Test
    fun `without a month to open, the header is plain text`() {
        composeRule.setThemedContent {
            NimazWeekStrip(
                anchor = today,
                selectedDate = today,
                onSelect = {},
                item = { cell(it) },
                subtitle = { null },
            )
        }

        composeRule.onNodeWithText("August 2026").assertHasNoClickAction()
    }

    @Test
    fun `a selection older than the strip reaches opens on its last page`() {
        composeRule.setThemedContent {
            NimazWeekStrip(
                anchor = today,
                selectedDate = today.minusDays(100),
                onSelect = {},
                item = { cell(it) },
                pageCount = 2,
            )
        }

        composeRule.onNodeWithContentDescription("day ${today.minusDays(7)}").assertIsDisplayed()
        composeRule.onNodeWithContentDescription(context.getString(R.string.tracker_earlier_week))
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("day ${today.minusDays(7)}").assertIsDisplayed()
    }

    @Test
    fun `paging forward again comes back toward today`() {
        var visible: List<LocalDate> = emptyList()
        render(onVisible = { visible = it })
        val earlier = context.getString(R.string.tracker_earlier_week)
        val later = context.getString(R.string.tracker_later_week)

        composeRule.onNodeWithContentDescription(earlier).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription(later).performClick()
        composeRule.waitForIdle()

        assertThat(visible.last()).isEqualTo(today)
    }
}
