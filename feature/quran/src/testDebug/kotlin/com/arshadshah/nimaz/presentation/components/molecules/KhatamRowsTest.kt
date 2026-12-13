package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.arshadshah.nimaz.domain.model.Khatam
import com.arshadshah.nimaz.domain.model.KhatamInsights
import com.arshadshah.nimaz.domain.model.KhatamPace
import com.arshadshah.nimaz.domain.model.KhatamStatus
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * [KhatamCompactRow] and [KhatamRowCard] share one shell — the ring, the name and its badge
 * (#742). These pin what each still puts in it, so the shared part cannot drift either one.
 */
@RunWith(RobolectricTestRunner::class)
class KhatamRowsTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val insights = KhatamInsights(
        currentJuz = 8,
        estimatedDaysRemaining = 32,
        paceStatus = KhatamPace.ON_TRACK,
    )

    private fun khatam(
        status: KhatamStatus = KhatamStatus.ACTIVE,
        active: Boolean = true,
        read: Int = 1500,
    ) = Khatam(
        id = 1,
        name = "Ramadan Khatam",
        status = status,
        isActive = active,
        totalAyahsRead = read,
        createdAt = 0L,
        updatedAt = 0L,
    )

    @Test
    fun `the compact row shows the ring, name, badge, progress and pace, and reports a tap`() {
        var clicked = 0
        composeRule.setThemedContent {
            KhatamCompactRow(khatam = khatam(), insights = insights, onClick = { clicked++ })
        }
        composeRule.onNodeWithContentDescription("24 percent complete").assertExists()
        composeRule.onNodeWithText("Active Khatam").assertExists()
        composeRule.onNodeWithText("1500 of 6236 ayahs read").assertExists()
        composeRule.onNodeWithText("Juz 8 · ~32 days left").assertExists()
        composeRule.onNodeWithText("On track").assertExists()
        composeRule.onNodeWithText("Ramadan Khatam").performClick()
        assertThat(clicked).isEqualTo(1)
    }

    @Test
    fun `the compact row says Khatam once it is complete`() {
        composeRule.setThemedContent {
            KhatamCompactRow(
                khatam = khatam(status = KhatamStatus.COMPLETED, read = Khatam.TOTAL_QURAN_AYAHS),
                insights = insights,
            )
        }
        composeRule.onNodeWithText("Khatam").assertExists()
        composeRule.onNodeWithText("Active Khatam").assertDoesNotExist()
    }

    @Test
    fun `the list row shows the ring, name, status badge and subtitle, and reports a tap`() {
        var clicked = 0
        composeRule.setThemedContent {
            KhatamRowCard(khatam = khatam(), subtitle = "Started 12 Feb", onClick = { clicked++ })
        }
        composeRule.onNodeWithContentDescription("24 percent complete").assertExists()
        composeRule.onNodeWithText("Ramadan Khatam").assertExists()
        composeRule.onNodeWithText("Active").assertExists()
        composeRule.onNodeWithText("Started 12 Feb").assertExists()
        composeRule.onNodeWithText("Ramadan Khatam").performClick()
        assertThat(clicked).isEqualTo(1)
    }

    @Test
    fun `the list row badges a completed and an archived khatam`() {
        composeRule.setThemedContent {
            KhatamRowCard(
                khatam = khatam(status = KhatamStatus.COMPLETED, active = false, read = Khatam.TOTAL_QURAN_AYAHS),
                onClick = {},
            )
            KhatamRowCard(
                khatam = khatam(status = KhatamStatus.ABANDONED, active = false),
                onClick = {},
            )
        }
        composeRule.onNodeWithText("Khatam").assertExists()
        composeRule.onNodeWithText("Archived").assertExists()
        composeRule.onNodeWithText("Active").assertDoesNotExist()
    }
}
