package com.arshadshah.nimaz.domain.usecase.notification

import com.arshadshah.nimaz.domain.model.AsrCalculation
import com.arshadshah.nimaz.domain.model.CalculationMethod
import com.arshadshah.nimaz.domain.model.HighLatitudeRule
import com.arshadshah.nimaz.domain.model.PrayerCalculationSettings
import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.domain.model.UserPreferences
import com.arshadshah.nimaz.domain.repository.PrayerAlarmScheduler
import com.arshadshah.nimaz.domain.repository.SettingsRepository
import com.arshadshah.nimaz.domain.usecase.FakePrayerTimetableRepository
import com.arshadshah.nimaz.domain.usecase.prayerCalculationSettings
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

/**
 * The alarm set is built from what is persisted, and from nothing else.
 *
 * A prayer the user switched off in Notification Settings used to come back on, because the
 * reschedule read a `SettingsViewModel` snapshot taken at construction — and `hiltViewModel()`
 * gives each settings screen its own instance, so one screen's snapshot went stale the moment
 * another wrote. Turning Isha off on one screen and changing the Asr method on another re-armed
 * the Isha adhan.
 *
 * These tests exist to make that unrepresentable: there is no state to pass in any more.
 *
 * The scheduler is mocked as the domain port [PrayerAlarmScheduler], not the Android
 * `PrayerNotificationScheduler` it used to name: the use case no longer knows the concrete
 * class exists, which is what lets the domain layer compile without Android on its classpath.
 *
 * The calculation settings come from [FakePrayerTimetableRepository], and the [SettingsRepository]
 * mock deliberately holds **different** ones (Umm al-Qura, Hanafi, Dublin): the use case used to
 * rebuild the settings from those raw preferences itself (#717), a second copy of
 * `observeCalculationSettings` that Home and the widgets never saw. The test that tells the two
 * sources apart is the one that proves the alarm path has only one.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RescheduleNotificationsUseCaseTest {

    private lateinit var settings: SettingsRepository
    private lateinit var scheduler: PrayerAlarmScheduler

    /** What Home and the widgets compute from — the snapshot the alarms must use too. */
    private val repositorySettings = prayerCalculationSettings(
        latitude = 21.4225,
        longitude = 39.8262,
        name = "Makkah",
        calculationMethod = CalculationMethod.NORTH_AMERICA,
        asrCalculation = AsrCalculation.STANDARD,
        highLatitudeRule = HighLatitudeRule.SEVENTH_OF_THE_NIGHT,
        adjustments = mapOf(PrayerType.FAJR to -5, PrayerType.ISHA to 7),
    )
    private val prayers = FakePrayerTimetableRepository(repositorySettings)

    private val ishaEnabled = MutableStateFlow(true)
    private val notificationsEnabled = MutableStateFlow(true)

    @Before
    fun setUp() {
        settings = mockk(relaxed = true)
        scheduler = mockk(relaxed = true)

        every { settings.userPreferences } returns flowOf(preferences())
        every { settings.prayerNotificationsEnabled } returns notificationsEnabled
        every { settings.fajrNotificationEnabled } returns flowOf(true)
        every { settings.sunriseNotificationEnabled } returns flowOf(false)
        every { settings.dhuhrNotificationEnabled } returns flowOf(true)
        every { settings.asrNotificationEnabled } returns flowOf(true)
        every { settings.maghribNotificationEnabled } returns flowOf(true)
        every { settings.ishaNotificationEnabled } returns ishaEnabled
        // Raw preferences that disagree with the repository's resolved snapshot on purpose.
        every { settings.highLatitudeRule } returns flowOf("MIDDLE_OF_NIGHT")
        every { settings.fajrAdjustment } returns flowOf(20)
        every { settings.sunriseAdjustment } returns flowOf(0)
        every { settings.dhuhrAdjustment } returns flowOf(0)
        every { settings.asrAdjustment } returns flowOf(0)
        every { settings.maghribAdjustment } returns flowOf(0)
        every { settings.ishaAdjustment } returns flowOf(0)
        every { settings.fridayReminderEnabled } returns flowOf(false)
        every { settings.fridayReminderMinutes } returns flowOf(60)
        // preReminderMinutesByPrayer() reads a pair of flows per prayer; a relaxed mock
        // returns a Flow that emits nothing, and `.first()` on that throws.
        every { settings.prayerReminderEnabled(any()) } returns flowOf(false)
        every { settings.prayerReminderMinutes(any()) } returns flowOf(0)
    }

    private fun useCase() =
        RescheduleNotificationsUseCase(settings, prayers, scheduler, kotlinx.coroutines.Dispatchers.Unconfined)

    @Test
    fun `a prayer switched off is not re-armed`() = runTest {
        // Switched off on another settings screen, after this one was constructed.
        ishaEnabled.value = false

        useCase().invoke()

        assertThat(scheduledPrayers()).doesNotContain(PrayerType.ISHA)
    }

    @Test
    fun `the prayers that are on are armed`() = runTest {
        useCase().invoke()

        assertThat(scheduledPrayers()).containsExactly(
            PrayerType.FAJR,
            PrayerType.DHUHR,
            PrayerType.ASR,
            PrayerType.MAGHRIB,
            PrayerType.ISHA,
        )
    }

    @Test
    fun `notifications switched off globally schedule nothing`() = runTest {
        // The defaults-window variant: state held `notificationsEnabled = true` until ~40
        // sequential reads finished, so a tap on the first frame armed a full day of alarms
        // for a user who had them off.
        notificationsEnabled.value = false

        useCase().invoke()

        val enabled = slot<Boolean>()
        coVerify {
            scheduler.scheduleTodaysPrayerNotifications(
                any(), capture(enabled), any(), any(), any(), any(),
            )
        }
        assertThat(enabled.captured).isFalse()
    }

    @Test
    fun `the alarms get the repository's calculation settings, not a re-read of preferences`() =
        runTest {
            // #717. Before, the method, school, rule, adjustments and coordinates were rebuilt
            // here from `userPreferences` and six adjustment flows; a parse or default that
            // changed in `observeCalculationSettings` (where Home and the widgets read it) would
            // not reach the adhan. Every field differs between the two sources in this test.
            useCase().invoke()

            assertThat(capturedCalculationSettings()).isEqualTo(repositorySettings)
        }

    @Test
    fun `a settings change the repository reports reaches the next re-arm`() = runTest {
        useCase().invoke()
        val changed = repositorySettings.copy(
            calculationMethod = CalculationMethod.EGYPTIAN,
            adjustments = mapOf(PrayerType.MAGHRIB to 3),
        )
        prayers.setSettings(changed)

        useCase().invoke()

        assertThat(capturedCalculationSettings()).isEqualTo(changed)
    }

    @Test
    fun `every persisted value reaches the port, none dropped by the inversion`() = runTest {
        // The scheduler sits behind a domain port. Getting one argument wrong in that
        // translation is invisible: nothing crashes, nothing logs, the
        // alarm simply fires at the wrong minute or not at all, and a user finds out by missing
        // a prayer. So every argument is pinned, not just the prayer set.
        every { settings.prayerReminderEnabled("fajr") } returns flowOf(true)
        every { settings.prayerReminderMinutes("fajr") } returns flowOf(15)
        every { settings.fridayReminderEnabled } returns flowOf(true)
        every { settings.fridayReminderMinutes } returns flowOf(45)

        useCase().invoke()

        val calculation = slot<PrayerCalculationSettings>()
        val enabled = slot<Boolean>()
        val enabledPrayers = slot<Set<PrayerType>>()
        val preReminders = slot<Map<PrayerType, Int>>()
        val fridayOn = slot<Boolean>()
        val fridayMinutes = slot<Int>()
        coVerify {
            scheduler.scheduleTodaysPrayerNotifications(
                capture(calculation), capture(enabled), capture(enabledPrayers),
                capture(preReminders), capture(fridayOn), capture(fridayMinutes),
            )
        }

        assertThat(calculation.captured).isEqualTo(repositorySettings)
        assertThat(enabled.captured).isTrue()
        assertThat(enabledPrayers.captured).contains(PrayerType.FAJR)
        assertThat(preReminders.captured).containsExactly(PrayerType.FAJR, 15)
        assertThat(fridayOn.captured).isTrue()
        assertThat(fridayMinutes.captured).isEqualTo(45)
    }

    /** S11: the settings screens call this from the main thread; the blocking work must not run there. */
    @Test
    fun `the scheduler is called on the dispatcher the use case was given, not the caller's thread`() = runTest {
        val executor = java.util.concurrent.Executors.newSingleThreadExecutor { Thread(it, "alarm-io") }
        val dispatcher = executor.asCoroutineDispatcher()
        var thread: String? = null
        coEvery {
            scheduler.scheduleTodaysPrayerNotifications(
                any(), any(), any(), any(), any(), any(),
            )
        } answers { thread = Thread.currentThread().name }

        try {
            RescheduleNotificationsUseCase(settings, prayers, scheduler, dispatcher).invoke()
        } finally {
            executor.shutdown()
        }

        assertThat(thread).isEqualTo("alarm-io")
    }

    private fun scheduledPrayers(): Set<PrayerType> {
        val captured = slot<Set<PrayerType>>()
        coVerify {
            scheduler.scheduleTodaysPrayerNotifications(
                any(), any(), capture(captured), any(), any(), any(),
            )
        }
        return captured.captured
    }

    private fun capturedCalculationSettings(): PrayerCalculationSettings {
        val captured = mutableListOf<PrayerCalculationSettings>()
        coVerify {
            scheduler.scheduleTodaysPrayerNotifications(
                capture(captured), any(), any(), any(), any(), any(),
            )
        }
        return captured.last()
    }
}

private fun preferences() = UserPreferences(
    onboardingCompleted = true,
    themeMode = "system",
    dynamicColor = false,
    appLanguage = "en",
    calculationMethod = CalculationMethod.UMM_AL_QURA.name,
    asrCalculation = "hanafi",
    latitude = 53.35,
    longitude = -6.26,
    locationName = "Dublin",
    prayerNotificationsEnabled = true,
    quranTranslatorId = "en.sahih",
    showTranslation = true,
)
