package com.arshadshah.nimaz.data.widget

import com.arshadshah.nimaz.domain.model.Khatam
import com.arshadshah.nimaz.domain.model.PrayerName
import com.arshadshah.nimaz.domain.model.PrayerStatus
import com.arshadshah.nimaz.domain.repository.KhatamRepository
import com.arshadshah.nimaz.domain.repository.PrayerRepository
import com.arshadshah.nimaz.domain.repository.RecordingWidgetRefresher
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

/**
 * The tracker and khatam widgets are told when the rows they draw change — whoever wrote them.
 *
 * Only `HomeViewModel.setPrayerStatus` pushed the tracker widget, so marking a prayer from the
 * Prayer Tracker screen, making up a missed one or restoring through sync left the home screen
 * unticked for up to thirty minutes, and nothing at all pushed the khatam widget (#716).
 */
class WidgetDataWatcherTest {

    private val dispatcher = StandardTestDispatcher()

    private val prayerRepository: PrayerRepository = mockk(relaxed = true)
    private val khatamRepository: KhatamRepository = mockk(relaxed = true)
    private val refresher = RecordingWidgetRefresher()

    /** Shared rather than state flows, so an equal value is re-emitted the way Room re-emits. */
    private val todayRecords = MutableSharedFlow<Map<PrayerName, PrayerStatus>>(replay = 1)

    private val khatam = Khatam(
        id = 1L, name = "Ramadan", isActive = true, totalAyahsRead = 100,
        createdAt = 0L, updatedAt = 0L,
    )
    private val activeKhatam = MutableSharedFlow<Khatam?>(replay = 1)

    /** A scope apart from `runTest`'s own (whose job would wait on the endless collection). */
    private val applicationScope = TestScope(dispatcher)

    @Before
    fun setUp() {
        todayRecords.tryEmit(emptyMap())
        activeKhatam.tryEmit(khatam)
        every { prayerRepository.getTodayPrayerRecords() } returns todayRecords
        every { khatamRepository.observeActiveKhatam() } returns activeKhatam
    }

    private fun watcher() =
        WidgetDataWatcher(prayerRepository, khatamRepository, refresher, applicationScope)

    /** The state at launch is what the widgets were already drawn from. */
    @Test
    fun `the state at startup does not trigger a refresh`() = runTest(dispatcher) {
        watcher().start()
        advanceUntilIdle()

        assertThat(refresher.refreshCount).isEqualTo(0)
        assertThat(refresher.khatamRefreshCount).isEqualTo(0)
    }

    @Test
    fun `a prayer status written anywhere refreshes the tracker widget`() = runTest(dispatcher) {
        watcher().start()
        advanceUntilIdle()

        todayRecords.emit(mapOf(PrayerName.ASR to PrayerStatus.PRAYED))
        advanceUntilIdle()

        assertThat(refresher.refreshCount).isEqualTo(1)
        assertThat(refresher.khatamRefreshCount).isEqualTo(0)
    }

    @Test
    fun `reading progress refreshes the khatam widget`() = runTest(dispatcher) {
        watcher().start()
        advanceUntilIdle()

        activeKhatam.emit(khatam.copy(totalAyahsRead = 248, updatedAt = 1L))
        advanceUntilIdle()

        assertThat(refresher.khatamRefreshCount).isEqualTo(1)
        assertThat(refresher.refreshCount).isEqualTo(0)
    }

    @Test
    fun `finishing the active khatam refreshes the khatam widget`() = runTest(dispatcher) {
        watcher().start()
        advanceUntilIdle()

        activeKhatam.emit(null)
        advanceUntilIdle()

        assertThat(refresher.khatamRefreshCount).isEqualTo(1)
    }

    /** Room re-emits on any write to the table, including one that changes nothing drawn. */
    @Test
    fun `an unchanged re-emission does not refresh`() = runTest(dispatcher) {
        watcher().start()
        advanceUntilIdle()

        todayRecords.emit(emptyMap())
        activeKhatam.emit(khatam.copy())
        advanceUntilIdle()

        assertThat(refresher.refreshCount).isEqualTo(0)
        assertThat(refresher.khatamRefreshCount).isEqualTo(0)
    }
}
