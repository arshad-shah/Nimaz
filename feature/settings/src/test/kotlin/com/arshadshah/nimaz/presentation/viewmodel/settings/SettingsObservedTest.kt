package com.arshadshah.nimaz.presentation.viewmodel.settings

import com.arshadshah.nimaz.domain.model.CalculationMethod
import com.arshadshah.nimaz.domain.model.PrayerAlertStyle
import com.arshadshah.nimaz.testing.SettingsViewModelHarness
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.io.IOException

/**
 * Every settings block follows DataStore for the ViewModel's life — not just the Qur'an one.
 *
 * Each settings screen runs its own [SettingsViewModel]. When `loadSettings()` read the general,
 * prayer and notification blocks once with `.first()`, a change made on a sub-screen (theme,
 * calculation method, a prayer's alert) reached DataStore and that sub-screen's own instance, and
 * the Settings hub behind it went on showing what it had read when it opened.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsObservedTest {

    private val dispatcher = StandardTestDispatcher()
    private val harness = SettingsViewModelHarness()
    private val repo get() = harness.repo

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a change written by another screen reaches the hub's states`() = runTest {
        val hub = harness.build()
        advanceUntilIdle()
        assertThat(hub.generalState.value.theme).isEqualTo(AppTheme.SYSTEM)

        // Another SettingsViewModel instance (a sub-screen) writes DataStore.
        repo.themeMode.value = "dark"
        repo.hijriDayOffset.value = 1
        repo.calculationMethod.value = CalculationMethod.EGYPTIAN.name
        repo.maghribAdjustment.value = 3
        repo.fajrNotificationEnabled.value = false
        repo.alertStyles.getValue("fajr").value = PrayerAlertStyle.ADHAN
        repo.selectedAdhanSound.value = "MAKKAH"
        repo.duaArabicFontSize.value = 31f
        repo.hadithShowChain.value = false
        advanceUntilIdle()

        assertThat(hub.generalState.value.theme).isEqualTo(AppTheme.DARK)
        assertThat(hub.generalState.value.hijriDayOffset).isEqualTo(1)
        assertThat(hub.prayerState.value.calculationMethod).isEqualTo(CalculationMethod.EGYPTIAN)
        assertThat(hub.prayerState.value.maghribAdjustment).isEqualTo(3)
        assertThat(hub.notificationState.value.fajrNotification).isFalse()
        assertThat(hub.notificationState.value.alertStyles).containsEntry("fajr", PrayerAlertStyle.ADHAN)
        assertThat(hub.notificationState.value.selectedAdhanSound).isEqualTo("MAKKAH")
        assertThat(hub.duaState.value.arabicFontSize).isEqualTo(31f)
        assertThat(hub.hadithState.value.showChain).isFalse()
    }

    @Test
    fun `an optimistic update is not undone by the observer`() = runTest {
        val vm = harness.build()
        advanceUntilIdle()

        vm.onEvent(SettingsEvent.SetTheme(AppTheme.DARK))
        // The write lands, as DataStore would deliver it.
        repo.themeMode.value = "dark"
        advanceUntilIdle()

        assertThat(vm.generalState.value.theme).isEqualTo(AppTheme.DARK)
    }

    @Test
    fun `one unreadable block is reported and the others still load`() = runTest {
        every { repo.mock.themeMode } returns flow { throw IOException("corrupt preferences") }
        repo.calculationMethod.value = CalculationMethod.EGYPTIAN.name
        repo.notificationReminderMinutes.value = 25

        val vm = harness.build()
        advanceUntilIdle()

        assertThat(harness.telemetry.exceptions.map { it.message }).contains("corrupt preferences")
        // One read used to abort the whole loader, leaving every block on its defaults.
        assertThat(vm.prayerState.value.calculationMethod).isEqualTo(CalculationMethod.EGYPTIAN)
        assertThat(vm.notificationState.value.reminderMinutes).isEqualTo(25)
    }

    @Test
    fun `a failing translator preference is reported rather than crashing the Quran screen`() =
        runTest {
            every { repo.mock.quranTranslatorId } returns flow { throw IOException("translator") }

            val vm = harness.build()
            backgroundScope.launch { vm.quranState.collect {} }
            advanceUntilIdle()

            // Both the Quran combine and the preview's upstream read it; neither may escape.
            assertThat(harness.telemetry.errors.map { it.type })
                .containsAtLeast("observe_quran_settings", "observe_translator_id")
        }
}
