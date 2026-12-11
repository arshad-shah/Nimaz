package com.arshadshah.nimaz.presentation.viewmodel.content

import com.arshadshah.nimaz.domain.model.Dua
import com.arshadshah.nimaz.domain.model.DuaCategory
import com.arshadshah.nimaz.domain.repository.settings.DuaDisplaySettings
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

internal fun duaCategory(
    id: String,
    nameEnglish: String = id,
    displayOrder: Int = 0,
) = DuaCategory(
    id = id,
    nameArabic = "",
    nameEnglish = nameEnglish,
    description = null,
    iconName = null,
    displayOrder = displayOrder,
    duaCount = 1,
)

internal fun testDua(id: String, categoryId: String) = Dua(
    id = id,
    categoryId = categoryId,
    titleArabic = "",
    titleEnglish = id,
    textArabic = "",
    textTransliteration = null,
    textEnglish = "",
    reference = null,
    occasion = null,
    benefits = null,
    repeatCount = null,
    audioUrl = null,
    displayOrder = 0,
)

/** Reading preferences at their defaults, and the sort order from [sortAlphabetical]. */
internal fun duaSettings(sortAlphabetical: Flow<Boolean> = flowOf(false)): DuaDisplaySettings =
    mockk(relaxed = true) {
        every { duaCategoriesSortAlphabetical } returns sortAlphabetical
        every { duaArabicFont } returns flowOf("amiri")
        every { duaArabicFontSize } returns flowOf(28f)
        every { duaTranslationFontSize } returns flowOf(16f)
        every { duaShowArabic } returns flowOf(true)
        every { duaShowTransliteration } returns flowOf(true)
        every { duaShowTranslation } returns flowOf(true)
    }
