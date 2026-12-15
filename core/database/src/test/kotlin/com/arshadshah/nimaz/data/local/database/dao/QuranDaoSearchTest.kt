package com.arshadshah.nimaz.data.local.database.dao

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.data.local.database.NimazDatabase
import com.arshadshah.nimaz.data.local.database.entity.SurahEntity
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The three `LIKE` searches in `QuranDao` — surah names, verse text and translation text — are
 * the fallbacks for an install without the shipped search index. Unescaped, `%` and `_` were
 * wildcards there (#821, following `HelpDaoTest` for #734).
 */
@RunWith(RobolectricTestRunner::class)
class QuranDaoSearchTest {

    private lateinit var db: NimazDatabase
    private lateinit var dao: QuranDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            NimazDatabase::class.java,
        ).allowMainThreadQueries().build()
        dao = db.quranDao()
    }

    @After
    fun tearDown() = db.close()

    private suspend fun surahs(vararg names: Pair<Int, String>) = dao.insertSurahs(
        names.map { (id, english) ->
            SurahEntity(
                id = id, number = id, nameArabic = "سورة", nameEnglish = english,
                nameTransliteration = "Surah $id", revelationType = "meccan", versesCount = 1,
                orderRevealed = id, startPage = id,
            )
        },
    )

    /** One verse per entry, in surah 1, carrying [text] as its simple script and translation. */
    private suspend fun verses(vararg texts: Pair<Int, String>) {
        surahs(1 to "The Opening")
        val w = db.openHelper.writableDatabase
        texts.forEach { (id, text) ->
            w.execSQL(
                "INSERT INTO ayahs (id, surah_id, number_in_surah, number_global, juz, hizb, " +
                    "page, transliteration, text_tajweed, ruku_number, ruku_end_ayah_id, " +
                    "rub_number, rub_start_ayah_id) VALUES ($id, 1, $id, $id, 1, 1, 1, " +
                    "NULL, NULL, NULL, NULL, NULL, NULL)",
            )
            w.execSQL(
                "INSERT INTO mushaf_ayah_texts (ayah_id, text_source, text) VALUES (?, 'SIMPLE', ?)",
                arrayOf<Any>(id, text),
            )
            w.execSQL(
                "INSERT INTO translations (ayah_id, text, translator_id) VALUES (?, ?, 'en')",
                arrayOf<Any>(id, text),
            )
        }
    }

    private suspend fun surahSearch(q: String) = dao.searchSurahs(q).first().map { it.id }
    private suspend fun ayahSearch(q: String) = dao.searchAyahsWithText(q).first().map { it.ayah.id }
    private suspend fun translationSearch(q: String) =
        dao.searchTranslations(q, "en").first().map { it.ayahId }

    @Test
    fun `surah search treats percent and underscore literally`() = runTest {
        surahs(1 to "Al_Fatiha 100%", 2 to "Al Fatiha 100")

        assertWithMessage("'100%'").that(surahSearch("100%")).containsExactly(1)
        assertWithMessage("lone '%'").that(surahSearch("%")).containsExactly(1)
        assertWithMessage("'Al_Fatiha'").that(surahSearch("Al_Fatiha")).containsExactly(1)
        assertWithMessage("lone '_'").that(surahSearch("_")).containsExactly(1)
        assertWithMessage("plain").that(surahSearch("fatiha")).containsExactly(1, 2)
    }

    @Test
    fun `verse text search treats percent and underscore literally`() = runTest {
        verses(1 to "rahma_100%", 2 to "rahma 100")

        assertWithMessage("'100%'").that(ayahSearch("100%")).containsExactly(1)
        assertWithMessage("lone '%'").that(ayahSearch("%")).containsExactly(1)
        assertWithMessage("'rahma_100'").that(ayahSearch("rahma_100")).containsExactly(1)
        assertWithMessage("lone '_'").that(ayahSearch("_")).containsExactly(1)
        assertWithMessage("plain").that(ayahSearch("rahma")).containsExactly(1, 2)
    }

    @Test
    fun `translation search treats percent and underscore literally`() = runTest {
        verses(1 to "mercy_100%", 2 to "mercy 100")

        assertWithMessage("'100%'").that(translationSearch("100%")).containsExactly(1)
        assertWithMessage("lone '%'").that(translationSearch("%")).containsExactly(1)
        assertWithMessage("'mercy_100'").that(translationSearch("mercy_100")).containsExactly(1)
        assertWithMessage("lone '_'").that(translationSearch("_")).containsExactly(1)
        assertWithMessage("plain").that(translationSearch("MERCY")).containsExactly(1, 2)
    }
}
