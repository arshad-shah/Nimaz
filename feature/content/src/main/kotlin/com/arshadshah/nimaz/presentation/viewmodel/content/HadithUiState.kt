package com.arshadshah.nimaz.presentation.viewmodel.content

import androidx.compose.ui.text.font.FontFamily
import com.arshadshah.nimaz.domain.model.Hadith
import com.arshadshah.nimaz.domain.model.HadithBook
import com.arshadshah.nimaz.domain.model.HadithChapter
import com.arshadshah.nimaz.presentation.theme.QuranArabicFont
import com.arshadshah.nimaz.presentation.viewmodel.UiError

data class HadithCollectionUiState(
    val books: List<HadithBook> = emptyList(),
    val hadithOfTheDay: Hadith? = null,
    val bookmarkCount: Int = 0,
    val isLoading: Boolean = true,
    val error: UiError? = null
)

data class HadithChaptersUiState(
    val book: HadithBook? = null,
    val chapters: List<HadithChapter> = emptyList(),
    val isLoading: Boolean = true,
    val error: UiError? = null
)

data class HadithReaderUiState(
    /**
     * The collection the open chapter belongs to — what names the reader. Null while loading and
     * when browsing a grade, which spans collections.
     */
    val book: HadithBook? = null,
    val chapter: HadithChapter? = null,
    val hadiths: List<Hadith> = emptyList(),
    val currentHadithIndex: Int = 0,
    val isLoading: Boolean = true,
    val error: UiError? = null,
    val bookmarkedIds: Set<String> = emptySet(),
    val showArabic: Boolean = true,
    val showTranslation: Boolean = true,
    val showGrade: Boolean = true,
    val showChain: Boolean = true,
    val fontSize: Float = 16f,
    val arabicFontSize: Float = 24f,
    val arabicFontId: String = QuranArabicFont.DEFAULT.id,
) {
    val arabicFontFamily: FontFamily get() = QuranArabicFont.fromId(arabicFontId).fontFamily

    fun isBookmarked(hadith: Hadith): Boolean = hadith.id in bookmarkedIds
}
