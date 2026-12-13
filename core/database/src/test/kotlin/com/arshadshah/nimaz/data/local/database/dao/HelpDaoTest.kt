package com.arshadshah.nimaz.data.local.database.dao

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.data.local.database.NimazDatabase
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * `HelpDao.searchStrings` is a `LIKE` substring match over what the person typed. In `LIKE`,
 * `%` and `_` are wildcards, so unescaped, a search for `100%` matched every string holding
 * `100` and `a_b` matched `axb` (#734). The search must treat them — and the escape character
 * itself — as the literal characters they are.
 */
@RunWith(RobolectricTestRunner::class)
class HelpDaoTest {

    private lateinit var db: NimazDatabase
    private lateinit var dao: HelpDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            NimazDatabase::class.java,
        ).allowMainThreadQueries().build()
        dao = db.helpDao()
    }

    @After
    fun tearDown() = db.close()

    private fun string(ownerId: String, value: String, lang: String = "en") {
        db.openHelper.writableDatabase.execSQL(
            "INSERT INTO help_string (owner_type, owner_id, field_key, lang_code, value) " +
                "VALUES ('ITEM', ?, 'question', ?, ?)",
            arrayOf<Any>(ownerId, lang, value),
        )
    }

    private suspend fun search(query: String, lang: String = "en") =
        dao.searchStrings(lang, query).first().map { it.ownerId }

    @Test
    fun `a plain query matches as a substring, in the requested language only`() = runTest {
        string("a", "How do I set prayer times?")
        string("b", "Where is the Qibla?")
        string("c", "Comment régler les heures de prière ?", lang = "fr")

        assertThat(search("prayer")).containsExactly("a")
        assertThat(search("PRAYER")).containsExactly("a") // LIKE is case-insensitive for ASCII
        assertThat(search("prière", lang = "fr")).containsExactly("c")
    }

    @Test
    fun `a percent sign matches only a literal percent sign`() = runTest {
        string("pct", "Zakat is 2.5% of 100% of eligible wealth")
        string("plain", "Recite it 100 times")

        assertWithMessage("'100%' must not match a string that only contains '100'")
            .that(search("100%")).containsExactly("pct")
        assertWithMessage("a lone '%' must not match everything")
            .that(search("%")).containsExactly("pct")
    }

    @Test
    fun `an underscore matches only a literal underscore`() = runTest {
        string("underscore", "Set the key to tasbih_count")
        string("other", "Open the tasbih count screen")

        assertWithMessage("'tasbih_count' must not match 'tasbih count'")
            .that(search("tasbih_count")).containsExactly("underscore")
        assertWithMessage("a lone '_' must not match every non-empty string")
            .that(search("_")).containsExactly("underscore")
    }

    @Test
    fun `a backslash in the query is literal too`() = runTest {
        string("slash", """Path is C:\nimaz""")
        string("noslash", "Path is C:nimaz")

        assertThat(search("""C:\n""")).containsExactly("slash")
        assertThat(search("""\%""")).isEmpty()
    }
}
