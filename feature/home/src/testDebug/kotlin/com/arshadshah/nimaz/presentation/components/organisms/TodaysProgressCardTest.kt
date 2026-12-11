package com.arshadshah.nimaz.presentation.components.organisms

import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent

import androidx.compose.ui.test.onNodeWithText
import com.arshadshah.nimaz.domain.model.PrayerStatus
import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.presentation.model.PrayerTimeDisplay
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TodaysProgressCardTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private fun display(
        type: PrayerType,
        name: String,
        timeAt: kotlin.time.Instant = testInstant(12, 0),
        isCurrent: Boolean = false,
        status: PrayerStatus = PrayerStatus.NOT_PRAYED
    ) = PrayerTimeDisplay(
        type = type,
        name = name,
        timeAt = timeAt,
        isPassed = false,
        isCurrent = isCurrent,
        isNext = false,
        prayerStatus = status
    )

    private fun fiveMainPrayers(
        prayedCount: Int = 0
    ): List<PrayerTimeDisplay> {
        val specs = listOf(
            PrayerType.FAJR to "Fajr",
            PrayerType.DHUHR to "Dhuhr",
            PrayerType.ASR to "Asr",
            PrayerType.MAGHRIB to "Maghrib",
            PrayerType.ISHA to "Isha"
        )
        return specs.mapIndexed { index, (type, name) ->
            display(
                type = type,
                name = name,
                status = if (index < prayedCount) PrayerStatus.PRAYED else PrayerStatus.NOT_PRAYED
            )
        }
    }

    @Test
    fun `renders the title`() {
        composeRule.setThemedContent {
            TodaysProgressCard(prayerTimes = fiveMainPrayers())
        }

        // R.string.todays_progress = "Today's Progress"
        composeRule.onNodeWithText("Today's Progress").assertExists()
    }

    @Test
    fun `renders the prayed count with none prayed`() {
        composeRule.setThemedContent {
            TodaysProgressCard(prayerTimes = fiveMainPrayers(prayedCount = 0))
        }

        // R.string.prayers_count_format = "%1$d of %2$d prayers"
        composeRule.onNodeWithText("0 of 5 prayers").assertExists()
    }

    @Test
    fun `renders the prayed count when some prayed`() {
        composeRule.setThemedContent {
            TodaysProgressCard(prayerTimes = fiveMainPrayers(prayedCount = 2))
        }

        composeRule.onNodeWithText("2 of 5 prayers").assertExists()
    }

    @Test
    fun `renders a dot label per main prayer`() {
        composeRule.setThemedContent {
            TodaysProgressCard(prayerTimes = fiveMainPrayers())
        }

        // Dot labels are prayer.name.take(5).uppercase()
        composeRule.onNodeWithText("FAJR").assertExists()
        composeRule.onNodeWithText("DHUHR").assertExists()
        composeRule.onNodeWithText("ASR").assertExists()
        composeRule.onNodeWithText("ISHA").assertExists()
    }

    /**
     * Tablet Home draws this card beside `HomePrayerCard`, which counts a prayer as done when it
     * was prayed on time, late or made up. This counted only on time, so one late Dhuhr had the
     * two cards on the same screen disagree ("3 of 5 done" beside "2 of 5 prayers").
     */
    @Test
    fun `a late or made-up prayer counts as done, as the prayer card beside it counts it`() {
        val prayers = fiveMainPrayers(prayedCount = 1).mapIndexed { index, p ->
            when (index) {
                1 -> p.copy(prayerStatus = PrayerStatus.LATE)
                2 -> p.copy(prayerStatus = PrayerStatus.QADA)
                3 -> p.copy(prayerStatus = PrayerStatus.MISSED)
                else -> p
            }
        }

        composeRule.setThemedContent {
            TodaysProgressCard(prayerTimes = prayers)
        }

        composeRule.onNodeWithText("3 of 5 prayers").assertExists()
    }

    @Test
    fun `excludes non-main prayers like sunrise from the count`() {
        val withSunrise = fiveMainPrayers(prayedCount = 1) + display(
            type = PrayerType.SUNRISE,
            name = "Sunrise",
            status = PrayerStatus.PRAYED
        )

        composeRule.setThemedContent {
            TodaysProgressCard(prayerTimes = withSunrise)
        }

        // Sunrise is filtered out: total stays 5, only the FAJR prayed counts.
        composeRule.onNodeWithText("1 of 5 prayers").assertExists()
    }
}

/** A fixed wall-clock instant today, so tests read like a real day. */
private fun testInstant(hour: Int, minute: Int): kotlin.time.Instant =
    kotlin.time.Instant.fromEpochMilliseconds(
        java.time.LocalDate.now().atTime(hour, minute)
            .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    )
