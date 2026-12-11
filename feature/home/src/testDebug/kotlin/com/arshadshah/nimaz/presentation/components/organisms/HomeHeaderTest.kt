package com.arshadshah.nimaz.presentation.components.organisms

import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent

import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.arshadshah.nimaz.domain.model.PrayerType
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HomeHeaderTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    /** P15: the tablet header's settings button had no label, so TalkBack said only "button". */
    @Test
    fun `the settings button is labelled and opens settings`() {
        var opened = 0
        composeRule.setThemedContent {
            HomeHeader(
                locationName = "Dublin, Ireland",
                hijriDate = "7 Rajab 1446",
                gregorianDate = "Friday, January 31, 2026",
                nextPrayer = PrayerType.ASR,
                nextPrayerAt = testInstant(16, 30),
                onSettingsClick = { opened++ }
            )
        }

        val label = androidx.test.core.app.ApplicationProvider
            .getApplicationContext<android.content.Context>().getString(R.string.settings)
        composeRule.onNode(
            androidx.compose.ui.test.hasContentDescription(label) and
                androidx.compose.ui.test.hasClickAction()
        ).performClick()
        org.junit.Assert.assertEquals(1, opened)
    }

    @Test
    fun `renders location name`() {
        composeRule.setThemedContent {
            HomeHeader(
                locationName = "Dublin, Ireland",
                hijriDate = "7 Rajab 1446",
                gregorianDate = "Friday, January 31, 2026",
                nextPrayer = PrayerType.ASR,
                nextPrayerAt = testInstant(16, 30),
                onSettingsClick = {}
            )
        }

        composeRule.onNodeWithText("Dublin, Ireland").assertExists()
    }

    @Test
    fun `renders gregorian and hijri dates`() {
        composeRule.setThemedContent {
            HomeHeader(
                locationName = "Dublin, Ireland",
                hijriDate = "7 Rajab 1446",
                gregorianDate = "Friday, January 31, 2026",
                nextPrayer = PrayerType.ASR,
                nextPrayerAt = testInstant(16, 30),
                onSettingsClick = {}
            )
        }

        // Default LocalUseHijriPrimary is false: gregorian is primary, hijri secondary;
        // both are rendered as Text nodes.
        composeRule.onNodeWithText("Friday, January 31, 2026").assertExists()
        composeRule.onNodeWithText("7 Rajab 1446").assertExists()
    }

    @Test
    fun `renders the NEXT PRAYER label`() {
        composeRule.setThemedContent {
            HomeHeader(
                locationName = "Dublin, Ireland",
                hijriDate = "7 Rajab 1446",
                gregorianDate = "Friday, January 31, 2026",
                nextPrayer = PrayerType.ASR,
                nextPrayerAt = testInstant(16, 30),
                onSettingsClick = {}
            )
        }

        // R.string.next_prayer = "NEXT PRAYER"
        composeRule.onNodeWithText("NEXT PRAYER").assertExists()
    }

    @Test
    fun `renders next prayer display name`() {
        composeRule.setThemedContent {
            HomeHeader(
                locationName = "Dublin, Ireland",
                hijriDate = "7 Rajab 1446",
                gregorianDate = "Friday, January 31, 2026",
                nextPrayer = PrayerType.ASR,
                nextPrayerAt = testInstant(16, 30),
                onSettingsClick = {}
            )
        }

        // PrayerType.ASR.displayName == "Asr"
        composeRule.onNodeWithText("Asr").assertExists()
    }

    @Test
    fun `renders next prayer time using the at format`() {
        composeRule.setThemedContent {
            HomeHeader(
                locationName = "Dublin, Ireland",
                hijriDate = "7 Rajab 1446",
                gregorianDate = "Friday, January 31, 2026",
                nextPrayer = PrayerType.ASR,
                nextPrayerAt = testInstant(16, 30),
                onSettingsClick = {}
            )
        }

        // R.string.at_time = "at %s" -> "at 4:30 PM"
        composeRule.onNodeWithText("at 4:30 PM").assertExists()
    }

    @Test
    fun `renders placeholder dash when nextPrayer is null`() {
        composeRule.setThemedContent {
            HomeHeader(
                locationName = "Dublin, Ireland",
                hijriDate = "7 Rajab 1446",
                gregorianDate = "Friday, January 31, 2026",
                nextPrayer = null,
                nextPrayerAt = testInstant(16, 30),
                onSettingsClick = {}
            )
        }

        // Falls back to "—" when no next prayer
        composeRule.onNodeWithText("—").assertExists()
    }
}

/** A fixed wall-clock instant today, so tests read like a real day. */
private fun testInstant(hour: Int, minute: Int): kotlin.time.Instant =
    kotlin.time.Instant.fromEpochMilliseconds(
        java.time.LocalDate.now().atTime(hour, minute)
            .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    )
