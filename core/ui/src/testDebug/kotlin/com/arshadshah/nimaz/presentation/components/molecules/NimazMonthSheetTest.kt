package com.arshadshah.nimaz.presentation.components.molecules

import android.content.Context
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.filter
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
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
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

/** The month the trackers open from their top bar and week strip, in a sheet. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
class NimazMonthSheetTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val today = LocalDate.of(2026, 8, 13)

    private val picked = mutableListOf<LocalDate>()
    private val months = mutableListOf<YearMonth>()

    private fun render(month: YearMonth = YearMonth.from(today), visible: Boolean = true) {
        composeRule.setThemedContent {
            NimazMonthSheet(
                isVisible = visible,
                displayedMonth = month,
                selectedDate = today,
                maxDate = today,
                onMonthChange = { months += it },
                onDateSelected = { picked += it },
                onDismiss = {},
                headerSubtitleText = "4 fasted",
            )
        }
        composeRule.waitForIdle()
    }

    private fun tapDay(day: Int) {
        composeRule.onAllNodesWithText(day.toString())
            .filter(hasClickAction())
            .onFirst()
            .performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `a hidden sheet draws nothing`() {
        render(visible = false)

        composeRule.onNodeWithText("4 fasted").assertDoesNotExist()
    }

    @Test
    fun `it shows the month with its summary`() {
        render()

        composeRule.onNodeWithText("4 fasted").assertExists()
    }

    @Test
    fun `a day that has happened is reported`() {
        render()

        tapDay(10)

        assertThat(picked).containsExactly(LocalDate.of(2026, 8, 10))
    }

    @Test
    fun `a day still ahead is not`() {
        render()

        tapDay(20)

        assertThat(picked).isEmpty()
    }

    @Test
    fun `it pages back, but not past today's month`() {
        render()

        composeRule.onNodeWithContentDescription(context.getString(R.string.cd_previous_month))
            .performClick()
        composeRule.onNodeWithContentDescription(context.getString(R.string.cd_next_month))
            .performClick()

        assertThat(months).containsExactly(YearMonth.of(2026, 7))
        // Greyed out, not a button that silently does nothing.
        composeRule.onNodeWithContentDescription(context.getString(R.string.cd_next_month))
            .assertIsNotEnabled()
    }

    @Test
    fun `an earlier month pages forward`() {
        render(month = YearMonth.of(2026, 6))

        composeRule.onNodeWithContentDescription(context.getString(R.string.cd_next_month))
            .performClick()

        assertThat(months).containsExactly(YearMonth.of(2026, 7))
    }
}
