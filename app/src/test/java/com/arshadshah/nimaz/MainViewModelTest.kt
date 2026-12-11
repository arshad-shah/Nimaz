package com.arshadshah.nimaz

import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.core.navigation.Route
import com.arshadshah.nimaz.domain.repository.settings.AppChromeSettings
import com.arshadshah.nimaz.domain.repository.settings.AppSettings
import com.arshadshah.nimaz.presentation.theme.NimazPatternStyle
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * The composition root's chrome state.
 *
 * This mapping used to live inside `MainActivity.setContent`, where nothing could test it: the
 * stored theme string to a [ThemeMode], and the rule that turning patterns off wins over whatever
 * style is stored. A theme that silently fell back to the system one after a stored-value change
 * would only ever have been seen on a device.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private class FakeChromeSettings : AppChromeSettings {
        override val themeMode = MutableStateFlow("system")
        override val dynamicColor = MutableStateFlow(false)
        override val hapticFeedback = MutableStateFlow(true)
        override val animationsEnabled = MutableStateFlow(true)
        override val use24HourFormat = MutableStateFlow(false)
        override val useHijriPrimary = MutableStateFlow(false)
        override val showIslamicPatterns = MutableStateFlow(true)
        override val patternStyle = MutableStateFlow("CORNER_MEDALLION")
        override val appLanguage: Flow<String> = MutableStateFlow("en")
    }

    private class FakeAppSettings(completed: Boolean = true) : AppSettings {
        override val onboardingCompleted = MutableStateFlow(completed)
        override suspend fun setOnboardingCompleted(completed: Boolean) {
            onboardingCompleted.value = completed
        }
        override val appLanguage: Flow<String> = MutableStateFlow("en")
        override suspend fun setAppLanguage(language: String) = Unit
    }

    @Test
    fun `the start destination is unknown until the first-run flag is read`() {
        val app = object : AppSettings by FakeAppSettings() {
            override val onboardingCompleted: Flow<Boolean> = flow { kotlinx.coroutines.awaitCancellation() }
        }
        val vm = MainViewModel(FakeChromeSettings(), app, RecordingTelemetry())

        assertThat(vm.startDestination.value).isNull()
    }

    @Test
    fun `a completed first run starts on home, a fresh install on onboarding`() =
        runTest(dispatcher) {
            val done = MainViewModel(FakeChromeSettings(), FakeAppSettings(true), RecordingTelemetry())
            val fresh = MainViewModel(FakeChromeSettings(), FakeAppSettings(false), RecordingTelemetry())
            backgroundScope.launch { done.startDestination.collect {} }
            backgroundScope.launch { fresh.startDestination.collect {} }

            assertThat(done.startDestination.value).isEqualTo(Route.Home)
            assertThat(fresh.startDestination.value).isEqualTo(Route.Onboarding)
        }

    /**
     * A `NavHost` handed a new start destination rebuilds its graph and loses the back stack, so
     * finishing onboarding must not move it — Onboarding pops itself onto Home instead.
     */
    @Test
    fun `the start destination is decided once and does not follow the flag`() =
        runTest(dispatcher) {
            val app = FakeAppSettings(false)
            val vm = MainViewModel(FakeChromeSettings(), app, RecordingTelemetry())
            backgroundScope.launch { vm.startDestination.collect {} }

            app.setOnboardingCompleted(true)

            assertThat(vm.startDestination.value).isEqualTo(Route.Onboarding)
        }

    @Test
    fun `before anything is collected the state is the pre-load default`() {
        val vm = MainViewModel(FakeChromeSettings(), FakeAppSettings(), RecordingTelemetry())

        assertThat(vm.state.value).isEqualTo(AppChromeState())
    }

    @Test
    fun `stored preferences reach the chrome state`() = runTest(dispatcher) {
        val settings = FakeChromeSettings().apply {
            themeMode.value = "dark"
            dynamicColor.value = true
            hapticFeedback.value = false
            animationsEnabled.value = false
            use24HourFormat.value = true
            useHijriPrimary.value = true
            patternStyle.value = NimazPatternStyle.NONE.name
        }
        val settingsWithLanguage = object : AppChromeSettings by settings {
            override val appLanguage: Flow<String> = MutableStateFlow("fr")
        }
        val vm = MainViewModel(settingsWithLanguage, FakeAppSettings(), RecordingTelemetry())
        backgroundScope.launch { vm.state.collect {} }

        assertThat(vm.state.value).isEqualTo(
            AppChromeState(
                themeMode = ThemeMode.DARK,
                dynamicColor = true,
                hapticEnabled = false,
                animationsEnabled = false,
                use24HourFormat = true,
                useHijriPrimary = true,
                showIslamicPatterns = true,
                patternStyle = NimazPatternStyle.NONE,
                localeCode = "fr",
            )
        )
    }

    @Test
    fun `each stored theme string maps to its mode, and anything else is the system theme`() =
        runTest(dispatcher) {
            val settings = FakeChromeSettings()
            val vm = MainViewModel(settings, FakeAppSettings(), RecordingTelemetry())
            backgroundScope.launch { vm.state.collect {} }

            settings.themeMode.value = "light"
            assertThat(vm.state.value.themeMode).isEqualTo(ThemeMode.LIGHT)
            settings.themeMode.value = "dark"
            assertThat(vm.state.value.themeMode).isEqualTo(ThemeMode.DARK)
            settings.themeMode.value = "system"
            assertThat(vm.state.value.themeMode).isEqualTo(ThemeMode.SYSTEM)
            settings.themeMode.value = "sepia"
            assertThat(vm.state.value.themeMode).isEqualTo(ThemeMode.SYSTEM)
        }

    @Test
    fun `turning patterns off wins over the stored style`() = runTest(dispatcher) {
        val settings = FakeChromeSettings().apply { patternStyle.value = "CORNER_MEDALLION" }
        val vm = MainViewModel(settings, FakeAppSettings(), RecordingTelemetry())
        backgroundScope.launch { vm.state.collect {} }

        assertThat(vm.state.value.patternStyle).isEqualTo(NimazPatternStyle.CORNER_MEDALLION)

        settings.showIslamicPatterns.value = false

        assertThat(vm.state.value.showIslamicPatterns).isFalse()
        assertThat(vm.state.value.patternStyle).isEqualTo(NimazPatternStyle.NONE)
    }

    @Test
    fun `an unknown stored style falls back to the default style rather than throwing`() =
        runTest(dispatcher) {
            val settings = FakeChromeSettings().apply { patternStyle.value = "RETIRED_STYLE" }
            val vm = MainViewModel(settings, FakeAppSettings(), RecordingTelemetry())
            backgroundScope.launch { vm.state.collect {} }

            assertThat(vm.state.value.patternStyle).isEqualTo(NimazPatternStyle.CORNER_MEDALLION)
        }

    @Test
    fun `a preference store that throws is reported and leaves the default chrome`() =
        runTest(dispatcher) {
            val failure = IllegalStateException("datastore corrupt")
            val broken = object : AppChromeSettings by FakeChromeSettings() {
                override val themeMode: Flow<String> = flow { throw failure }
            }
            val telemetry = RecordingTelemetry()
            val vm = MainViewModel(broken, FakeAppSettings(), telemetry)
            backgroundScope.launch { vm.state.collect {} }

            assertThat(vm.state.value).isEqualTo(AppChromeState())
            // Coroutines' stack-trace recovery may hand over a copy, so compare what it says.
            assertThat(telemetry.exceptions).hasSize(1)
            assertThat(telemetry.exceptions.single()).isInstanceOf(IllegalStateException::class.java)
            assertThat(telemetry.exceptions.single()).hasMessageThat().isEqualTo(failure.message)
        }
}
