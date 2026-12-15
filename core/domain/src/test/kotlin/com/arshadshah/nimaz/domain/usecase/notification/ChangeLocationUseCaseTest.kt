package com.arshadshah.nimaz.domain.usecase.notification

import com.arshadshah.nimaz.domain.model.UserPreferences
import com.arshadshah.nimaz.domain.repository.PrayerAlarmScheduler
import com.arshadshah.nimaz.domain.repository.SettingsRepository
import com.arshadshah.nimaz.domain.repository.settings.LocationSettings
import com.arshadshah.nimaz.domain.usecase.FakePrayerTimetableRepository
import com.arshadshah.nimaz.domain.usecase.prayerCalculationSettings
import io.mockk.every
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * S2: a new location re-arms the alarms **for the new place**, once.
 *
 * The location and the alarm settings are one DataStore behind two interfaces, so the fake
 * settings here share one [MutableStateFlow]: a write through [LocationSettings] is what the
 * reschedule reads back through [SettingsRepository], exactly as on a device. The prayer
 * repository's resolved settings — what the reschedule computes alarms from since #717 — are
 * updated by the same write, as `observeCalculationSettings` re-emits on a device.
 */
class ChangeLocationUseCaseTest {

    private val stored = MutableStateFlow(prefs(latitude = 51.5074, longitude = -0.1278, name = "London"))

    private val prayers = FakePrayerTimetableRepository(
        prayerCalculationSettings(latitude = 51.5074, longitude = -0.1278, name = "London"),
    )

    private val locationSettings = object : LocationSettings {
        override val latitude: Flow<Double> = stored.map { it.latitude }
        override val longitude: Flow<Double> = stored.map { it.longitude }
        override val locationName: Flow<String> = stored.map { it.locationName }
        override val userPreferences: Flow<UserPreferences> = stored
        override suspend fun updateLocation(latitude: Double, longitude: Double, name: String) {
            stored.update { it.copy(latitude = latitude, longitude = longitude, locationName = name) }
            prayers.setSettings(prayerCalculationSettings(latitude, longitude, name))
        }
    }

    private val settings = mockk<SettingsRepository>(relaxed = true) {
        every { userPreferences } returns stored
        every { prayerNotificationsEnabled } returns flowOf(true)
        every { fajrNotificationEnabled } returns flowOf(true)
        every { sunriseNotificationEnabled } returns flowOf(false)
        every { dhuhrNotificationEnabled } returns flowOf(true)
        every { asrNotificationEnabled } returns flowOf(true)
        every { maghribNotificationEnabled } returns flowOf(true)
        every { ishaNotificationEnabled } returns flowOf(true)
        every { highLatitudeRule } returns flowOf("")
        every { fajrAdjustment } returns flowOf(0)
        every { sunriseAdjustment } returns flowOf(0)
        every { dhuhrAdjustment } returns flowOf(0)
        every { asrAdjustment } returns flowOf(0)
        every { maghribAdjustment } returns flowOf(0)
        every { ishaAdjustment } returns flowOf(0)
        every { fridayReminderEnabled } returns flowOf(false)
        every { fridayReminderMinutes } returns flowOf(60)
        every { prayerReminderEnabled(any()) } returns flowOf(false)
        every { prayerReminderMinutes(any()) } returns flowOf(0)
    }

    private val scheduler = mockk<PrayerAlarmScheduler>(relaxed = true)

    private val useCase = ChangeLocationUseCase(
        locationSettings,
        RescheduleNotificationsUseCase(settings, prayers, scheduler, kotlinx.coroutines.Dispatchers.Unconfined),
    )

    @Test
    fun `picking Istanbul re-arms once, with Istanbul's coordinates`() = runTest {
        useCase(latitude = 41.0082, longitude = 28.9784, name = "Istanbul, Türkiye")

        coVerify(exactly = 1) {
            scheduler.scheduleTodaysPrayerNotifications(
                calculationSettings = match {
                    it.location.latitude == 41.0082 && it.location.longitude == 28.9784
                },
                notificationsEnabled = any(),
                enabledPrayers = any(),
                preReminders = any(),
                fridayReminderEnabled = any(),
                fridayReminderMinutes = any(),
            )
        }
        // And nothing for London.
        coVerify(exactly = 0) {
            scheduler.scheduleTodaysPrayerNotifications(
                calculationSettings = match { it.location.latitude == 51.5074 },
                notificationsEnabled = any(),
                enabledPrayers = any(),
                preReminders = any(),
                fridayReminderEnabled = any(),
                fridayReminderMinutes = any(),
            )
        }
    }

    private fun prefs(latitude: Double, longitude: Double, name: String) = UserPreferences(
        onboardingCompleted = true,
        themeMode = "system",
        dynamicColor = false,
        appLanguage = "en",
        calculationMethod = "MUSLIM_WORLD_LEAGUE",
        asrCalculation = "STANDARD",
        latitude = latitude,
        longitude = longitude,
        locationName = name,
        prayerNotificationsEnabled = true,
        quranTranslatorId = "en",
        showTranslation = true,
    )
}
