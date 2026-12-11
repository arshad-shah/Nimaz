package com.arshadshah.nimaz.presentation.viewmodel.content

import com.arshadshah.nimaz.domain.model.Hadith
import com.arshadshah.nimaz.domain.model.HadithBook
import com.arshadshah.nimaz.domain.model.HadithChapter
import com.arshadshah.nimaz.domain.model.HadithGrade
import com.arshadshah.nimaz.domain.repository.settings.HadithDisplaySettings
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf

internal val bukhariBook = HadithBook(
    id = "bukhari",
    nameArabic = "صحيح البخاري",
    nameEnglish = "Sahih al-Bukhari",
    authorName = "Imam al-Bukhari",
    authorArabic = "البخاري",
    totalHadiths = 7563,
    totalChapters = 97,
    description = null,
    displayOrder = 1,
)

internal val revelationChapter = HadithChapter(
    id = "bukhari_1",
    bookId = "bukhari",
    chapterNumber = 1,
    nameArabic = "بدء الوحي",
    nameEnglish = "Revelation",
    hadithCount = 7,
    hadithStartNumber = 1,
    hadithEndNumber = 7,
)

internal fun testHadith(
    id: String,
    number: Int,
    numberInBook: Int = number,
    bookId: String = "bukhari",
    chapterId: String = "1",
) = Hadith(
    id = id,
    bookId = bookId,
    chapterId = chapterId,
    hadithNumber = number,
    hadithNumberInBook = numberInBook,
    textArabic = "نص",
    textEnglish = "Text $number",
    narratorChain = null,
    narratorName = null,
    grade = HadithGrade.SAHIH,
    gradeArabic = null,
    reference = null,
)

/** Reading preferences at their defaults. */
internal fun hadithSettings(): HadithDisplaySettings = mockk(relaxed = true) {
    every { hadithArabicFont } returns flowOf("amiri")
    every { hadithArabicFontSize } returns flowOf(24f)
    every { hadithTranslationFontSize } returns flowOf(16f)
    every { hadithShowArabic } returns flowOf(true)
    every { hadithShowTranslation } returns flowOf(true)
    every { hadithShowGrade } returns flowOf(true)
    every { hadithShowChain } returns flowOf(false)
}
