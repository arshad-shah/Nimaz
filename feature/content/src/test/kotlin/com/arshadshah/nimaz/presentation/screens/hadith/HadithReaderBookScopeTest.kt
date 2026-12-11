package com.arshadshah.nimaz.presentation.screens.hadith

import androidx.compose.ui.test.onNodeWithText
import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.domain.model.Hadith
import com.arshadshah.nimaz.domain.model.HadithBook
import com.arshadshah.nimaz.domain.model.HadithChapter
import com.arshadshah.nimaz.domain.model.HadithGrade
import com.arshadshah.nimaz.domain.repository.HadithRepository
import com.arshadshah.nimaz.domain.repository.settings.HadithDisplaySettings
import com.arshadshah.nimaz.domain.usecase.buildHadithUseCases
import com.arshadshah.nimaz.presentation.viewmodel.content.HadithReaderTarget
import com.arshadshah.nimaz.presentation.viewmodel.content.HadithReaderViewModel
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The title, the reference chip and the count all name the book whose chapter was opened.
 *
 * On device, "Sahih Muslim · Chapter 1" read "1 / 1003" and showed Bukhari 299: the title came
 * from the chapter's book while the hadiths came from every book's chapter 0. The query is fixed
 * and tested in `:core:data` (`HadithChapterScopeTest`, and against the shipped database in
 * `HadithChaptersMatchShippedDbTest`); this drives the real [HadithReaderViewModel] and screen over a
 * repository of the same shape — chapter 0 in two books, Bukhari's holding 311 as it does in the
 * shipped data — and checks that everything on screen agrees about which book it is.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h900dp")
class HadithReaderBookScopeTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val repository = TwoBookHadithRepository(
        books = listOf(
            HadithBookFixture("1", "Sahih al-Bukhari", "bukhari", firstNumber = 299, count = 311),
            HadithBookFixture("2", "Sahih Muslim", "muslim", firstNumber = 128, count = 344),
        )
    )

    private fun viewModel() = HadithReaderViewModel(
        buildHadithUseCases(repository),
        mockk<HadithDisplaySettings>(relaxed = true) {
            every { hadithArabicFont } returns flowOf("amiri")
            every { hadithArabicFontSize } returns flowOf(28f)
            every { hadithTranslationFontSize } returns flowOf(16f)
            every { hadithShowArabic } returns flowOf(true)
            every { hadithShowTranslation } returns flowOf(true)
            every { hadithShowGrade } returns flowOf(true)
            every { hadithShowChain } returns flowOf(false)
        },
        RecordingTelemetry(),
    )

    private fun open(chapterId: String): HadithReaderViewModel {
        val vm = viewModel()
        composeRule.setThemedContent {
            HadithReaderScreen(
                target = HadithReaderTarget.Chapter(chapterId),
                onNavigateBack = {},
                viewModel = vm,
            )
        }
        composeRule.waitForIdle()
        return vm
    }

    @Test
    fun `Bukhari's first chapter is titled, cited and counted as Bukhari`() {
        val vm = open(chapterId = "1_0")

        composeRule.onNodeWithText("Sahih al-Bukhari").assertExists()
        composeRule.onNodeWithText("Bukhari 299").assertExists()
        composeRule.onNodeWithText("1 / 311").assertExists()
        assertThat(vm.state.value.hadiths.map { it.bookId }.toSet()).containsExactly("1")
    }

    @Test
    fun `Muslim's first chapter is titled, cited and counted as Muslim`() {
        val vm = open(chapterId = "2_0")

        composeRule.onNodeWithText("Sahih Muslim").assertExists()
        composeRule.onNodeWithText("Muslim 128").assertExists()
        composeRule.onNodeWithText("1 / 344").assertExists()
        composeRule.onNodeWithText("Bukhari 299").assertDoesNotExist()
        assertThat(vm.state.value.book?.id).isEqualTo("2")
        assertThat(vm.state.value.hadiths.map { it.bookId }.toSet()).containsExactly("2")
    }

    @Test
    fun `the subtitle numbers chapter 0 as the chapter list does`() {
        open(chapterId = "2_0")

        // The chapter list shows chapter_id 0 as its first chapter; so does the reader.
        composeRule.onNodeWithText("Chapter 1").assertExists()
    }
}

internal data class HadithBookFixture(
    val id: String,
    val name: String,
    val key: String,
    val firstNumber: Int,
    val count: Int,
)

/**
 * A repository with the shipped data's shape: every book has a chapter whose stored id is 0,
 * addressed by the composite `"{bookId}_{chapterId}"` key the chapter list hands out.
 */
internal class TwoBookHadithRepository(
    private val books: List<HadithBookFixture>,
) : HadithRepository by mockk(relaxed = true) {

    private val rows: List<Hadith> = books.flatMap { book ->
        (0 until book.count).map { n ->
            val number = book.firstNumber + n
            Hadith(
                id = "${book.id}-$number",
                bookId = book.id,
                chapterId = "0",
                hadithNumber = n + 1,
                hadithNumberInBook = number,
                textArabic = "حدثنا",
                textEnglish = "Narrated in ${book.name}, number $number.",
                narratorChain = null,
                narratorName = null,
                grade = HadithGrade.SAHIH,
                gradeArabic = null,
                reference = "${book.key}:$number",
            )
        }
    }

    private fun HadithBookFixture.toDomain() = HadithBook(
        id = id,
        nameArabic = name,
        nameEnglish = name,
        authorName = "",
        authorArabic = "",
        totalHadiths = count,
        totalChapters = 1,
        description = null,
        displayOrder = id.toInt(),
    )

    override suspend fun getBookById(bookId: String): HadithBook? =
        books.firstOrNull { it.id == bookId }?.toDomain()

    override suspend fun getChapterById(chapterId: String): HadithChapter? {
        val (bookId, raw) = chapterId.split("_").takeIf { it.size == 2 } ?: return null
        val number = (raw.toIntOrNull() ?: return null) + 1
        return HadithChapter(
            id = chapterId,
            bookId = bookId,
            chapterNumber = number,
            nameArabic = "الباب $number",
            nameEnglish = "Chapter $number",
            hadithCount = 0,
            hadithStartNumber = 0,
            hadithEndNumber = 0,
        )
    }

    override fun getHadithsByChapter(chapterId: String): Flow<List<Hadith>> {
        val (bookId, raw) = chapterId.split("_").takeIf { it.size == 2 } ?: return flowOf(emptyList())
        return flowOf(rows.filter { it.bookId == bookId && it.chapterId == raw })
    }

    override fun isHadithBookmarked(hadithId: String): Flow<Boolean> = flowOf(false)
    override fun getAllBooks(): Flow<List<HadithBook>> = flowOf(books.map { it.toDomain() })
    override fun getAllBookmarks() = flowOf(emptyList<com.arshadshah.nimaz.domain.model.HadithBookmark>())
}
