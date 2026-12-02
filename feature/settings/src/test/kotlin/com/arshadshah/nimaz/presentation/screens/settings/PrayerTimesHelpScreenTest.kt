package com.arshadshah.nimaz.presentation.screens.settings

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.core.common.formatClockTime
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.AsrCalculation
import com.arshadshah.nimaz.domain.model.CalculationMethod
import com.arshadshah.nimaz.domain.model.HighLatitudeRule
import com.arshadshah.nimaz.presentation.viewmodel.settings.PrayerPreviewUiState
import com.arshadshah.nimaz.presentation.viewmodel.settings.PrayerSettingsUiState
import com.arshadshah.nimaz.testing.FakeSettingsScreenViewModel
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDateTime

/**
 * "How prayer times work": what each prayer setting decides, with the reader's choices marked.
 *
 * Runs on a phone-sized screen, so "opens at a section" is a claim about what is on screen, not
 * merely about what was composed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
class PrayerTimesHelpScreenTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val viewModel = FakeSettingsScreenViewModel()
    private var backs = 0

    private fun string(@StringRes res: Int, vararg args: Any): String = context.getString(res, *args)

    private fun at(h: Int, m: Int) = LocalDateTime.of(2026, 9, 23, h, m)

    private fun setContent(
        section: String? = null,
        state: PrayerSettingsUiState = PrayerSettingsUiState(),
        preview: PrayerPreviewUiState = PrayerPreviewUiState(),
    ) {
        viewModel.prayerState.value = state
        viewModel.prayerPreview.value = preview
        composeRule.setThemedContent {
            PrayerTimesHelpScreen(section = section, onNavigateBack = { backs++ }, viewModel = viewModel.mock)
        }
        composeRule.waitForIdle()
    }

    private fun yoursIn(tag: String) =
        composeRule.onNode(hasText(string(R.string.prayer_help_yours)) and hasAncestorTag(tag), useUnmergedTree = true)

    private fun hasAncestorTag(tag: String) = androidx.compose.ui.test.hasAnyAncestor(hasTestTag(tag))

    @Test
    fun `with no section it opens at the top`() {
        setContent()

        composeRule.onNodeWithText(string(R.string.prayer_help_intro)).assertIsDisplayed()
    }

    @Test
    fun `opened from the high-latitude picker it shows the far north and south section`() {
        setContent(section = "high_latitude")

        composeRule.onNodeWithTag(prayerHelpSectionTag(PrayerHelpSection.HIGH_LATITUDE)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.prayer_help_intro)).assertIsNotDisplayed()
    }

    @Test
    fun `opened from the Asr picker it shows the Asr section`() {
        setContent(section = "asr")

        composeRule.onNodeWithTag(prayerHelpSectionTag(PrayerHelpSection.ASR)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.prayer_help_intro)).assertIsNotDisplayed()
    }

    @Test
    fun `a jump card scrolls to its section`() {
        setContent()
        composeRule.onNodeWithTag(prayerHelpSectionTag(PrayerHelpSection.HIGH_LATITUDE)).assertIsNotDisplayed()

        composeRule.onNodeWithContentDescription(
            string(R.string.prayer_help_jump_cd, string(R.string.prayer_help_section_high_lat)),
        ).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(prayerHelpSectionTag(PrayerHelpSection.HIGH_LATITUDE)).assertIsDisplayed()
    }

    @Test
    fun `the jump cards show the reader's current choices`() {
        setContent(
            state = PrayerSettingsUiState(
                calculationMethod = CalculationMethod.EGYPTIAN,
                highLatitudeRule = HighLatitudeRule.SEVENTH_OF_THE_NIGHT,
            ),
        )

        composeRule.onNodeWithText(
            "${string(R.string.calculation_method)} · ${CalculationMethod.EGYPTIAN.displayName()}",
        ).assertExists()
        composeRule.onNodeWithText(
            "${string(R.string.high_latitude_method)} · ${string(R.string.seventh_of_night)}",
        ).assertExists()
    }

    @Test
    fun `the angle table lists every method with the calculator's angles`() {
        setContent()

        // Values the calculator uses (pinned against adhan2 in MethodTwilightTest), as printed.
        fun row(method: CalculationMethod, fajr: String, isha: String) {
            val tag = prayerHelpMethodRowTag(method)
            composeRule.onNodeWithTag(tag).performScrollTo()
            // The row's texts in reading order: name, Fajr, Isha.
            val texts = composeRule.onAllNodes(hasAncestorTag(tag), useUnmergedTree = true)
                .fetchSemanticsNodes()
                .flatMap { node ->
                    node.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.Text) { emptyList() }
                        .map { it.text }
                }
                .filter { it != string(R.string.prayer_help_yours) }
            assertThat(texts).containsExactly(method.displayName(), fajr, isha).inOrder()
        }
        row(CalculationMethod.MUSLIM_WORLD_LEAGUE, "18°", "17°")
        row(CalculationMethod.EGYPTIAN, "19.5°", "17.5°")
        row(CalculationMethod.UMM_AL_QURA, "18.5°", string(R.string.prayer_help_minutes_after_maghrib, 90))
        row(CalculationMethod.NORTH_AMERICA, "15°", "15°")
        row(CalculationMethod.SINGAPORE, "20°", "18°")
        CalculationMethod.entries.forEach { composeRule.onNodeWithTag(prayerHelpMethodRowTag(it)).assertExists() }
        // The two rules adhan2 applies beyond the angles; it has no Ramadan change, so none is claimed.
        composeRule.onNodeWithText(
            string(R.string.prayer_help_interval_note, CalculationMethod.QATAR.displayName(), 90),
        ).assertExists()
        composeRule.onNodeWithText(
            string(R.string.prayer_help_seasonal_note, CalculationMethod.MOON_SIGHTING_COMMITTEE.displayName()),
        ).assertExists()
    }

    @Test
    fun `the reader's method, Asr rule and high-latitude rule are each marked Yours, and only those`() {
        setContent(
            state = PrayerSettingsUiState(
                calculationMethod = CalculationMethod.KARACHI,
                asrMethod = AsrCalculation.HANAFI,
                highLatitudeRule = HighLatitudeRule.TWILIGHT_ANGLE,
            ),
        )

        yoursIn(prayerHelpMethodRowTag(CalculationMethod.KARACHI)).assertExists()
        yoursIn(prayerHelpMethodRowTag(CalculationMethod.MUSLIM_WORLD_LEAGUE)).assertDoesNotExist()
        yoursIn(prayerHelpAsrTag(AsrCalculation.HANAFI)).assertExists()
        yoursIn(prayerHelpAsrTag(AsrCalculation.STANDARD)).assertDoesNotExist()
        yoursIn(prayerHelpRuleTag(HighLatitudeRule.TWILIGHT_ANGLE)).assertExists()
        yoursIn(prayerHelpRuleTag(HighLatitudeRule.MIDDLE_OF_THE_NIGHT)).assertDoesNotExist()
        val marks = composeRule.onAllNodes(hasText(string(R.string.prayer_help_yours)), useUnmergedTree = true)
            .fetchSemanticsNodes()
        assertThat(marks).hasSize(3)
    }

    @Test
    fun `the twilight-angle rule states its share of the night for the reader's method`() {
        setContent(state = PrayerSettingsUiState(calculationMethod = CalculationMethod.NORTH_AMERICA))

        // ISNA's Fajr angle is 15°, and adhan2's share is angle / 60 = 0.25 of the night.
        composeRule.onNodeWithText(string(R.string.prayer_help_rule_angle, "15°", "0.25")).assertExists()
    }

    @Test
    fun `today's Asr under both rules is shown when the calculator has it`() {
        setContent(
            preview = PrayerPreviewUiState(
                asrTimes = mapOf(AsrCalculation.STANDARD to at(16, 31), AsrCalculation.HANAFI to at(17, 18)),
                locationName = "Dublin",
            ),
        )

        composeRule.onNodeWithText(
            string(
                R.string.prayer_help_asr_today_in,
                "Dublin",
                formatClockTime(16, 31, use24Hour = false),
                formatClockTime(17, 18, use24Hour = false),
            ),
        ).assertExists()
    }

    @Test
    fun `without today's times there is no Asr line rather than a blank one`() {
        setContent()

        composeRule.onNode(hasText("Dublin", substring = true)).assertDoesNotExist()
        composeRule.onNode(hasText(string(R.string.prayer_help_asr_today, "", "").take(6), substring = true))
            .assertDoesNotExist()
    }

    /** Every high-latitude rule giving the same Fajr and Isha on the longest day. */
    private fun rulesAgree(latitude: Double, seasonalLimits: Boolean) = PrayerPreviewUiState(
        times = mapOf(com.arshadshah.nimaz.domain.model.PrayerType.FAJR to at(5, 13)),
        highLatitudeDate = java.time.LocalDate.of(2026, 6, 21),
        highLatitudeTimes = HighLatitudeRule.entries.associateWith {
            LocalDateTime.of(2026, 6, 21, 2, 40) to LocalDateTime.of(2026, 6, 21, 23, 10)
        },
        locationName = "Here",
        latitude = latitude,
        seasonalLimits = seasonalLimits,
    )

    @Test
    fun `where every rule agrees near the equator the section says the rule changes nothing`() {
        setContent(section = "high_latitude", preview = rulesAgree(latitude = 21.42, seasonalLimits = false))

        composeRule.onNodeWithText(
            string(R.string.prayer_high_lat_no_effect, 21, string(R.string.prayer_latitude_north))
        ).assertExists()
    }

    @Test
    fun `under the Moon Sighting Committee the section does not claim the rule changes nothing`() {
        // The rules agree only because adhan2 ignores them for this method — in London too.
        setContent(
            section = "high_latitude",
            state = PrayerSettingsUiState(calculationMethod = CalculationMethod.MOON_SIGHTING_COMMITTEE),
            preview = rulesAgree(latitude = 51.51, seasonalLimits = true),
        )

        composeRule.onNodeWithText(
            string(R.string.prayer_high_lat_no_effect, 52, string(R.string.prayer_latitude_north))
        ).assertDoesNotExist()
    }

    @Test
    fun `the button at the bottom goes back to prayer settings`() {
        setContent()

        composeRule.onNodeWithText(string(R.string.prayer_help_back)).performScrollTo().performClick()

        assertThat(backs).isEqualTo(1)
    }
}
