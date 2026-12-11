package com.arshadshah.nimaz.presentation.viewmodel.tracker

import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.domain.model.TasbihSession
import com.arshadshah.nimaz.domain.repository.SettingsRepository
import com.arshadshah.nimaz.domain.time.FakeTodayProvider
import com.arshadshah.nimaz.domain.usecase.TasbihUseCases
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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
 * The dhikr list's **Recent** section: the adhkar counted this week, newest first.
 *
 * It is derived from the sessions already loaded for History, so it needs no new preference and
 * no new query — and nothing else in the app would notice if it drifted.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TasbihRecentDhikrTest {

    private fun session(id: Long, presetId: Long?, startedAt: Long) = TasbihSession(
        id = id,
        presetId = presetId,
        presetName = null,
        date = 0L,
        currentCount = 1,
        targetCount = 33,
        totalLaps = 0,
        isCompleted = false,
        duration = null,
        startedAt = startedAt,
        completedAt = null,
        note = null,
    )

    @Test
    fun `recent is newest first, each dhikr once, free counts skipped, at most three`() {
        val sessions = listOf(
            session(1, presetId = 10, startedAt = 100),
            session(2, presetId = null, startedAt = 600), // a free count has no dhikr
            session(3, presetId = 20, startedAt = 300),
            session(4, presetId = 10, startedAt = 500), // counted again: moves up, not twice
            session(5, presetId = 30, startedAt = 200),
            session(6, presetId = 40, startedAt = 50),
        )

        assertThat(recentPresetIds(sessions)).containsExactly(10L, 20L, 30L).inOrder()
    }

    @Test
    fun `no sessions means no recent section`() {
        assertThat(recentPresetIds(emptyList())).isEmpty()
    }

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the week's sessions feed the presets state's recent ids`() = runTest {
        val useCases: TasbihUseCases = mockk(relaxed = true) {
            every { getDefaultPresets() } returns flowOf(emptyList())
            every { getCustomPresets() } returns flowOf(emptyList())
            every { getSessionsForDate(any()) } returns flowOf(emptyList())
            every { getSessionsInRange(any(), any()) } returns flowOf(
                listOf(session(1, presetId = 5, startedAt = 10), session(2, presetId = 6, startedAt = 20))
            )
            coEvery { getActiveSession() } returns null
        }
        val prefs: SettingsRepository = mockk(relaxed = true) {
            every { tasbihBeadMode } returns flowOf(false)
            every { tasbihBeadDesign } returns flowOf("wood")
            every { tasbihSelectedPresetId } returns flowOf(0L)
            every { tasbihFavorites } returns flowOf(emptySet())
            every { tasbihLeftHanded } returns flowOf(false)
            every { tasbihPresetSeedVersion } returns MutableStateFlow(99)
        }
        val vm = TasbihViewModel(
            useCases, prefs, mockk(relaxed = true), FakeTodayProvider(LocalDate.now()), RecordingTelemetry(),
        )
        advanceUntilIdle()

        assertThat(vm.presetsState.value.recentPresetIds).containsExactly(6L, 5L).inOrder()
    }
}
