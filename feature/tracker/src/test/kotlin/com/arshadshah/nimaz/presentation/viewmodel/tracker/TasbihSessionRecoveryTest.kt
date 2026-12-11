package com.arshadshah.nimaz.presentation.viewmodel.tracker

import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.domain.model.TasbihPreset
import com.arshadshah.nimaz.domain.model.TasbihSession
import com.arshadshah.nimaz.domain.repository.CounterFeedback
import com.arshadshah.nimaz.domain.repository.settings.TasbihSettings
import com.arshadshah.nimaz.domain.time.FakeTodayProvider
import com.arshadshah.nimaz.domain.usecase.TasbihUseCases
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/**
 * The session the first tap starts, and the two ways the counter used to lose it: a failed
 * insert that latched `startingSession` for good, and re-selecting the preset already on the
 * counter, which reset it to zero.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TasbihSessionRecoveryTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var useCases: TasbihUseCases
    private lateinit var settings: TasbihSettings
    private lateinit var vm: TasbihViewModel

    private val preset = TasbihPreset(
        id = 7L, name = "SubhanAllah", arabicText = "", transliteration = "", translation = "",
        targetCount = 33, category = null, reference = null, isDefault = true,
        displayOrder = 7, createdAt = 0L, updatedAt = 0L,
    )

    private fun session(id: Long) = TasbihSession(
        id = id, presetId = preset.id, presetName = preset.name, date = 0L, currentCount = 1,
        targetCount = 33, totalLaps = 0, isCompleted = false, duration = null, startedAt = 0L,
        completedAt = null, note = null,
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        useCases = mockk(relaxed = true)
        settings = mockk(relaxed = true)
        every { settings.tasbihBeadMode } returns flowOf(false)
        every { settings.tasbihBeadDesign } returns flowOf("default")
        every { settings.tasbihSelectedPresetId } returns flowOf(-1L)
        every { settings.tasbihFavorites } returns flowOf(emptySet())
        every { settings.tasbihLeftHanded } returns flowOf(false)
        every { settings.tasbihSoundEnabled } returns flowOf(false)
        every { settings.tasbihVibrationEnabled } returns flowOf(false)
        every { settings.tasbihPresetSeedVersion } returns flowOf(100)
        coEvery { useCases.getActiveSession() } returns null
        coEvery { useCases.getSessionsForDate(any()) } returns flowOf(emptyList())
        coEvery { useCases.getSessionsInRange(any(), any()) } returns flowOf(emptyList())

        vm = TasbihViewModel(
            tasbihUseCases = useCases,
            tasbihSettings = settings,
            feedback = mockk<CounterFeedback>(relaxed = true),
            todayProvider = FakeTodayProvider(LocalDate.of(2026, 8, 14)),
            telemetry = RecordingTelemetry(),
        )
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a failed session insert is reported and the next tap starts counting again`() = runTest {
        advanceUntilIdle()
        coEvery { useCases.insertSession(any()) } throws IllegalStateException("disk I/O error")

        vm.onEvent(TasbihEvent.Increment)
        advanceUntilIdle()

        assertThat(vm.counterState.value.count).isEqualTo(0)
        assertThat(vm.counterState.value.writeError).isNotNull()

        // The disk recovers. Before the fix the guard was still latched, so this tap went to
        // `pendingTaps` and the counter stayed at 0 for the life of the screen.
        coEvery { useCases.insertSession(any()) } returns 11L
        coEvery { useCases.getSessionById(11L) } returns session(11L)
        vm.onEvent(TasbihEvent.Increment)
        advanceUntilIdle()

        assertThat(vm.counterState.value.count).isEqualTo(1)
        assertThat(vm.counterState.value.currentSession?.id).isEqualTo(11L)
        assertThat(vm.counterState.value.writeError).isNull()
    }

    @Test
    fun `a session that cannot be read back is a failure, not a silent zero`() = runTest {
        advanceUntilIdle()
        coEvery { useCases.insertSession(any()) } returns 11L
        coEvery { useCases.getSessionById(11L) } returns null

        vm.onEvent(TasbihEvent.Increment)
        advanceUntilIdle()
        assertThat(vm.counterState.value.writeError).isNotNull()

        vm.onEvent(TasbihEvent.Increment)
        advanceUntilIdle()
        // Retried, rather than swallowed into pendingTaps.
        coVerify(exactly = 2) { useCases.insertSession(any()) }
    }

    @Test
    fun `the write error is cleared once shown`() = runTest {
        advanceUntilIdle()
        coEvery { useCases.insertSession(any()) } throws IllegalStateException("disk I/O error")
        vm.onEvent(TasbihEvent.Increment)
        advanceUntilIdle()

        vm.onEvent(TasbihEvent.DismissWriteError)
        assertThat(vm.counterState.value.writeError).isNull()
    }

    @Test
    fun `re-selecting the preset already on the counter keeps the count and the session`() = runTest {
        coEvery { useCases.insertSession(any()) } returns 11L
        coEvery { useCases.getSessionById(11L) } returns session(11L)
        advanceUntilIdle()

        vm.onEvent(TasbihEvent.SelectPreset(preset))
        advanceUntilIdle()
        repeat(3) {
            vm.onEvent(TasbihEvent.Increment)
            advanceUntilIdle()
        }
        assertThat(vm.counterState.value.count).isEqualTo(3)

        vm.onEvent(TasbihEvent.SelectPreset(preset))
        advanceUntilIdle()

        assertThat(vm.counterState.value.count).isEqualTo(3)
        assertThat(vm.counterState.value.currentSession?.id).isEqualTo(11L)
        assertThat(vm.counterState.value.isActive).isTrue()
    }
}
