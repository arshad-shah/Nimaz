package com.arshadshah.nimaz.data.sync

import com.arshadshah.nimaz.data.local.database.dao.PrayerDao
import com.arshadshah.nimaz.data.local.database.entity.PrayerRecordEntity
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * A prayer record from a peer is written only if this build can read its prayer and status.
 *
 * The importer copied `prayerName` and `status` verbatim, and every reader parses them with the
 * lenient `PrayerName.fromString`, which turns anything it does not know into FAJR. So a prayer
 * a newer build added (say a "duha" row) arrived here as a second Fajr for that day — and the
 * tracker, keying by prayer, showed it in place of the real one.
 */
class SyncDataImporterPrayerValidationTest {

    private val written = mutableListOf<PrayerRecordEntity>()
    private val existing = mutableListOf<PrayerRecordEntity>()
    private val prayerDao = mockk<PrayerDao>(relaxed = true) {
        coEvery { getAllPrayerRecords() } answers { existing.toList() }
        coEvery { insertPrayerRecords(any()) } answers { written += firstArg<List<PrayerRecordEntity>>() }
    }
    private val importer = importerWith(prayerDao = prayerDao)

    @Test
    fun `a prayer this build does not know is skipped, not imported as Fajr`() = runTest {
        importer.importPrayerData(SyncPayload(prayerRecords = listOf(record("duha"), record("asr"))))

        assertThat(written.map { it.prayerName }).containsExactly("asr")
    }

    @Test
    fun `a status this build does not know is skipped, not imported as pending`() = runTest {
        importer.importPrayerData(
            SyncPayload(prayerRecords = listOf(record("fajr", status = "excused"), record("isha")))
        )

        assertThat(written.map { it.prayerName }).containsExactly("isha")
    }

    @Test
    fun `known values are written in the canonical form this device's rows use`() = runTest {
        importer.importPrayerData(
            SyncPayload(prayerRecords = listOf(record("Zuhr", status = "PRAYED")))
        )

        val row = written.single()
        assertThat(row.prayerName).isEqualTo("dhuhr")
        assertThat(row.status).isEqualTo("prayed")
    }

    @Test
    fun `a canonicalised record still merges onto the local row for that prayer`() = runTest {
        existing += PrayerRecordEntity(
            id = 42, date = DATE, prayerName = "dhuhr", status = "pending", prayedAt = null,
            scheduledTime = 0, isJamaah = false, isQadaFor = null, note = null,
            createdAt = 1, updatedAt = 1,
        )

        importer.importPrayerData(SyncPayload(prayerRecords = listOf(record("Dhuhr", updatedAt = 5))))

        // Matching on the raw "Dhuhr" would miss the row and insert a duplicate.
        assertThat(written.single().id).isEqualTo(42)
    }

    private fun record(name: String, status: String = "prayed", updatedAt: Long = 2) = SyncPrayerRecord(
        id = 1, date = DATE, prayerName = name, status = status, prayedAt = null,
        scheduledTime = 0, isJamaah = false, isQadaFor = null, note = null,
        createdAt = 1, updatedAt = updatedAt,
    )

    private companion object {
        const val DATE = 19_000L
    }
}
