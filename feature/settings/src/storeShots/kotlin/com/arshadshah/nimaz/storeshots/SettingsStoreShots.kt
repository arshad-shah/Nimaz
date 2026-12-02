package com.arshadshah.nimaz.storeshots

import android.app.Application
import com.arshadshah.nimaz.domain.model.AsrCalculation
import com.arshadshah.nimaz.domain.model.CalculationMethod
import com.arshadshah.nimaz.domain.model.HighLatitudeRule
import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.domain.prayer.PrayerTimeCalculator
import com.arshadshah.nimaz.presentation.screens.settings.PrayerTimesHelpScreen
import com.arshadshah.nimaz.presentation.viewmodel.settings.PrayerPreviewUiState
import com.arshadshah.nimaz.presentation.viewmodel.settings.PrayerSettingsUiState
import com.arshadshah.nimaz.testing.FakeSettingsScreenViewModel
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDateTime

/** Store screenshot: "How prayer times work", with today's daylight strip for Dublin. See `StoreShots`. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34], qualifiers = StoreShots.QUALIFIERS)
class SettingsStoreShots(private val locale: String) {

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun locales() = StoreShots.locales()
    }

    @get:Rule(order = 0) val localeRule = StoreShots.localeRule(locale)
    @get:Rule(order = 1) val rule = createComponentComposeRule()

    private fun local(instant: kotlin.time.Instant): LocalDateTime =
        java.time.Instant.ofEpochMilli(instant.toEpochMilliseconds()).atZone(StoreShots.ZONE).toLocalDateTime()

    @Test
    fun prayerTimesHelp() {
        val calculator = PrayerTimeCalculator()
        fun times(method: CalculationMethod, asr: AsrCalculation = AsrCalculation.STANDARD) =
            calculator.getPrayerTimes(
                StoreShots.LATITUDE, StoreShots.LONGITUDE, StoreShots.DATE, method, asr, HighLatitudeRule.TWILIGHT_ANGLE,
            ).associate { it.type to local(it.time) }
        val today = times(CalculationMethod.MUSLIM_WORLD_LEAGUE)
        val vm = FakeSettingsScreenViewModel()
        vm.prayerState.value = PrayerSettingsUiState(
            calculationMethod = CalculationMethod.MUSLIM_WORLD_LEAGUE,
            asrMethod = AsrCalculation.STANDARD,
            highLatitudeRule = HighLatitudeRule.TWILIGHT_ANGLE,
        )
        vm.prayerPreview.value = PrayerPreviewUiState(
            date = StoreShots.DATE,
            times = today,
            methodFajr = CalculationMethod.entries.associateWith { times(it).getValue(PrayerType.FAJR) },
            methodIsha = CalculationMethod.entries.associateWith { times(it).getValue(PrayerType.ISHA) },
            asrTimes = AsrCalculation.entries.associateWith { times(CalculationMethod.MUSLIM_WORLD_LEAGUE, it).getValue(PrayerType.ASR) },
            locationName = "Dublin",
            latitude = StoreShots.LATITUDE,
        )
        StoreShots.content(rule) { PrayerTimesHelpScreen(section = null, onNavigateBack = {}, viewModel = vm.mock) }
        StoreShots.capture(rule, locale, "prayer_help")
    }
}
