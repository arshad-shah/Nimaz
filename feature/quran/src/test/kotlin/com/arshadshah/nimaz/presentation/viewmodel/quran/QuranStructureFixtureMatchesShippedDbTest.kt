package com.arshadshah.nimaz.presentation.viewmodel.quran

import android.database.sqlite.SQLiteDatabase
import com.arshadshah.nimaz.domain.model.QuranStructureFixture
import com.google.common.truth.Truth.assertThat
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * Keeps [QuranStructureFixture] honest: when the shipped content database is on this machine
 * (fetched by `fetchNimazData` into the Gradle cache), its figures are re-read and compared with
 * the fixture the full-Qur'an tests run on.
 *
 * Skipped where the database has not been fetched — it needs a credential for the private
 * content repository — which is why the fixture exists at all.
 */
@RunWith(RobolectricTestRunner::class)
class QuranStructureFixtureMatchesShippedDbTest {

    /** The database `data.lock.json` pins, wherever `fetchNimazData` left it. */
    private fun shippedDb(): File? {
        val lock = File("../../data.lock.json").takeIf { it.exists() } ?: return null
        val text = lock.readText()
        val sha = Regex("\"sha256\"\\s*:\\s*\"([0-9a-f]{64})\"").find(text)?.groupValues?.get(1)
        val file = Regex("\"file\"\\s*:\\s*\"([^\"]+)\"").find(text)?.groupValues?.get(1)
        val gradleHome = System.getenv("GRADLE_USER_HOME")?.let(::File)
            ?: File(System.getProperty("user.home"), ".gradle")
        return listOfNotNull(
            if (sha != null && file != null) File(gradleHome, "caches/nimaz-data/$sha/$file") else null,
            File("../../app/build/generated/nimazData/assets/database/nimaz_prepopulated.db"),
        ).firstOrNull { it.exists() }
    }

    private fun SQLiteDatabase.rows(sql: String): List<List<Int>> =
        rawQuery(sql, null).use { c ->
            buildList {
                while (c.moveToNext()) add((0 until c.columnCount).map { c.getInt(it) })
            }
        }

    @Test
    fun `the fixture is what the shipped database says`() {
        val db = shippedDb()
        assumeTrue("shipped content database not fetched on this machine", db != null)
        SQLiteDatabase.openDatabase(db!!.path, null, SQLiteDatabase.OPEN_READONLY).use { sql ->
            assertThat(sql.rows("SELECT number, verses_count FROM surahs ORDER BY number"))
                .isEqualTo(QuranStructureFixture.surahs.map { listOf(it.number, it.ayahCount) })
            assertThat(
                sql.rows(
                    "SELECT page, MIN(id), MAX(id), COUNT(id) FROM ayahs GROUP BY page ORDER BY page"
                )
            ).isEqualTo(
                QuranStructureFixture.pageRanges
                    .map { listOf(it.page, it.minAyahId, it.maxAyahId, it.ayahCount) }
            )
            assertThat(
                sql.rows(
                    "SELECT surah_id, MIN(page), MAX(page), MIN(juz), MAX(juz) FROM ayahs " +
                        "GROUP BY surah_id ORDER BY surah_id"
                )
            ).isEqualTo(
                QuranStructureFixture.expectedSurahSpans.map {
                    listOf(it.surahNumber, it.pages.first, it.pages.last, it.juz.first, it.juz.last)
                }
            )
            assertThat(
                sql.rows(
                    "SELECT a.juz, a.surah_id, a.number_in_surah FROM ayahs a " +
                        "WHERE a.id = (SELECT MIN(id) FROM ayahs b WHERE b.juz = a.juz) ORDER BY a.juz"
                )
            ).isEqualTo(
                QuranStructureFixture.expectedJuzStarts
                    .map { listOf(it.juz, it.surahNumber, it.ayahNumber) }
            )
            assertThat(sql.rows("SELECT number, start_ayah_id, end_ayah_id FROM juzs ORDER BY number"))
                .isEqualTo(
                    QuranStructureFixture.juzRows.map { listOf(it.juz, it.startAyahId, it.endAyahId) }
                )
            QuranStructureFixture.juzRows.forEach { row ->
                val text = sql.rawQuery(
                    "SELECT text FROM mushaf_ayah_texts WHERE text_source = 'UTHMANI' AND ayah_id = ?",
                    arrayOf(row.namingAyahId.toString()),
                ).use { c -> c.moveToFirst(); c.getString(0) }
                assertThat(text.split(Regex("\\s+")).take(4).joinToString(" "))
                    .isEqualTo(row.namingAyahOpening)
            }
            assertThat(sql.rows("SELECT surah_id, ruku_count FROM surah_structure ORDER BY surah_id"))
                .isEqualTo(QuranStructureFixture.rukuCounts.toSortedMap().map { listOf(it.key, it.value) })
            assertThat(
                sql.rows(
                    "SELECT DISTINCT a.surah_id FROM sajdas s JOIN ayahs a ON a.id = s.ayah_id " +
                        "ORDER BY a.surah_id"
                ).map { it.single() }
            ).isEqualTo(QuranStructureFixture.sajdahSurahs.sorted())
        }
    }
}
