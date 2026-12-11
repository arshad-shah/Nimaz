package com.arshadshah.nimaz.storeshots

import android.app.Application
import com.arshadshah.nimaz.domain.model.TasbihCategory
import com.arshadshah.nimaz.domain.model.TasbihPreset
import com.arshadshah.nimaz.presentation.screens.tasbih.TasbihScreen
import com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihCounterStyle
import com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihCounterUiState
import com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihPresetsUiState
import com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihStatsUiState
import com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihViewModel
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Store screenshot: the tasbih bead strand, mid-round. See `StoreShots`. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34], qualifiers = StoreShots.QUALIFIERS)
class TasbihStoreShots(private val locale: String) {

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun locales() = StoreShots.locales()
    }

    @get:Rule(order = 0) val localeRule = StoreShots.localeRule(locale)
    @get:Rule(order = 1) val rule = createComponentComposeRule()

    private val preset = TasbihPreset(
        id = 1L,
        name = "SubhanAllah",
        arabicText = "سُبْحَانَ ٱللَّٰهِ",
        transliteration = "SubhanAllah",
        translation = null,
        targetCount = 33,
        category = TasbihCategory.AFTER_PRAYER,
        reference = null,
        isDefault = true,
        displayOrder = 0,
        createdAt = 0L,
        updatedAt = 0L,
    )

    /**
     * Three beads from the end of a round: the strand then carries the gold imam bead and its
     * tassel on screen, which reads better as a still than the bare strand of an earlier count
     * or the Classic ring (both compared when this was chosen).
     */
    @Test fun tasbih() = render("tasbih", TasbihCounterStyle.BEADS, 30)

    private fun render(name: String, style: TasbihCounterStyle, count: Int) {
        val viewModel: TasbihViewModel = mockk(relaxed = true) {
            every { counterState } returns MutableStateFlow(
                TasbihCounterUiState(
                    selectedPreset = preset,
                    count = count,
                    laps = 1,
                    targetCount = 33,
                    isActive = true,
                    counterStyle = style,
                    beadDesignKey = "wood",
                )
            )
            every { statsState } returns MutableStateFlow(
                TasbihStatsUiState(totalToday = 120, baseTotalToday = 66, totalThisWeek = 742, completedSessions = 3, isLoading = false)
            )
            every { presetsState } returns MutableStateFlow(TasbihPresetsUiState(defaultPresets = listOf(preset), isLoading = false))
        }
        StoreShots.content(rule) { TasbihScreen(onNavigateToHistory = {}, viewModel = viewModel) }
        StoreShots.capture(rule, locale, name)
    }
}
