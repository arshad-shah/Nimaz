package com.arshadshah.nimaz.core.util

import com.arshadshah.nimaz.domain.model.AsrCalculation
import com.arshadshah.nimaz.domain.model.CalculationMethod
import com.arshadshah.nimaz.domain.model.HighLatitudeRule
import com.arshadshah.nimaz.domain.model.PrayerCalculationSettings
import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.domain.model.resolveLocation
import com.arshadshah.nimaz.domain.repository.SettingsRepository
import com.arshadshah.nimaz.domain.usecase.notification.RescheduleNotificationsUseCase
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.verify
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

/**
 * After a reboot, **nothing re-arms a prayer alarm except this**.
 *
 * If it regresses, prayer notifications stop — silently. There is no crash, no error state and
 * no screen that shows an alarm was expected, so a user notices weeks later if at all. That is
 * the failure these tests exist for, and why the logic was lifted out of `BootReceiver` (851
 * lines, a `BroadcastReceiver`, untestable) to somewhere it could have them.
 *
 * Verifications against [PrayerNotificationScheduler.scheduleTodaysPrayerNotifications] below are
 * named rather than positional, so a positional `any()`-list cannot silently shift.
 *
 * The calculation settings come from the **real** `PrayerRepositoryImpl` over the settings mock
 * ([settingsBackedPrayerRepository]): since #717 that is where the alarm path reads them, the
 * same snapshot Home and the widgets compute from.
 */
class PrayerReschedulerTest {

    private lateinit var settings: SettingsRepository
    private lateinit var scheduler: PrayerNotificationScheduler

    @Before
    fun setUp() {
        scheduler = mockk(relaxed = true)
        settings = mockk(relaxed = true) {
            // enabledPrayerTypes() reads these six flags one by one.
            every { fajrNotificationEnabled } returns flowOf(true)
            every { sunriseNotificationEnabled } returns flowOf(false)
            every { dhuhrNotificationEnabled } returns flowOf(true)
            every { asrNotificationEnabled } returns flowOf(false)
            every { maghribNotificationEnabled } returns flowOf(true)
            every { ishaNotificationEnabled } returns flowOf(false)
            every { fridayReminderEnabled } returns flowOf(true)
            every { fridayReminderMinutes } returns flowOf(30)
            // preReminderMinutesByPrayer() — nothing enabled, so no reminders.
            every { prayerReminderEnabled(any()) } returns flowOf(false)
            every { prayerReminderMinutes(any()) } returns flowOf(0)
            every { prayerNotificationsEnabled } returns flowOf(true)
            every { highLatitudeRule } returns flowOf("")
            // What PrayerRepository.observeCalculationSettings() resolves the location and
            // method from.
            every { latitude } returns flowOf(51.5)
            every { longitude } returns flowOf(-0.12)
            every { locationName } returns flowOf("London")
            every { calculationMethod } returns flowOf("MUSLIM_WORLD_LEAGUE")
            every { asrCalculation } returns flowOf("STANDARD")
            every { fajrAdjustment } returns flowOf(0)
            every { sunriseAdjustment } returns flowOf(0)
            every { dhuhrAdjustment } returns flowOf(0)
            every { asrAdjustment } returns flowOf(0)
            every { maghribAdjustment } returns flowOf(0)
            every { ishaAdjustment } returns flowOf(0)
        }
    }

    // The real use case over the fake settings: what is under test is that the reboot path
    // reaches the scheduler with every value the user set, and the use case is that path.
    private fun rescheduler() =
        PrayerRescheduler(
            RescheduleNotificationsUseCase(
                settings,
                settingsBackedPrayerRepository(settings),
                scheduler,
                kotlinx.coroutines.Dispatchers.Unconfined,
            ),
        )

    private fun london(
        calculationMethod: CalculationMethod = CalculationMethod.MUSLIM_WORLD_LEAGUE,
        asrCalculation: AsrCalculation = AsrCalculation.STANDARD,
        highLatitudeRule: HighLatitudeRule? = null,
        adjustments: Map<PrayerType, Int> = PrayerType.entries.associateWith { 0 },
    ) = PrayerCalculationSettings(
        location = resolveLocation(51.5, -0.12, "London"),
        calculationMethod = calculationMethod,
        asrCalculation = asrCalculation,
        highLatitudeRule = highLatitudeRule,
        adjustments = adjustments,
    )

    /**
     * S1: the reboot and midnight paths used to pass only seven of the eleven values, so the
     * port's defaults (MWL, Standard Asr, no adjustments) replaced what the user chose — a
     * Hanafi user's Asr alert fired up to an hour early, and a "+2 min" Fajr fired on the dot.
     */
    @Test
    fun `a reboot reschedules with the user's method, Asr rule, high-latitude rule and adjustments`() = runTest {
        every { settings.calculationMethod } returns flowOf("NORTH_AMERICA")
        every { settings.asrCalculation } returns flowOf("HANAFI")
        every { settings.highLatitudeRule } returns flowOf("SEVENTH_OF_THE_NIGHT")
        every { settings.fajrAdjustment } returns flowOf(2)
        every { settings.ishaAdjustment } returns flowOf(-3)

        val ok = rescheduler().rescheduleToday()

        assertThat(ok).isTrue()
        coVerify(exactly = 1) {
            scheduler.scheduleTodaysPrayerNotifications(
                calculationSettings = london(
                    calculationMethod = CalculationMethod.NORTH_AMERICA,
                    asrCalculation = AsrCalculation.HANAFI,
                    highLatitudeRule = HighLatitudeRule.SEVENTH_OF_THE_NIGHT,
                    adjustments = mapOf(
                        PrayerType.FAJR to 2,
                        PrayerType.SUNRISE to 0,
                        PrayerType.DHUHR to 0,
                        PrayerType.ASR to 0,
                        PrayerType.MAGHRIB to 0,
                        PrayerType.ISHA to -3,
                    ),
                ),
                notificationsEnabled = true,
                enabledPrayers = setOf(PrayerType.FAJR, PrayerType.DHUHR, PrayerType.MAGHRIB),
                preReminders = emptyMap(),
                fridayReminderEnabled = true,
                fridayReminderMinutes = 30,
            )
        }
    }

    @Test
    fun `a reboot reschedules today from the stored preferences`() = runTest {
        val ok = rescheduler().rescheduleToday()

        assertThat(ok).isTrue()
        coVerify(exactly = 1) {
            scheduler.scheduleTodaysPrayerNotifications(
                calculationSettings = london(),
                notificationsEnabled = true,
                enabledPrayers = setOf(PrayerType.FAJR, PrayerType.DHUHR, PrayerType.MAGHRIB),
                preReminders = emptyMap(),
                fridayReminderEnabled = true,
                fridayReminderMinutes = 30,
            )
        }
    }

    /** Notifications switched off must reach the scheduler as off, not as "skip the call". */
    @Test
    fun `notifications disabled still reschedules, with the flag off`() = runTest {
        every { settings.prayerNotificationsEnabled } returns flowOf(false)

        rescheduler().rescheduleToday()

        coVerify(exactly = 1) {
            scheduler.scheduleTodaysPrayerNotifications(
                calculationSettings = any(),
                notificationsEnabled = false,
                enabledPrayers = any(),
                preReminders = any(),
                fridayReminderEnabled = any(),
                fridayReminderMinutes = any(),
            )
        }
    }

    /**
     * A receiver has nowhere to propagate to, and crashing on boot is worse than one missed
     * re-arm — so a failure is reported and swallowed. It must not escape.
     */
    @Test
    fun `a scheduler failure is reported, not thrown`() = runTest {
        // `coEvery`: scheduleTodaysPrayerNotifications suspends (it reads settings itself).
        coEvery {
            scheduler.scheduleTodaysPrayerNotifications(
                calculationSettings = any(),
                notificationsEnabled = any(),
                enabledPrayers = any(),
                preReminders = any(),
                fridayReminderEnabled = any(),
                fridayReminderMinutes = any(),
            )
        } throws IllegalStateException("alarm manager said no")

        val ok = rescheduler().rescheduleToday()

        assertThat(ok).isFalse()
    }

    @Test
    fun `a preferences failure is reported, not thrown`() = runTest {
        every { settings.latitude } throws IllegalStateException("datastore corrupt")

        val ok = rescheduler().rescheduleToday()

        assertThat(ok).isFalse()
        coVerify(exactly = 0) {
            scheduler.scheduleTodaysPrayerNotifications(
                calculationSettings = any(),
                notificationsEnabled = any(),
                enabledPrayers = any(),
                preReminders = any(),
                fridayReminderEnabled = any(),
                fridayReminderMinutes = any(),
            )
        }
    }
}
