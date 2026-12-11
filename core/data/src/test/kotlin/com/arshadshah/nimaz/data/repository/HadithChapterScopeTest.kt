package com.arshadshah.nimaz.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.data.local.database.NimazDatabase
import com.arshadshah.nimaz.data.local.database.entity.HadithBookEntity
import com.arshadshah.nimaz.data.local.database.entity.HadithEntity
import com.arshadshah.nimaz.data.local.search.ContentSearchIndex
import com.arshadshah.nimaz.data.local.user.BookmarkDao
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * A chapter belongs to one book.
 *
 * There is no chapters table: a chapter is a `chapter_id` value, and the same values repeat
 * in every book — in the shipped data chapter 0 exists in Bukhari (311 hadiths), Muslim (344),
 * an-Nasai (82) and Ibn Majah (266). The chapter list was always grouped by book, but the
 * reader's query filtered on `chapter_id` alone, so opening Sahih Muslim's first chapter showed
 * "1 / 1003" — all four books' chapter 0 — starting with Bukhari 299 under a Muslim title.
 *
 * Run against a real Room database, not a mocked DAO, because the defect was the SQL.
 */
@RunWith(RobolectricTestRunner::class)
class HadithChapterScopeTest {

    private lateinit var db: NimazDatabase
    private lateinit var repository: HadithRepositoryImpl

    @Before
    fun setUp() = runTest {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            NimazDatabase::class.java
        ).allowMainThreadQueries().build()
        val searchIndex = mockk<ContentSearchIndex>(relaxed = true)
        coEvery { searchIndex.isAvailable() } returns false
        repository = HadithRepositoryImpl(db.hadithDao(), mockk<BookmarkDao>(relaxed = true), searchIndex)

        val dao = db.hadithDao()
        dao.insertBooks(listOf(book(1, "Sahih al-Bukhari"), book(2, "Sahih Muslim")))
        dao.insertHadiths(
            listOf(
                // Bukhari: three in chapter 0, one in chapter 1.
                hadith(id = 299, bookId = 1, chapterId = 0, number = 299, ref = "bukhari:299"),
                hadith(id = 300, bookId = 1, chapterId = 0, number = 300, ref = "bukhari:300"),
                hadith(id = 329, bookId = 1, chapterId = 0, number = 329, ref = "bukhari:329"),
                hadith(id = 400, bookId = 1, chapterId = 1, number = 400, ref = "bukhari:400"),
                // Muslim: two in chapter 0 — the same chapter_id as Bukhari's — and one in 1.
                hadith(id = 7717, bookId = 2, chapterId = 0, number = 128, ref = "muslim:128"),
                hadith(id = 7798, bookId = 2, chapterId = 0, number = 209, ref = "muslim:209"),
                hadith(id = 7800, bookId = 2, chapterId = 1, number = 211, ref = "muslim:211"),
            )
        )
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `opening a book's chapter returns only that book's hadiths`() = runTest {
        val muslimFirst = repository.getHadithsByChapter("2_0").first()

        assertThat(muslimFirst.map { it.reference }).containsExactly("muslim:128", "muslim:209")
            .inOrder()
        assertThat(muslimFirst.map { it.bookId }.toSet()).containsExactly("2")
    }

    @Test
    fun `the other book's chapter with the same id is its own`() = runTest {
        val bukhariFirst = repository.getHadithsByChapter("1_0").first()

        assertThat(bukhariFirst.map { it.reference })
            .containsExactly("bukhari:299", "bukhari:300", "bukhari:329").inOrder()
    }

    @Test
    fun `the reader shows as many hadiths as the chapter list says the chapter holds`() = runTest {
        for (bookId in listOf("1", "2")) {
            for (chapter in repository.getChaptersByBook(bookId).first()) {
                assertThat(repository.getHadithsByChapter(chapter.id).first().size)
                    .isEqualTo(chapter.hadithCount)
            }
        }
    }

    @Test
    fun `a chapter id without its book opens nothing rather than every book's chapter`() =
        runTest {
            // A bare chapter id names a chapter in all six books at once. There is no right
            // answer to read, so none is read.
            assertThat(repository.getHadithsByChapter("0").first()).isEmpty()
        }

    @Test
    fun `the chapter list and the reader number a chapter the same way`() = runTest {
        val listed = repository.getChaptersByBook("2").first().associateBy { it.id }

        for (id in listOf("2_0", "2_1")) {
            val opened = repository.getChapterById(id)!!
            assertThat(opened.chapterNumber).isEqualTo(listed.getValue(id).chapterNumber)
            assertThat(opened.nameEnglish).isEqualTo(listed.getValue(id).nameEnglish)
            assertThat(opened.bookId).isEqualTo("2")
        }
        // Stored 0-based, shown 1-based: chapter_id 0 is the first chapter.
        assertThat(listed.getValue("2_0").chapterNumber).isEqualTo(1)
        assertThat(listed.getValue("2_1").chapterNumber).isEqualTo(2)
    }

    @Test
    fun `a search result names its chapter the way the chapter list does`() = runTest {
        val result = repository.searchHadiths("muslim 128").first().single()

        assertThat(result.chapterName).isEqualTo("Chapter 1")
    }

    private fun book(id: Int, name: String) = HadithBookEntity(
        id = id,
        nameEnglish = name,
        nameArabic = name,
        author = "",
        hadithCount = 0,
        description = "",
        icon = "",
    )

    private fun hadith(id: Int, bookId: Int, chapterId: Int, number: Int, ref: String) =
        HadithEntity(
            id = id,
            bookId = bookId,
            chapterId = chapterId,
            numberInBook = number,
            numberInChapter = 0,
            textArabic = "",
            textEnglish = ref.replace(':', ' '),
            narrator = "",
            grade = "sahih",
            reference = ref,
        )
}
