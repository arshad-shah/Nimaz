package com.arshadshah.nimaz.data.sync

import com.arshadshah.nimaz.core.datastore.PreferencesDataStore
import com.arshadshah.nimaz.data.local.database.dao.KhatamDao
import com.arshadshah.nimaz.data.local.database.dao.PrayerDao
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * Each import step writes inside **one** transaction on the user database.
 *
 * The importer's KDoc promised "full import in one transaction" while it injected the *content*
 * database, never used it, and wrote every row on its own. A khatam step that failed after its
 * parent rows were inserted left khatams with none of their ayahs; a prayer step that failed
 * half way left half the records. [RecordingTransaction] stands in for Room here, and a DAO
 * fake reads [RecordingTransaction.active] at the moment of each write — so a write that lands
 * beside the transaction rather than inside it is caught, not just a missing call.
 */
class SyncDataImporterTransactionTest {

    private val transaction = RecordingTransaction()

    @Test
    fun `every database step is its own transaction`() = runTest {
        val importer = importerWith(transaction = transaction)
        val payload = SyncPayload()

        importer.importQuranData(payload)
        importer.importPrayerData(payload)
        importer.importFastingData(payload)
        importer.importTasbihData(payload)
        importer.importKhatamData(payload)
        importer.importTafseerData(payload)
        importer.importZakatData(payload)
        importer.importNamesData(payload)
        importer.importHadithDuaData(payload)
        importer.importQaidaData(payload)
        importer.importLocationsData(payload)

        assertThat(transaction.runs).isEqualTo(11)
    }

    @Test
    fun `prayer records are written inside the transaction`() = runTest {
        val writes = mutableListOf<Boolean>()
        val prayerDao = mockk<PrayerDao>(relaxed = true) {
            coEvery { getAllPrayerRecords() } returns emptyList()
            coEvery { insertPrayerRecords(any()) } answers { writes += transaction.active }
        }

        importerWith(prayerDao = prayerDao, transaction = transaction)
            .importPrayerData(SyncPayload(prayerRecords = listOf(prayer("fajr"))))

        assertThat(writes).containsExactly(true)
    }

    @Test
    fun `a khatam and its children land in the same transaction`() = runTest {
        val writes = mutableListOf<Pair<String, Boolean>>()
        val khatamDao = mockk<KhatamDao>(relaxed = true) {
            coEvery { getAllKhatamsSync() } returns emptyList()
            coEvery { insertKhatam(any()) } answers { writes += "khatam" to transaction.active; 100L }
            coEvery { insertAyahs(any()) } answers { writes += "ayahs" to transaction.active }
            coEvery { getDailyLog(any(), any()) } returns null
            coEvery { upsertDailyLog(any()) } answers { writes += "log" to transaction.active }
        }

        importerWith(khatamDao = khatamDao, transaction = transaction).importKhatamData(
            SyncPayload(
                khatams = listOf(khatam(id = 1)),
                khatamAyahs = listOf(SyncKhatamAyah(khatamId = 1, ayahId = 5, readAt = 10, updatedAt = 10)),
                khatamDailyLogs = listOf(SyncKhatamDailyLog(khatamId = 1, date = 20, ayahsRead = 3, updatedAt = 20)),
            )
        )

        assertThat(writes).containsExactly("khatam" to true, "ayahs" to true, "log" to true).inOrder()
        assertThat(transaction.runs).isEqualTo(1)
    }

    @Test
    fun `a failure part way through a step escapes the transaction so Room rolls it back`() = runTest {
        var failedInside: Boolean? = null
        val khatamDao = mockk<KhatamDao>(relaxed = true) {
            coEvery { getAllKhatamsSync() } returns emptyList()
            coEvery { insertKhatam(any()) } returns 100L
            coEvery { insertAyahs(any()) } answers {
                failedInside = transaction.active
                throw IllegalStateException("disk full")
            }
        }

        val thrown = runCatching {
            importerWith(khatamDao = khatamDao, transaction = transaction).importKhatamData(
                SyncPayload(
                    khatams = listOf(khatam(id = 1)),
                    khatamAyahs = listOf(SyncKhatamAyah(khatamId = 1, ayahId = 5, readAt = 10, updatedAt = 10)),
                )
            )
        }.exceptionOrNull()

        // Swallowing it inside the block would commit the khatam without its ayahs.
        assertThat(thrown).hasMessageThat().isEqualTo("disk full")
        assertThat(failedInside).isTrue()
    }

    @Test
    fun `preferences are not in the database and are written outside any transaction`() = runTest {
        var writtenInside: Boolean? = null
        val preferences = mockk<PreferencesDataStore>(relaxed = true) {
            coEvery { importPreferences(any()) } answers { writtenInside = transaction.active }
        }

        importerWith(preferencesDataStore = preferences, transaction = transaction)
            .importPreferencesData(SyncPayload(preferences = mapOf("theme_mode" to "dark")))

        assertThat(writtenInside).isFalse()
        assertThat(transaction.runs).isEqualTo(0)
    }

    private fun prayer(name: String) = SyncPrayerRecord(
        id = 1, date = 19_000, prayerName = name, status = "prayed", prayedAt = null,
        scheduledTime = 0, isJamaah = false, isQadaFor = null, note = null,
        createdAt = 1, updatedAt = 1,
    )

    private fun khatam(id: Long) = SyncKhatam(
        id = id, name = "Ramadan", notes = null, status = "active", isActive = true,
        dailyTarget = 20, deadline = null, reminderEnabled = false, reminderTime = null,
        totalAyahsRead = 0, createdAt = 1_000, startedAt = null, completedAt = null, updatedAt = 1_000,
    )
}
