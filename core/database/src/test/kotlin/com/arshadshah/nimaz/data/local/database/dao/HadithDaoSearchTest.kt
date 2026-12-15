package com.arshadshah.nimaz.data.local.database.dao

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.data.local.database.NimazDatabase
import com.arshadshah.nimaz.data.local.database.entity.HadithBookEntity
import com.arshadshah.nimaz.data.local.database.entity.HadithEntity
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * `HadithDao.searchHadiths` and `searchHadithsInBook` are the `LIKE` fallbacks for an install
 * without the shipped search index. Unescaped, `%` and `_` were wildcards there (#821, following
 * `HelpDaoTest` for #734).
 */
@RunWith(RobolectricTestRunner::class)
class HadithDaoSearchTest {

    private lateinit var db: NimazDatabase
    private lateinit var dao: HadithDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            NimazDatabase::class.java,
        ).allowMainThreadQueries().build()
        dao = db.hadithDao()
    }

    @After
    fun tearDown() = db.close()

    private suspend fun seed(vararg hadiths: Pair<Int, String>) {
        dao.insertBooks(listOf(HadithBookEntity(1, "Bukhari", "البخاري", "al-Bukhari", 2, "", "")))
        dao.insertHadiths(
            hadiths.map { (id, english) ->
                HadithEntity(
                    id = id, bookId = 1, chapterId = 1, numberInBook = id, numberInChapter = id,
                    textArabic = "حديث", textEnglish = english, narrator = "Abu Hurairah",
                    grade = "Sahih", reference = "Bukhari $id",
                )
            },
        )
    }

    private suspend fun search(query: String) = dao.searchHadiths(query).first().map { it.id }

    private suspend fun searchInBook(query: String) =
        dao.searchHadithsInBook(1, query).first().map { it.id }

    @Test
    fun `a percent sign matches only a literal percent sign`() = runTest {
        seed(1 to "Give 2.5% of 100% of your wealth", 2 to "Give 100 dirhams")

        assertWithMessage("'100%' must not match a hadith that only contains '100'")
            .that(search("100%")).containsExactly(1)
        assertWithMessage("a lone '%' must not match every hadith")
            .that(search("%")).containsExactly(1)
        assertWithMessage("in-book search: '100%'")
            .that(searchInBook("100%")).containsExactly(1)
    }

    @Test
    fun `an underscore matches only a literal underscore`() = runTest {
        seed(1 to "see chapter_one", 2 to "see chapter one")

        assertWithMessage("'chapter_one' must not match 'chapter one'")
            .that(search("chapter_one")).containsExactly(1)
        assertWithMessage("a lone '_' must not match every hadith")
            .that(search("_")).containsExactly(1)
        assertWithMessage("in-book search: lone '_'")
            .that(searchInBook("_")).containsExactly(1)
    }

    @Test
    fun `a plain query still matches as a substring`() = runTest {
        seed(1 to "Actions are by intentions", 2 to "Patience is light")

        assertWithMessage("plain").that(search("INTENTION")).containsExactly(1)
        assertWithMessage("plain, in book").that(searchInBook("patience")).containsExactly(2)
    }
}
