package com.arshadshah.nimaz.presentation.screens.quran

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.AudioState
import com.arshadshah.nimaz.domain.model.Ayah
import com.arshadshah.nimaz.domain.model.RevelationType
import com.arshadshah.nimaz.domain.model.Surah
import com.arshadshah.nimaz.domain.model.SurahWithAyahs
import com.arshadshah.nimaz.presentation.screens.str
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranReaderEvent
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranReaderUiState
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranReaderViewModel
import com.arshadshah.nimaz.presentation.viewmodel.quran.ReaderGoToEvent
import com.arshadshah.nimaz.presentation.viewmodel.quran.ReadingMode
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The reader's position row in the verse list: it names the juz and page of the verse at the
 * top, its label opens Go to on that verse, and a new Mushaf page in the list is marked with
 * a divider rather than a badge on every verse.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h900dp")
class QuranReaderPositionRowTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val readerState = MutableStateFlow(QuranReaderUiState(isLoading = false))
    private val events = mutableListOf<QuranReaderEvent>()

    private val viewModel: QuranReaderViewModel = mockk(relaxed = true) {
        every { readerState } returns this@QuranReaderPositionRowTest.readerState
        every { audioState } returns MutableStateFlow(AudioState())
        every { onEvent(any()) } answers { events += firstArg<QuranReaderEvent>() }
    }

    private val fatiha = Surah(
        number = 1, nameArabic = "الفاتحة", nameEnglish = "The Opening", nameTransliteration = "Al-Fatiha",
        revelationType = RevelationType.MECCAN, ayahCount = 7, orderInMushaf = 1, startPage = 1,
    )

    // Verses 1–4 on page 1, 5–7 on page 2.
    private fun ayah(n: Int) = Ayah(
        id = n, surahNumber = 1, ayahNumber = n, textArabic = "آية $n", textSimple = "aya $n",
        juzNumber = 1, hizbNumber = 1, rubNumber = 0, pageNumber = if (n <= 4) 1 else 2,
        sajdaType = null, sajdaNumber = null, translation = "verse $n",
    )

    private fun render() {
        readerState.value = QuranReaderUiState(
            isLoading = false,
            readingMode = ReadingMode.SURAH,
            surahWithAyahs = SurahWithAyahs(fatiha, (1..7).map(::ayah)),
            surahs = listOf(fatiha),
        )
        composeRule.setThemedContent {
            QuranReaderScreen(surahNumber = 1, onNavigateBack = {}, viewModel = viewModel)
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `the row names the top verse's place and opens Go to on it`() {
        render()

        composeRule.onNodeWithText(str(R.string.juz_page_dot_format, 1, 1)).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(str(R.string.reader_position_go_to_cd, 1, 1))
            .assertIsDisplayed()
            .performClick()

        assertThat(events.filterIsInstance<ReaderGoToEvent.Open>().single().readingAyahId).isEqualTo(1)
    }

    @Test
    fun `there is no page before the first`() {
        render()

        composeRule.onNodeWithContentDescription(str(R.string.cd_previous_page)).assertIsNotEnabled()
    }

    @Test
    fun `a new page in the list is marked where it starts`() {
        render()

        composeRule.onNodeWithText(str(R.string.reader_page_divider, 2, 1).uppercase()).assertExists()
        composeRule.onNodeWithText(str(R.string.reader_page_divider, 1, 1).uppercase()).assertDoesNotExist()
    }
}
