package com.arshadshah.nimaz.presentation.viewmodel.content

import androidx.compose.ui.text.font.FontFamily
import com.arshadshah.nimaz.domain.model.Dua
import com.arshadshah.nimaz.domain.model.DuaCategory
import com.arshadshah.nimaz.presentation.theme.QuranArabicFont
import com.arshadshah.nimaz.presentation.viewmodel.UiError

data class DuaCollectionUiState(
    /** In the order the reader chose: A–Z by English name, or the curated display order. */
    val categories: List<DuaCategory> = emptyList(),
    val sortAlphabetical: Boolean = false,
    val isLoading: Boolean = true,
    /**
     * What to tell the user, as a string resource the screen resolves in their language —
     * never the exception's `message`, which once reached the screen as
     * `SQLiteException: no such table: duas`. The throwable goes to the crash report.
     */
    val error: UiError? = null
)

/** One category's duas, or one occasion's. [category] is null for an occasion. */
data class DuaListUiState(
    val category: DuaCategory? = null,
    val duas: List<Dua> = emptyList(),
    val isLoading: Boolean = true,
    val error: UiError? = null
)

data class DuaReaderUiState(
    val duas: List<Dua> = emptyList(),
    val initialIndex: Int = 0,
    val isLoading: Boolean = true,
    val error: UiError? = null,
    val favouriteIds: Set<String> = emptySet(),
    val showArabic: Boolean = true,
    val showTransliteration: Boolean = true,
    val showTranslation: Boolean = true,
    val fontSize: Float = 16f,
    val arabicFontSize: Float = 28f,
    val arabicFontId: String = QuranArabicFont.DEFAULT.id,
) {
    val arabicFontFamily: FontFamily get() = QuranArabicFont.fromId(arabicFontId).fontFamily

    fun isFavourite(dua: Dua): Boolean = dua.id in favouriteIds
}
