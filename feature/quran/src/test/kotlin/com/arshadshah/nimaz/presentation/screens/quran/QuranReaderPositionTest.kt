package com.arshadshah.nimaz.presentation.screens.quran

import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.AudioState
import com.arshadshah.nimaz.domain.model.Ayah
import com.arshadshah.nimaz.domain.model.RecitationRepeat
import com.arshadshah.nimaz.domain.model.RevelationType
import com.arshadshah.nimaz.domain.model.Surah
import com.arshadshah.nimaz.domain.model.SurahWithAyahs
import com.arshadshah.nimaz.presentation.screens.str
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranBookmarksUiState
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranEvent
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranHomeUiState
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranReaderUiState
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranViewModel
import com.arshadshah.nimaz.presentation.viewmodel.quran.ReadingMode
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import androidx.compose.ui.test.junit4.StateRestorationTester
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Where the reader is, and what the screen does with it: the saved place (Q9), the jump made
 * when a surah opens at a verse (Q7), the page the mushaf opens on (Q8), the verse sheet's
 * Repeat (Q3) and the khatam badge (Q13).
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h900dp")
class QuranReaderPositionTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val readerState = MutableStateFlow(QuranReaderUiState(isLoading = false))
    private val audioState = MutableStateFlow(AudioState())
    private val events = mutableListOf<QuranEvent>()

    private val viewModel: QuranViewModel = mockk(relaxed = true) {
        every { readerState } returns this@QuranReaderPositionTest.readerState
        every { bookmarksState } returns MutableStateFlow(QuranBookmarksUiState())
        every { audioState } returns this@QuranReaderPositionTest.audioState
        every { homeState } returns MutableStateFlow(QuranHomeUiState())
        every { onEvent(any()) } answers { events += firstArg<QuranEvent>() }
    }

    private val baqarah = Surah(
        number = 2,
        nameArabic = "البقرة",
        nameEnglish = "The Cow",
        nameTransliteration = "Al-Baqarah",
        revelationType = RevelationType.MEDINAN,
        ayahCount = 60,
        orderInMushaf = 2,
        startPage = 2,
    )

    /** Verse n sits on page 2 + n / 5, so every few verses is a new page. */
    private fun ayah(n: Int, juz: Int = 1) = Ayah(
        id = 7 + n,
        surahNumber = 2,
        ayahNumber = n,
        textArabic = "آية $n",
        textSimple = "aya $n",
        juzNumber = juz,
        hizbNumber = 1,
        rubNumber = 0,
        pageNumber = 2 + n / 5,
        sajdaType = null,
        sajdaNumber = null,
        translation = "verse $n",
    )

    private val verses = (1..60).map { ayah(it) }

    private fun lastPosition() =
        events.filterIsInstance<QuranEvent.UpdateReadingPosition>().last()

    private fun list() = composeRule.onNode(hasScrollToIndexAction())

    // ---- Q9 ----

    @Test
    fun `in juz mode the row at the top is the verse saved, with no banner to subtract`() {
        readerState.value = QuranReaderUiState(
            isLoading = false,
            readingMode = ReadingMode.JUZ,
            ayahs = verses,
        )
        composeRule.setThemedContent {
            QuranReaderScreen(juzNumber = 1, onNavigateBack = {}, viewModel = viewModel)
        }
        composeRule.waitForIdle()

        list().performScrollToIndex(5)
        composeRule.waitForIdle()

        // Row 5 is the sixth verse: juz mode has no banner row in front of it.
        assertThat(lastPosition().ayah).isEqualTo(6)
    }

    // ---- Q7 ----

    @Test
    fun `bookmarking a verse does not throw the list back to the verse it opened at`() {
        readerState.value = QuranReaderUiState(
            isLoading = false,
            readingMode = ReadingMode.SURAH,
            surahWithAyahs = SurahWithAyahs(baqarah, verses),
        )
        composeRule.setThemedContent {
            QuranReaderScreen(
                surahNumber = 2,
                initialAyahNumber = 10,
                onNavigateBack = {},
                viewModel = viewModel,
            )
        }
        composeRule.waitForIdle()
        assertThat(lastPosition().ayah).isEqualTo(10)

        list().performScrollToIndex(40) // banner + 39 verses: verse 40 at the top
        composeRule.waitForIdle()
        assertThat(lastPosition().ayah).isEqualTo(40)

        // The bookmark lands as a new copy of the surah's data.
        readerState.value = readerState.value.copy(
            surahWithAyahs = SurahWithAyahs(
                baqarah,
                verses.map { if (it.ayahNumber == 40) it.copy(isBookmarked = true) else it },
            ),
        )
        composeRule.waitForIdle()

        assertThat(lastPosition().ayah).isEqualTo(40)
    }

    // ---- #702 ----

    @Test
    fun `a recreation keeps the verse list where the reader left it`() {
        // Coming back from Tafseer or Settings, or rotating, rebuilds the reader. Was: the
        // page-view effect ran on that first composition as though Mushaf view had just been
        // left, and "restored" a list position that had never been saved — the top of the surah.
        readerState.value = QuranReaderUiState(
            isLoading = false,
            readingMode = ReadingMode.SURAH,
            surahWithAyahs = SurahWithAyahs(baqarah, verses),
        )
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            androidx.compose.material3.MaterialTheme {
                QuranReaderScreen(surahNumber = 2, onNavigateBack = {}, viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()
        list().performScrollToIndex(40) // banner + 39 verses: verse 40 at the top
        composeRule.waitForIdle()
        assertThat(lastPosition().ayah).isEqualTo(40)

        restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        assertThat(lastPosition().ayah).isEqualTo(40)
    }

    // ---- Q8 ----

    @Test
    fun `switching to the mushaf opens the page of the verse being read`() {
        readerState.value = QuranReaderUiState(
            isLoading = false,
            readingMode = ReadingMode.SURAH,
            surahWithAyahs = SurahWithAyahs(baqarah, verses),
        )
        composeRule.setThemedContent {
            QuranReaderScreen(surahNumber = 2, onNavigateBack = {}, viewModel = viewModel)
        }
        composeRule.waitForIdle()
        list().performScrollToIndex(41) // verse 41, page 2 + 41 / 5 = 10
        composeRule.waitForIdle()
        events.clear()

        composeRule.onNodeWithContentDescription(str(R.string.reader_mode)).performClick()
        composeRule.onNodeWithText(str(R.string.reader_mode_mushaf)).performClick()
        composeRule.waitForIdle()

        val pages = events.filterIsInstance<QuranEvent.LoadPage>().map { it.pageNumber }
        assertThat(pages).contains(10)
        assertThat(pages).doesNotContain(2)
    }

    // ---- Q3 ----

    @Test
    fun `the verse sheet's Repeat turns verse repeat on before playing`() {
        readerState.value = QuranReaderUiState(
            isLoading = false,
            readingMode = ReadingMode.SURAH,
            surahWithAyahs = SurahWithAyahs(baqarah, verses.take(3)),
        )
        composeRule.setThemedContent {
            QuranReaderScreen(surahNumber = 2, onNavigateBack = {}, viewModel = viewModel)
        }
        composeRule.onNodeWithText("verse 2").performClick()
        composeRule.onNodeWithContentDescription(str(R.string.more)).performClick()
        composeRule.onNodeWithText(str(R.string.ayah_action_repeat)).performClick()
        composeRule.waitForIdle()

        val repeat = events.filterIsInstance<QuranEvent.SetRecitationRepeat>().single()
        assertThat(repeat.repeat).isEqualTo(RecitationRepeat.Ayah(RecitationRepeat.DEFAULT_TIMES))
        val play = events.filterIsInstance<QuranEvent.PlayAyahAudio>().single()
        assertThat(play.ayahNumber).isEqualTo(2)
        assertThat(events.indexOf(repeat)).isLessThan(events.indexOf(play))
    }

    // ---- Q13 ----

    @Test
    fun `the khatam badge is read out as a sentence`() {
        readerState.value = QuranReaderUiState(
            isLoading = false,
            readingMode = ReadingMode.SURAH,
            surahWithAyahs = SurahWithAyahs(baqarah, verses.take(3)),
            activeKhatamId = 1L,
            khatamReadAyahIds = (1..811).toSet(), // 811 / 6236 = 13%
        )
        composeRule.setThemedContent {
            QuranReaderScreen(surahNumber = 2, onNavigateBack = {}, viewModel = viewModel)
        }

        composeRule.onNodeWithContentDescription(str(R.string.quran_khatam_progress_cd, 13))
            .assertExists()
    }
}
