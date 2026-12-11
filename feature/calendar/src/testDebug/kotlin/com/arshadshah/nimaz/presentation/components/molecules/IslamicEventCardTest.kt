package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.onNodeWithText
import com.arshadshah.nimaz.core.common.formatLongDate
import com.arshadshah.nimaz.domain.model.IslamicEvent
import com.arshadshah.nimaz.domain.model.IslamicEventType
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import java.time.LocalDate
import java.util.Locale
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class IslamicEventCardTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private fun event(
        type: IslamicEventType,
        gregorianDate: LocalDate? = null,
        description: String? = null,
    ) = IslamicEvent(
        id = "e",
        nameArabic = "Arabic-Name",
        nameEnglish = "English Name",
        description = description,
        hijriMonth = 10,
        hijriDay = 1,
        eventType = type,
        isHoliday = false,
        isFastingDay = false,
        isNightOfPower = false,
        gregorianDate = gregorianDate,
        year = null,
        notes = null,
        priority = 1,
    )

    @Test
    fun `renders the names, both dates and the description`() {
        val date = LocalDate.of(2026, 3, 30)
        composeRule.setThemedContent {
            IslamicEventCard(event(IslamicEventType.HOLIDAY, date, "Festival of Breaking the Fast."))
        }
        composeRule.onNodeWithText("English Name").assertExists()
        composeRule.onNodeWithText("Arabic-Name").assertExists()
        composeRule.onNodeWithText("1 Shawwal").assertExists()
        composeRule.onNodeWithText(date.formatLongDate(Locale.getDefault())).assertExists()
        composeRule.onNodeWithText("Festival of Breaking the Fast.").assertExists()
    }

    @Test
    @Config(qualifiers = "de")
    fun `the gregorian date is written in the reader's language`() {
        // It was built from `Month.name`, so every locale read "30 March 2026".
        composeRule.setThemedContent {
            IslamicEventCard(event(IslamicEventType.HOLIDAY, LocalDate.of(2026, 3, 30)))
        }
        composeRule.onNodeWithText("30. März 2026").assertExists()
    }

    @Test
    fun `every event type renders, with or without a date`() {
        var shown by mutableStateOf(IslamicEventType.entries.first())
        composeRule.setThemedContent { IslamicEventCard(event(shown)) }
        IslamicEventType.entries.forEach { type ->
            shown = type
            composeRule.waitForIdle()
            composeRule.onNodeWithText("English Name").assertExists()
        }
    }
}
