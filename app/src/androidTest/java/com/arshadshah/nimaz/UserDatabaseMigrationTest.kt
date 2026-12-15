package com.arshadshah.nimaz

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.arshadshah.nimaz.data.local.user.NimazUserDatabase
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The user database's migrations: v1 -> v2 adds `zakat_history.currency` (C3); v2 -> v3 adds the
 * Qur'an reading log (`quran_read_ayahs`, `quran_reading_days`) and must leave every existing row
 * where it was.
 *
 * Unlike the content database, this one is the only copy of the user's data, so a migration
 * that drops or garbles a row cannot be fixed by shipping another release. The auto-migration
 * is one `ADD COLUMN` with a default; this pins that every existing calculation survives it,
 * untouched, with an empty currency the history then reads in the user's current one.
 */
@RunWith(AndroidJUnit4::class)
class UserDatabaseMigrationTest {

    private val dbName = "user-migration-test"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        NimazUserDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    @Test
    fun migrate1To2_keepsEveryZakatRowAndAddsAnEmptyCurrency() {
        helper.createDatabase(dbName, 1).use { db ->
            db.execSQL(
                "INSERT INTO zakat_history (id, calculatedAt, totalAssets, totalLiabilities, " +
                    "netWorth, zakatDue, nisabType, nisabValue, isPaid, paidAt, notes, updatedAt) " +
                    "VALUES (7, 1700000000000, 20000.0, 2000.0, 18000.0, 450.0, 'SILVER', 612.0, " +
                    "1, 1700000100000, 'paid at the mosque', 1700000100000)"
            )
        }

        val db = helper.runMigrationsAndValidate(dbName, 2, true)

        db.query(
            "SELECT id, zakatDue, nisabType, isPaid, notes, currency FROM zakat_history"
        ).use { cursor ->
            assertThat(cursor.count).isEqualTo(1)
            cursor.moveToFirst()
            assertThat(cursor.getLong(0)).isEqualTo(7L)
            assertThat(cursor.getDouble(1)).isEqualTo(450.0)
            assertThat(cursor.getString(2)).isEqualTo("SILVER")
            assertThat(cursor.getInt(3)).isEqualTo(1)
            assertThat(cursor.getString(4)).isEqualTo("paid at the mosque")
            assertThat(cursor.getString(5)).isEmpty()
        }
        db.close()
    }

    @Test
    fun migrate2To3_addsTheEmptyReadingLogAndKeepsExistingRows() {
        helper.createDatabase(dbName, 2).use { db ->
            db.execSQL(
                "INSERT INTO reading_progress (id, lastReadSurah, lastReadAyah, lastReadPage, " +
                    "lastReadJuz, totalAyahsRead, currentKhatmaCount, updatedAt) " +
                    "VALUES (1, 18, 10, 294, 15, 0, 0, 1700000000000)"
            )
        }

        val db = helper.runMigrationsAndValidate(dbName, 3, true)

        db.query("SELECT lastReadSurah, lastReadAyah FROM reading_progress").use { cursor ->
            assertThat(cursor.count).isEqualTo(1)
            cursor.moveToFirst()
            assertThat(cursor.getInt(0)).isEqualTo(18)
            assertThat(cursor.getInt(1)).isEqualTo(10)
        }
        db.query("SELECT COUNT(*) FROM quran_read_ayahs").use { cursor ->
            cursor.moveToFirst()
            assertThat(cursor.getInt(0)).isEqualTo(0)
        }
        db.execSQL(
            "INSERT INTO quran_reading_days (date, seconds, updated_at) VALUES (1, 60, 1)"
        )
        db.close()
    }
}
