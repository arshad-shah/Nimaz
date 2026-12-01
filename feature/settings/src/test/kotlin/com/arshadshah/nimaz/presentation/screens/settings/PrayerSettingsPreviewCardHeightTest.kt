package com.arshadshah.nimaz.presentation.screens.settings

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.arshadshah.nimaz.domain.model.CalculationMethod
import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import com.arshadshah.nimaz.presentation.viewmodel.settings.PrayerPreviewUiState
import com.arshadshah.nimaz.presentation.viewmodel.settings.PrayerSettingsUiState
import com.arshadshah.nimaz.testing.FakeSettingsScreenViewModel
import com.google.common.truth.Truth.assertThat
import java.time.LocalDateTime
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Prayer Settings preview card's height on a 411dp phone.
 *
 * The approved card is about 110dp, so the three calculation settings fit on the first screen; the
 * arc it replaced was 160dp of drawing before its card padding. `@GraphicsMode(NATIVE)` because a
 * height is a sum of real line heights, and Robolectric's legacy text shadow measures every line
 * at the same inflated height whatever the style — the number would be a fact about the shadow.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp")
class PrayerSettingsPreviewCardHeightTest {

    @Suppress("DEPRECATION")
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun at(h: Int, m: Int) = LocalDateTime.of(2026, 11, 30, h, m)

    private val preview = PrayerPreviewUiState(
        times = mapOf(
            PrayerType.FAJR to at(6, 13), PrayerType.SUNRISE to at(8, 19), PrayerType.DHUHR to at(12, 19),
            PrayerType.ASR to at(13, 58), PrayerType.MAGHRIB to at(16, 17), PrayerType.ISHA to at(18, 16),
        ),
        locationName = "Abbeyleix",
        latitude = 52.9,
    )

    private fun heightDp(state: PrayerPreviewUiState): Float {
        val viewModel = FakeSettingsScreenViewModel()
        viewModel.prayerState.value = PrayerSettingsUiState(calculationMethod = CalculationMethod.MUSLIM_WORLD_LEAGUE)
        viewModel.prayerPreview.value = state
        composeRule.setContent {
            NimazTheme(themeMode = ThemeMode.DARK) {
                PrayerSettingsScreen(onNavigateBack = {}, viewModel = viewModel.mock)
            }
        }
        composeRule.waitForIdle()
        val px = composeRule.onNodeWithTag(PrayerPreviewCardTag).fetchSemanticsNode().size.height
        return px / composeRule.density.density
    }

    @Test
    fun `the preview card is about 110dp, not a 300dp drawing`() {
        assertThat(heightDp(preview)).isAtMost(130f)
    }

    @Test
    fun `with a change called out it gains only the one delta line`() {
        val moved = preview.copy(changed = setOf(PrayerType.ASR), moves = mapOf(PrayerType.ASR to 31))
        assertThat(heightDp(moved)).isAtMost(150f)
    }
}
