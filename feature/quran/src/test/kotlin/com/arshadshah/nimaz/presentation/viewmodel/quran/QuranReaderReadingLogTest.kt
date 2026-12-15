package com.arshadshah.nimaz.presentation.viewmodel.quran

import com.arshadshah.nimaz.core.common.toUtcMidnightMillis
import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.core.text.FakeStringProvider
import com.arshadshah.nimaz.domain.model.MushafScript
import com.arshadshah.nimaz.domain.model.QuranReadAyah
import com.arshadshah.nimaz.domain.reading.VisibleAyah
import com.arshadshah.nimaz.domain.repository.SettingsRepository
import com.arshadshah.nimaz.domain.usecase.QuranReadingUseCases
import com.arshadshah.nimaz.domain.usecase.RecordQuranReadingUseCase
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * The reader's half of the Qur'an reading log: it feeds the detector what is on screen and writes
 * what the detector credits — verses as they are read, seconds when the reader is left.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class QuranReaderReadingLogTest {

    private val dispatcher = StandardTestDispatcher()
    private val record: RecordQuranReadingUseCase = mockk(relaxed = true)
    private val clock = MutableClock(Instant.parse("2026-12-15T10:00:00Z"))
    private val today = LocalDate.of(2026, 12, 15).toUtcMidnightMillis()

    private lateinit var settings: SettingsRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        settings = mockk(relaxed = true)
        every { settings.quranMushafScript } returns MutableStateFlow(MushafScript.MADANI.name)
        every { settings.quranTranslatorId } returns MutableStateFlow("sahih_international")
        every { settings.showTranslation } returns MutableStateFlow(true)
        every { settings.showTransliteration } returns MutableStateFlow(false)
        every { settings.quranArabicFontSize } returns MutableStateFlow(28f)
        every { settings.quranArabicFont } returns MutableStateFlow("amiri")
        every { settings.quranTranslationFontSize } returns MutableStateFlow(16f)
        every { settings.continuousReading } returns MutableStateFlow(true)
        every { settings.keepScreenOn } returns MutableStateFlow(true)
        every { settings.selectedReciterId } returns MutableStateFlow(null)
        every { settings.showTajweed } returns MutableStateFlow(false)
        every { settings.tajweedUnderline } returns MutableStateFlow(false)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = QuranReaderViewModel(
        mockk(relaxed = true),
        mockk(relaxed = true),
        settings,
        mockk(relaxed = true),
        QuranReadingUseCases(recordReading = record),
        RecordingTelemetry(),
        FakeStringProvider(),
        clock,
    )

    /** 100 letters: six seconds to read. */
    private fun verse(id: Int) = VisibleAyah(id = id, surah = 18, page = 293, letters = 100)

    @Test
    fun `a verse kept on screen is logged as read, and the time when the reader is left`() = runTest(dispatcher) {
        val vm = viewModel()

        vm.onEvent(QuranReaderEvent.VisibleAyahsChanged(listOf(verse(1), verse(2))))
        clock.advance(10_000)
        vm.onEvent(QuranReaderEvent.ReaderPaused)
        advanceUntilIdle()

        coVerify { record(today, listOf(QuranReadAyah(ayahId = 1, surah = 18, page = 293)), 10) }
    }

    @Test
    fun `verses scrolled past are not logged, only the seconds`() = runTest(dispatcher) {
        val vm = viewModel()

        (1..10).forEach { id ->
            vm.onEvent(QuranReaderEvent.VisibleAyahsChanged(listOf(verse(id))))
            clock.advance(200)
        }
        vm.onEvent(QuranReaderEvent.ReaderPaused)
        advanceUntilIdle()

        coVerify(exactly = 0) { record(any(), match { it.isNotEmpty() }, any()) }
        coVerify { record(today, emptyList(), 2) }
    }

    @Test
    fun `time in the background is not reading time`() = runTest(dispatcher) {
        val vm = viewModel()

        vm.onEvent(QuranReaderEvent.VisibleAyahsChanged(listOf(verse(1))))
        clock.advance(3_000)
        vm.onEvent(QuranReaderEvent.ReaderPaused)
        clock.advance(60 * 60_000L)
        vm.onEvent(QuranReaderEvent.ReaderResumed)
        clock.advance(4_000)
        vm.onEvent(QuranReaderEvent.ReaderPaused)
        advanceUntilIdle()

        coVerify { record(today, emptyList(), 3) }
        coVerify { record(today, listOf(QuranReadAyah(1, 18, 293)), 4) }
    }

    private class MutableClock(private var now: Instant) : Clock() {
        fun advance(millis: Long) {
            now = now.plusMillis(millis)
        }

        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = this
        override fun instant(): Instant = now
    }
}
