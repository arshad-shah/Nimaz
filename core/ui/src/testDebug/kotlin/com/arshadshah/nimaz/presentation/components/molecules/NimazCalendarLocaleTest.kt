package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import com.arshadshah.nimaz.presentation.components.molecules.calendar.NimazCalendar
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** U10: the weekday header speaks the app's language and starts on the locale's first day. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "de-rDE-w411dp-h891dp")
class NimazCalendarLocaleTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private fun label(day: DayOfWeek) =
        day.getDisplayName(TextStyle.SHORT_STANDALONE, Locale.GERMANY).uppercase(Locale.GERMANY)

    @Test
    fun `German headers are German and the week starts on Monday`() {
        composeRule.setThemedContent {
            NimazCalendar(
                displayedMonth = YearMonth.of(2026, 1),
                selectedDate = null,
                onDateSelected = {},
                onPreviousMonth = {},
                onNextMonth = {},
            )
        }

        composeRule.onNodeWithText("SUN").assertDoesNotExist()
        composeRule.onNodeWithText("MON").assertDoesNotExist()
        val monday = composeRule.onNodeWithText(label(DayOfWeek.MONDAY)).getUnclippedBoundsInRoot()
        val sunday = composeRule.onNodeWithText(label(DayOfWeek.SUNDAY)).getUnclippedBoundsInRoot()
        assertThat(monday.left).isLessThan(sunday.left)

        // The month title is German too.
        composeRule.onNodeWithText("Januar 2026").assertExists()

        // 1 January 2026 is a Thursday, so with a Monday start the first row opens on
        // Monday 29 December 2025 — Sunday 28 December is not on the grid at all.
        composeRule.onNodeWithContentDescription("29. Dezember 2025", substring = true).assertExists()
        composeRule.onNodeWithContentDescription("28. Dezember 2025", substring = true)
            .assertDoesNotExist()
    }
}

/** U11: on a tablet the calendar keeps day cells a sensible size instead of ~180dp tiles. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w1280dp-h800dp-land")
class NimazCalendarTabletTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `a full-width calendar on a landscape tablet keeps its cells small enough to fit`() {
        composeRule.setThemedContent {
            NimazCalendar(
                displayedMonth = YearMonth.of(2026, 1),
                selectedDate = LocalDate.of(2026, 1, 15),
                onDateSelected = {},
                onPreviousMonth = {},
                onNextMonth = {},
                modifier = Modifier.fillMaxWidth(),
            )
        }

        val cell = composeRule.onNodeWithText("15").getUnclippedBoundsInRoot()
        assertThat(cell.width).isAtMost(72.dp)
        // Six weeks of cells plus header fit an 800dp-tall landscape screen.
        val lastWeekCell = composeRule
            .onNodeWithContentDescription("31 January 2026", substring = true)
            .getUnclippedBoundsInRoot()
        assertThat(lastWeekCell.bottom).isAtMost(800.dp)
    }
}
