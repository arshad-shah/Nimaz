package com.arshadshah.nimaz.data.local.database.dao

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.data.local.database.NimazDatabase
import com.arshadshah.nimaz.data.local.database.entity.DuaCategoryEntity
import com.arshadshah.nimaz.data.local.database.entity.DuaEntity
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * `DuaDao.searchDuas` is the `LIKE` fallback for an install without the shipped search index.
 * `%` and `_` are `LIKE` wildcards, so unescaped, `100%` matched every dua holding `100` and a
 * lone `_` matched every dua there is (#821, following `HelpDaoTest` for #734).
 */
@RunWith(RobolectricTestRunner::class)
class DuaDaoSearchTest {

    private lateinit var db: NimazDatabase
    private lateinit var dao: DuaDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            NimazDatabase::class.java,
        ).allowMainThreadQueries().build()
        dao = db.duaDao()
    }

    @After
    fun tearDown() = db.close()

    private suspend fun seed(vararg duas: Pair<Int, String>) {
        dao.insertCategories(listOf(DuaCategoryEntity(1, "Daily", "يومي", "icon", 1, duas.size)))
        dao.insertDuas(
            duas.map { (id, title) ->
                DuaEntity(
                    id = id, categoryId = 1, titleEnglish = title, titleArabic = "دعاء",
                    textArabic = "اللهم", transliteration = "Allahumma", translation = "O Allah",
                    source = "Muslim", virtue = null, repeatCount = 1, audioFile = null,
                    displayOrder = id,
                )
            },
        )
    }

    private suspend fun search(query: String) = dao.searchDuas(query).first().map { it.id }

    @Test
    fun `a percent sign matches only a literal percent sign`() = runTest {
        seed(1 to "Recite it 100% of the time", 2 to "Recite it 100 times")

        assertWithMessage("'100%' must not match a dua that only contains '100'")
            .that(search("100%")).containsExactly(1)
        assertWithMessage("a lone '%' must not match every dua")
            .that(search("%")).containsExactly(1)
    }

    @Test
    fun `an underscore matches only a literal underscore`() = runTest {
        seed(1 to "morning_adhkar", 2 to "morning adhkar")

        assertWithMessage("'morning_adhkar' must not match 'morning adhkar'")
            .that(search("morning_adhkar")).containsExactly(1)
        assertWithMessage("a lone '_' must not match every dua")
            .that(search("_")).containsExactly(1)
    }

    @Test
    fun `a plain query still matches as a substring`() = runTest {
        seed(1 to "Dua for travelling", 2 to "Dua before sleep")

        assertWithMessage("plain substring").that(search("TRAVEL")).containsExactly(1)
    }
}
