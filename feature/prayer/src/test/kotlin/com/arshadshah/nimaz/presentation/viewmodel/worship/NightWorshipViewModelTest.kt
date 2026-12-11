package com.arshadshah.nimaz.presentation.viewmodel.worship

import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.domain.time.FakeTodayProvider
import java.time.LocalDate
import com.arshadshah.nimaz.domain.model.HighLatitudeRule
import com.arshadshah.nimaz.domain.usecase.prayerCalculationSettings
import com.arshadshah.nimaz.domain.usecase.buildPrayerUseCases
import com.arshadshah.nimaz.domain.usecase.FakePrayerTimetableRepository
import com.arshadshah.nimaz.domain.repository.SettingsRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import com.arshadshah.nimaz.domain.usecase.PrayerUseCases
import io.mockk.coEvery
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The night worship hub's ViewModel.
 *
 * Two things are worth pinning here, and both are cheap to get wrong:
 *
 * 1. **Fajr comes from tomorrow.** The window runs from tonight's last third to the *next* Fajr.
 *    Taking today's Fajr would close the window at a time already past, leaving the hub
 *    permanently reading "tonight's window has passed" — for a screen you reach from a card that
 *    just told you it is time to pray.
 * 2. **The counter moves in pairs**, because night prayer is offered two by two (Tirmidhi 437).
 *
 * The ViewModel publishes instants and no elapsed time at all, which is why there is nothing here
 * about countdowns: those are derived in the composable from the shared ticker. A ViewModel that
 * pushed "now" as state is what froze the timers in the first place.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NightWorshipViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    /**
     * The real astronomy behind a controllable settings snapshot.
     *
     * Six mocked preference flows used to stand in for this. The seam turns that into one value,
     * and keeps the calculation itself real — faking astronomy would let a wrong-day Fajr bug
     * through unnoticed, which is exactly the bug this suite exists for.
     */
    private lateinit var prayers: FakePrayerTimetableRepository

    /** Midday today: tonight's window is ahead and nothing waits on a Fajr. */
    private val noonClock: java.time.Clock = java.time.Clock.fixed(
        LocalDate.now().atTime(12, 0).atZone(java.time.ZoneId.systemDefault()).toInstant(),
        java.time.ZoneId.systemDefault(),
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        prayers = FakePrayerTimetableRepository(
            prayerCalculationSettings(
                latitude = LONDON_LAT,
                longitude = LONDON_LON,
                highLatitudeRule = HighLatitudeRule.MIDDLE_OF_THE_NIGHT,
            ),
        )
    }

    @Test
    fun `a failing settings stream reports instead of taking the app down`() = runTest {
        // Both launches read the settings flow *outside* computeNightTimes' runCatching, so
        // an upstream throw reached the thread's uncaught handler — in viewModelScope that
        // is a crash, not a caught error.
        val telemetry = RecordingTelemetry()
        val useCases = mockk<PrayerUseCases>(relaxed = true)
        every { useCases.observeCalculationSettings() } returns flow {
            throw IllegalStateException("settings unavailable")
        }

        val viewModel = NightWorshipViewModel(
            useCases,
            FakeTodayProvider(LocalDate.now()),
            dispatcher,
            telemetry,
            noonClock,
        )
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(false, viewModel.state.value.isLoading)
        assertTrue(telemetry.errors.isNotEmpty())
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `publishes tonight's window with fajr after the last third`() = runTest(dispatcher) {
        val viewModel = NightWorshipViewModel(
            buildPrayerUseCases(prayers),
            FakeTodayProvider(LocalDate.now()),
            dispatcher,
            RecordingTelemetry(),
            noonClock,
        )
        dispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.state.value
        assertNotNull("last third not resolved", state.lastThirdAt)
        assertNotNull("fajr not resolved", state.fajrAt)

        // The whole point of taking Fajr from tomorrow: the window must be forward-going.
        assertTrue(
            "Window is inverted — Fajr (${state.fajrAt}) is not after the last third " +
                "(${state.lastThirdAt}); the hub would always read as closed",
            state.fajrAt!! > state.lastThirdAt!!,
        )
    }

    @Test
    fun `stops loading once the night times resolve`() = runTest(dispatcher) {
        val viewModel = NightWorshipViewModel(
            buildPrayerUseCases(prayers),
            FakeTodayProvider(LocalDate.now()),
            dispatcher,
            RecordingTelemetry(),
            noonClock,
        )
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(false, viewModel.state.value.isLoading)
        assertEquals(null, viewModel.state.value.error)
    }

    @Test
    fun `rakah counter moves two at a time and resets`() = runTest(dispatcher) {
        val viewModel = NightWorshipViewModel(
            buildPrayerUseCases(prayers),
            FakeTodayProvider(LocalDate.now()),
            dispatcher,
            RecordingTelemetry(),
            noonClock,
        )
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(0, viewModel.state.value.rakahCount)

        viewModel.onEvent(NightWorshipEvent.AddRakahPair)
        viewModel.onEvent(NightWorshipEvent.AddRakahPair)
        assertEquals("Night prayer is prayed two by two", 4, viewModel.state.value.rakahCount)

        viewModel.onEvent(NightWorshipEvent.ResetRakahs)
        assertEquals(0, viewModel.state.value.rakahCount)
    }

    /** A wall clock the test moves; coroutine time is moved separately. */
    private class MovableClock(var at: java.time.Instant) : java.time.Clock() {
        override fun getZone(): java.time.ZoneId = java.time.ZoneOffset.UTC
        override fun withZone(zone: java.time.ZoneId?): java.time.Clock = this
        override fun instant(): java.time.Instant = at
    }

    /**
     * P6. Before Fajr the live night is the one that began yesterday. Nothing recomputed when
     * Fajr arrived — the date had not changed, and the settings had not — so from Fajr until
     * midnight the hub showed last night's window as "Closed" instead of tonight's.
     */
    @Test
    fun `the window moves to tonight when Fajr passes`() = runTest(dispatcher) {
        val day = LocalDate.of(2026, 3, 14)
        val useCases = buildPrayerUseCases(prayers)
        val settings = prayerCalculationSettings(
            latitude = LONDON_LAT,
            longitude = LONDON_LON,
            highLatitudeRule = HighLatitudeRule.MIDDLE_OF_THE_NIGHT,
        )
        fun fajr(date: LocalDate) = useCases.getDaySchedule(date, settings)
            .first { it.type == com.arshadshah.nimaz.domain.model.PrayerType.FAJR }.time
        val fajrToday = fajr(day)
        val clock = MovableClock(
            java.time.Instant.ofEpochMilli(fajrToday.toEpochMilliseconds() - 60_000),
        )

        val viewModel = NightWorshipViewModel(
            useCases, FakeTodayProvider(day), dispatcher, RecordingTelemetry(), clock,
        )
        dispatcher.scheduler.runCurrent()
        assertEquals("before Fajr the night closes at this morning's Fajr", fajrToday, viewModel.state.value.fajrAt)

        clock.at = java.time.Instant.ofEpochMilli(fajrToday.toEpochMilliseconds() + 60_000)
        dispatcher.scheduler.advanceTimeBy(2 * 60_000L)
        dispatcher.scheduler.runCurrent()

        assertEquals("after Fajr the window is tonight's", fajr(day.plusDays(1)), viewModel.state.value.fajrAt)
        assertTrue(viewModel.state.value.lastThirdAt!! > fajrToday)
    }

    private companion object {
        const val LONDON_LAT = 51.5074
        const val LONDON_LON = -0.1278
    }
}
