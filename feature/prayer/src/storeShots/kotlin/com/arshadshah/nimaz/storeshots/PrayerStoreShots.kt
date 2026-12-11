package com.arshadshah.nimaz.storeshots

import android.app.Application
import androidx.compose.foundation.layout.Box
import com.arshadshah.nimaz.domain.model.AsrCalculation
import com.arshadshah.nimaz.domain.model.CalculationMethod
import com.arshadshah.nimaz.domain.model.CompassAccuracy
import com.arshadshah.nimaz.domain.model.CompassData
import com.arshadshah.nimaz.domain.model.Location
import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.domain.model.QiblaCalculator
import com.arshadshah.nimaz.domain.model.QiblaInfo
import com.arshadshah.nimaz.presentation.components.organisms.MoonPhase
import com.arshadshah.nimaz.presentation.screens.prayer.PrayerTimesScreen
import com.arshadshah.nimaz.presentation.screens.qibla.QiblaScreen
import com.arshadshah.nimaz.presentation.viewmodel.prayer.PrayerTimesUiState
import com.arshadshah.nimaz.presentation.viewmodel.prayer.PrayerTimesViewModel
import com.arshadshah.nimaz.presentation.viewmodel.prayer.QiblaSettingsUiState
import com.arshadshah.nimaz.presentation.viewmodel.prayer.QiblaUiState
import com.arshadshah.nimaz.presentation.viewmodel.prayer.QiblaViewModel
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
import java.time.ZoneOffset

/** Store screenshots: the Prayer Times sky and the Qibla compass. See `StoreShots`. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34], qualifiers = StoreShots.QUALIFIERS)
class PrayerStoreShots(private val locale: String) {

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun locales() = StoreShots.locales()
    }

    @get:Rule(order = 0) val localeRule = StoreShots.localeRule(locale)
    @get:Rule(order = 1) val rule = createComponentComposeRule()

    @Test
    fun prayerTimes() {
        val prayers = StoreShots.prayerDisplays()
        val byType = prayers.associate { it.type to it.timeAt }
        val sunrise = byType.getValue(PrayerType.SUNRISE)
        val sunset = byType.getValue(PrayerType.MAGHRIB)
        fun fraction(at: kotlin.time.Instant): Float {
            val t = java.time.Instant.ofEpochMilli(at.toEpochMilliseconds()).atZone(StoreShots.ZONE).toLocalTime()
            return (t.hour * 60 + t.minute) / 1440f
        }
        val daylight = (sunset - sunrise).inWholeMinutes
        val state = PrayerTimesUiState(
            locationName = "Dublin",
            selectedDate = StoreShots.DATE,
            isToday = true,
            prayers = StoreShots.prayerDisplays(prayed = setOf(PrayerType.FAJR, PrayerType.DHUHR, PrayerType.ASR, PrayerType.MAGHRIB)),
            tomorrowFajrAt = StoreShots.prayerTimes(StoreShots.DATE.plusDays(1)).first { it.type == PrayerType.FAJR }.time,
            moonFraction = MoonPhase.fractionForEpochMillis(
                StoreShots.DATE.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            ),
            sunriseFraction = fraction(sunrise),
            sunsetFraction = fraction(sunset),
            sunriseAt = sunrise,
            sunsetAt = sunset,
            // Built exactly as PrayerTimesViewModel builds them.
            daylight = "${daylight / 60}h ${daylight % 60}m",
            methodLabel = "${CalculationMethod.MUSLIM_WORLD_LEAGUE.shortName()} · ${AsrCalculation.STANDARD.shortName()}",
        )
        val viewModel: PrayerTimesViewModel = mockk(relaxed = true) {
            every { this@mockk.state } returns MutableStateFlow(state)
        }
        // Dusk, between Maghrib and Isha: the sky at its most colourful, and a different scene
        // from Home's afternoon so the two screens do not read as one.
        StoreShots.content(rule, time = StoreShots.DATE.atTime(20, 41)) {
            PrayerTimesScreen(onNavigateBack = {}, onNavigateToSettings = {}, onNavigateToLocation = {}, viewModel = viewModel)
        }
        StoreShots.capture(rule, locale, "prayer_times")
    }

    @Test
    fun qibla() {
        val direction = QiblaCalculator.calculateQiblaDirection(StoreShots.LATITUDE, StoreShots.LONGITUDE)
        // Held just off the bearing: inside the five-degree threshold, so the compass shows its
        // "facing the qibla" state, and in the same compass sector so both cards agree.
        val heading = (direction.bearing - 0.6).toFloat()
        val location = Location(
            id = 1, name = "Dublin", latitude = StoreShots.LATITUDE, longitude = StoreShots.LONGITUDE,
            timezone = StoreShots.ZONE.id, country = "Ireland", city = "Dublin", isCurrentLocation = true,
            isFavorite = false, calculationMethod = CalculationMethod.MUSLIM_WORLD_LEAGUE,
            asrCalculation = AsrCalculation.STANDARD, highLatitudeRule = null, fajrAngle = null, ishaAngle = null,
        )
        val state = QiblaUiState(
            qiblaDirection = direction,
            qiblaInfo = QiblaInfo(
                direction = direction, locationName = "Dublin", latitude = StoreShots.LATITUDE,
                longitude = StoreShots.LONGITUDE,
                distanceToMecca = QiblaCalculator.calculateDistanceToMecca(StoreShots.LATITUDE, StoreShots.LONGITUDE),
            ),
            compassData = CompassData(azimuth = heading, accuracy = CompassAccuracy.HIGH, timestamp = 0L),
            currentLocation = location,
            isCompassReady = true,
            isFacingQibla = true,
            rotationToQibla = 0.6f,
            animatedAzimuth = heading,
            isLoading = false,
        )
        val viewModel: QiblaViewModel = mockk(relaxed = true) {
            every { qiblaState } returns MutableStateFlow(state)
            every { settingsState } returns MutableStateFlow(QiblaSettingsUiState())
        }
        StoreShots.content(rule) {
            QiblaScreen(onNavigateBack = {}, onOpenLocation = {}, viewModel = viewModel, cameraPreview = { Box(it) })
        }
        StoreShots.capture(rule, locale, "qibla")
    }
}
