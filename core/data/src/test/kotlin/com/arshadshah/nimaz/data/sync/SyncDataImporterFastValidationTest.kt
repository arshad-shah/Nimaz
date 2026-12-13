package com.arshadshah.nimaz.data.sync

import com.arshadshah.nimaz.data.local.database.dao.FastingDao
import com.arshadshah.nimaz.data.local.database.entity.FastRecordEntity
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * A fast record from a peer is written only if this build can read its type and status (#803),
 * and in the spelling this device's own rows use.
 *
 * The importer copied both verbatim. An unknown type then read back as voluntary, and an alias
 * (`nafl`, `notfasted`) or another casing was invisible to `FastingDao`'s statistics, which
 * compare `fastType = 'ramadan'` and `status = 'fasted'` exactly.
 */
class SyncDataImporterFastValidationTest {

    private val written = mutableListOf<FastRecordEntity>()
    private val fastingDao = mockk<FastingDao>(relaxed = true) {
        coEvery { getAllFastRecords() } returns emptyList()
        coEvery { insertFastRecords(any()) } answers { written += firstArg<List<FastRecordEntity>>() }
    }
    private val importer = importerWith(fastingDao = fastingDao)

    @Test
    fun `a fast type this build does not know is skipped, not imported as voluntary`() = runTest {
        importer.importFastingData(SyncPayload(fastRecords = listOf(fast(1, type = "itikaf"), fast(2))))

        assertThat(written.map { it.date }).containsExactly(2L)
    }

    @Test
    fun `a status this build does not know is skipped, not imported as not fasted`() = runTest {
        importer.importFastingData(SyncPayload(fastRecords = listOf(fast(1, status = "broken"), fast(2))))

        assertThat(written.map { it.date }).containsExactly(2L)
    }

    @Test
    fun `aliases and other casings are written in the canonical spelling`() = runTest {
        importer.importFastingData(
            SyncPayload(fastRecords = listOf(fast(1, type = "Nafl", status = "NOTFASTED")))
        )

        val row = written.single()
        assertThat(row.fastType).isEqualTo("voluntary")
        assertThat(row.status).isEqualTo("not_fasted")
    }

    private fun fast(date: Long, type: String = "ramadan", status: String = "fasted") = SyncFastRecord(
        id = date, date = date, hijriDate = null, hijriMonth = null, hijriYear = null,
        fastType = type, status = status, exemptionReason = null, suhoorTime = null,
        iftarTime = null, note = null, createdAt = 1, updatedAt = 2,
    )
}
