package com.arshadshah.nimaz.data.sync

import com.arshadshah.nimaz.data.local.user.QuranReadAyahEntity
import com.arshadshah.nimaz.data.local.user.QuranReadingDao
import com.arshadshah.nimaz.data.local.user.QuranReadingDayEntity
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * The reading log merges as a union of verses and the larger of two times per day — adding the
 * times would double-count every repeated sync of the same payload.
 */
class SyncQuranReadingLogImportTest {

    private val dao: QuranReadingDao = mockk(relaxed = true)
    private val importer = importerWith(quranReadingDao = dao)

    @Test
    fun `incoming verses are inserted, keeping any the phone already has`() = runTest {
        val rows = slot<List<QuranReadAyahEntity>>()
        coEvery { dao.insertReadAyahs(capture(rows)) } returns Unit

        importer.importQuranData(
            SyncPayload(quranReadAyahs = listOf(SyncQuranReadAyah(DAY, 7, 2, 1, 100, 100)))
        )

        assertThat(rows.captured.map { it.date to it.ayahId }).containsExactly(DAY to 7)
    }

    @Test
    fun `a day's seconds take the larger side and never the sum`() = runTest {
        coEvery { dao.getDay(DAY) } returns QuranReadingDayEntity(DAY, seconds = 600, updatedAt = 5)
        coEvery { dao.getDay(DAY + 1) } returns QuranReadingDayEntity(DAY + 1, seconds = 60, updatedAt = 5)
        coEvery { dao.getDay(DAY + 2) } returns null

        importer.importQuranData(
            SyncPayload(
                quranReadingDays = listOf(
                    SyncQuranReadingDay(DAY, seconds = 300, updatedAt = 9),
                    SyncQuranReadingDay(DAY + 1, seconds = 900, updatedAt = 9),
                    SyncQuranReadingDay(DAY + 2, seconds = 30, updatedAt = 9),
                )
            )
        )

        coVerify(exactly = 0) { dao.upsertDay(match { it.date == DAY }) }
        coVerify { dao.upsertDay(QuranReadingDayEntity(DAY + 1, 900, 9)) }
        coVerify { dao.upsertDay(QuranReadingDayEntity(DAY + 2, 30, 9)) }
    }

    private companion object {
        const val DAY = 1_000L
    }
}
