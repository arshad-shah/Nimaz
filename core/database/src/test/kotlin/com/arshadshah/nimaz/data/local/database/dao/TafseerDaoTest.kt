package com.arshadshah.nimaz.data.local.database.dao

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.data.local.database.NimazDatabase
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * `getTafseerForAyah` matches a block by **containment** (`ayah_start <= n <= ayah_end`), not
 * equality, and returns one row — so the edges of a block and two blocks that share an ayah are
 * the cases that can go wrong (#734).
 *
 * `TafseerDao` has no insert any more (the content arrives as the artifact), so rows go in as SQL.
 */
@RunWith(RobolectricTestRunner::class)
class TafseerDaoTest {

    private lateinit var db: NimazDatabase
    private lateinit var dao: TafseerDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            NimazDatabase::class.java,
        ).allowMainThreadQueries().build()
        dao = db.tafseerDao()
    }

    @After
    fun tearDown() = db.close()

    private fun block(id: Long, surah: Int, start: Int, end: Int, text: String, tafseer: String = IBN_KATHIR) {
        db.openHelper.writableDatabase.execSQL(
            "INSERT INTO tafseer_blocks (id, tafseer_id, surah_number, ayah_start, ayah_end, text) " +
                "VALUES (?, ?, ?, ?, ?, ?)",
            arrayOf<Any>(id, tafseer, surah, start, end, text),
        )
    }

    @Test
    fun `the first and last ayah of a block both resolve to it`() = runTest {
        block(1, surah = 2, start = 1, end = 5, text = "2:1-5")
        block(2, surah = 2, start = 6, end = 7, text = "2:6-7")

        assertThat(dao.getTafseerForAyah(2, 1, IBN_KATHIR)?.text).isEqualTo("2:1-5")
        assertThat(dao.getTafseerForAyah(2, 3, IBN_KATHIR)?.text).isEqualTo("2:1-5")
        assertThat(dao.getTafseerForAyah(2, 5, IBN_KATHIR)?.text).isEqualTo("2:1-5")
        assertThat(dao.getTafseerForAyah(2, 6, IBN_KATHIR)?.text).isEqualTo("2:6-7")
        assertThat(dao.getTafseerForAyah(2, 7, IBN_KATHIR)?.text).isEqualTo("2:6-7")
    }

    @Test
    fun `an ayah outside every block, or in another surah or tafseer, resolves to nothing`() = runTest {
        block(1, surah = 2, start = 3, end = 5, text = "2:3-5")

        assertThat(dao.getTafseerForAyah(2, 2, IBN_KATHIR)).isNull()
        assertThat(dao.getTafseerForAyah(2, 6, IBN_KATHIR)).isNull()
        assertThat(dao.getTafseerForAyah(3, 4, IBN_KATHIR)).isNull()
        assertThat(dao.getTafseerForAyah(2, 4, MAARIF)).isNull()
    }

    @Test
    fun `a single-ayah block resolves only for that ayah`() = runTest {
        block(1, surah = 1, start = 4, end = 4, text = "1:4")

        assertThat(dao.getTafseerForAyah(1, 4, IBN_KATHIR)?.text).isEqualTo("1:4")
        assertThat(dao.getTafseerForAyah(1, 3, IBN_KATHIR)).isNull()
        assertThat(dao.getTafseerForAyah(1, 5, IBN_KATHIR)).isNull()
    }

    /**
     * Blocks 1-5 and 5-7 both contain ayah 5. The shipped artifact has no such overlap today, but
     * nothing in the schema forbids one, and without an `ORDER BY` the answer was whichever row
     * SQLite's index scan reached first. The rule now: the block that **starts** nearest the ayah
     * wins — the one whose commentary opens with it — and on a tie, the lower id.
     */
    @Test
    fun `when blocks overlap, the block that starts nearest the ayah wins`() = runTest {
        block(1, surah = 2, start = 1, end = 5, text = "2:1-5")
        block(2, surah = 2, start = 5, end = 7, text = "2:5-7")

        assertWithMessage("ayah 5 is in both 1-5 and 5-7")
            .that(dao.getTafseerForAyah(2, 5, IBN_KATHIR)?.text).isEqualTo("2:5-7")
        assertThat(dao.getTafseerForAyah(2, 4, IBN_KATHIR)?.text).isEqualTo("2:1-5")
        assertThat(dao.getTafseerForAyah(2, 6, IBN_KATHIR)?.text).isEqualTo("2:5-7")
    }

    @Test
    fun `a block nested inside a wider one wins for the ayahs it covers`() = runTest {
        block(1, surah = 2, start = 1, end = 10, text = "2:1-10")
        block(2, surah = 2, start = 4, end = 6, text = "2:4-6")

        assertThat(dao.getTafseerForAyah(2, 3, IBN_KATHIR)?.text).isEqualTo("2:1-10")
        assertThat(dao.getTafseerForAyah(2, 4, IBN_KATHIR)?.text).isEqualTo("2:4-6")
        assertThat(dao.getTafseerForAyah(2, 6, IBN_KATHIR)?.text).isEqualTo("2:4-6")
    }

    @Test
    fun `two blocks with the same start resolve to the lower id, every time`() = runTest {
        block(7, surah = 2, start = 5, end = 9, text = "second")
        block(3, surah = 2, start = 5, end = 6, text = "first")

        assertThat(dao.getTafseerForAyah(2, 5, IBN_KATHIR)?.text).isEqualTo("first")
    }

    private companion object {
        const val IBN_KATHIR = "ibn_kathir_en"
        const val MAARIF = "maariful_quran_en"
    }
}
