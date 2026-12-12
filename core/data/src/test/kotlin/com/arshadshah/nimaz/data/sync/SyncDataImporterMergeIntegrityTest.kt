package com.arshadshah.nimaz.data.sync

import com.arshadshah.nimaz.data.local.database.dao.KhatamDao
import com.arshadshah.nimaz.data.local.database.entity.KhatamAyahEntity
import com.arshadshah.nimaz.data.local.database.entity.KhatamEntity
import com.arshadshah.nimaz.data.local.user.ProgressDao
import com.arshadshah.nimaz.data.local.user.ProgressEntity
import com.arshadshah.nimaz.data.local.user.ProgressKind
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Before
import org.junit.Test

/**
 * A merge must leave the receiver's data *consistent*, not merely present.
 *
 * - **#697** — dua progress was gated on the sender's `createdAt` (the first count of the day,
 *   which never moves) against the receiver's `updatedAt`. A dua counted once, synced, then
 *   counted 32 more times never re-synced: 1/33 forever.
 * - **#698** — khatams arrived with the sender's `isActive` verbatim, so two phones each with an
 *   active khatam ended with two, and "the active khatam" became whichever row SQLite returned
 *   first. And the union of both devices' read ayahs was stored without recounting
 *   `total_ayahs_read`, so the progress card disagreed with the juz grid.
 */
class SyncDataImporterMergeIntegrityTest {

    private lateinit var khatamDao: KhatamDao
    private lateinit var progressDao: ProgressDao
    private lateinit var importer: SyncDataImporter

    private val khatams = mutableListOf<KhatamEntity>()
    private val khatamAyahs = mutableListOf<KhatamAyahEntity>()
    private val progress = mutableListOf<ProgressEntity>()
    private var nextKhatamId = 100L

    @Before
    fun setUp() {
        khatamDao = mockk(relaxed = true)
        coEvery { khatamDao.getAllKhatamsSync() } answers { khatams.toList() }
        coEvery { khatamDao.getActiveKhatam() } answers { khatams.firstOrNull { it.isActive } }
        coEvery { khatamDao.insertKhatam(any()) } answers {
            val id = nextKhatamId++
            khatams += firstArg<KhatamEntity>().copy(id = id)
            id
        }
        coEvery { khatamDao.updateKhatam(any()) } answers {
            val row = firstArg<KhatamEntity>()
            khatams.replaceAll { if (it.id == row.id) row else it }
        }
        coEvery { khatamDao.insertAyahs(any()) } answers {
            // IGNORE on (khatam_id, ayah_id), as the real DAO does.
            firstArg<List<KhatamAyahEntity>>().forEach { row ->
                if (khatamAyahs.none { it.khatamId == row.khatamId && it.ayahId == row.ayahId }) {
                    khatamAyahs += row
                }
            }
        }
        coEvery { khatamDao.recalculateTotalAyahsRead(any(), any()) } answers {
            val id = firstArg<Long>()
            val count = khatamAyahs.count { it.khatamId == id }
            khatams.replaceAll { if (it.id == id) it.copy(totalAyahsRead = count) else it }
        }

        progressDao = mockk(relaxed = true)
        coEvery { progressDao.all() } answers { progress.toList() }
        coEvery { progressDao.upsert(any()) } answers {
            val row = firstArg<ProgressEntity>()
            progress.removeAll { it.kind == row.kind && it.targetId == row.targetId && it.date == row.date }
            progress += row
        }

        importer = importerWith(khatamDao = khatamDao, progressDao = progressDao)
    }

    // ── #697: dua progress ──────────────────────────────────────────────────────

    @Test
    fun `a dua counted again after the first sync re-syncs its new count`() = runTest {
        // B already received A's first count (09:00).
        progress += duaProgress(completed = 1, createdAt = NINE, updatedAt = NINE)

        // A counted 32 more times; its row was created at 09:00 and last touched at 10:00.
        importer.importHadithDuaData(
            SyncPayload(duaProgress = listOf(syncDua(completed = 33, createdAt = NINE, updatedAt = TEN)))
        )

        assertThat(progress.single().completed).isEqualTo(33)
        assertThat(progress.single().updatedAt).isEqualTo(TEN)
        assertThat(progress.single().createdAt).isEqualTo(NINE)
    }

    @Test
    fun `an older dua count does not overwrite a newer one`() = runTest {
        progress += duaProgress(completed = 20, createdAt = NINE, updatedAt = TEN)

        importer.importHadithDuaData(
            SyncPayload(duaProgress = listOf(syncDua(completed = 5, createdAt = NINE, updatedAt = NINE + 1)))
        )

        assertThat(progress.single().completed).isEqualTo(20)
    }

    @Test
    fun `a payload from a build without updatedAt still decodes, using createdAt`() {
        val legacy = """{"id":0,"duaId":12,"date":1,"completedCount":3,"targetCount":33,""" +
            """"isCompleted":false,"createdAt":$NINE}"""

        val decoded = Json { ignoreUnknownKeys = true }.decodeFromString<SyncDuaProgress>(legacy)

        assertThat(decoded.updatedAt).isEqualTo(NINE)
    }

    // ── #698: khatams ───────────────────────────────────────────────────────────

    @Test
    fun `an incoming active khatam does not make a second active one`() = runTest {
        khatams += khatam(id = 1L, createdAt = 1_000L, active = true)

        importer.importKhatamData(
            SyncPayload(khatams = listOf(syncKhatam(id = 1L, createdAt = 5_000L, active = true)))
        )

        assertThat(khatams).hasSize(2)
        assertThat(khatams.filter { it.isActive }.map { it.id }).containsExactly(1L)
    }

    @Test
    fun `the receiver keeps its own choice of active khatam when the shared one is updated`() =
        runTest {
            khatams += khatam(id = 1L, createdAt = 1_000L, active = false, updatedAt = 1_000L)
            khatams += khatam(id = 2L, createdAt = 2_000L, active = true, updatedAt = 2_000L)

            // Khatam 1, newer on the sender, where it is the active one.
            importer.importKhatamData(
                SyncPayload(khatams = listOf(syncKhatam(id = 9L, createdAt = 1_000L, active = true, updatedAt = 9_000L)))
            )

            assertThat(khatams.filter { it.isActive }.map { it.id }).containsExactly(2L)
        }

    @Test
    fun `with no active khatam here, the sender's active one becomes the one`() = runTest {
        importer.importKhatamData(
            SyncPayload(
                khatams = listOf(
                    syncKhatam(id = 1L, createdAt = 1_000L, active = false),
                    syncKhatam(id = 2L, createdAt = 2_000L, active = true),
                )
            )
        )

        assertThat(khatams.filter { it.isActive }.map { it.createdAt }).containsExactly(2_000L)
    }

    @Test
    fun `the stored total is recounted from the merged ayahs`() = runTest {
        // Same khatam on both phones: here ayahs 1–3, newer here, total 3.
        khatams += khatam(id = 1L, createdAt = 1_000L, active = true, updatedAt = 9_000L, total = 3)
        khatamAyahs += (1..3).map { KhatamAyahEntity(khatamId = 1L, ayahId = it, readAt = 0L, updatedAt = 0L) }

        // The sender read ayahs 3–5 (older row, total 3).
        importer.importKhatamData(
            SyncPayload(
                khatams = listOf(syncKhatam(id = 7L, createdAt = 1_000L, active = true, updatedAt = 2_000L, total = 3)),
                khatamAyahs = (3..5).map { SyncKhatamAyah(khatamId = 7L, ayahId = it, readAt = 0L, updatedAt = 0L) },
            )
        )

        assertThat(khatamAyahs.filter { it.khatamId == 1L }.map { it.ayahId }).containsExactly(1, 2, 3, 4, 5)
        assertThat(khatams.single().totalAyahsRead).isEqualTo(5)
    }

    // ── fixtures ────────────────────────────────────────────────────────────────

    private fun duaProgress(completed: Int, createdAt: Long, updatedAt: Long) = ProgressEntity(
        kind = ProgressKind.DUA, targetId = 12, date = DAY, completed = completed, total = 33,
        isCompleted = false, createdAt = createdAt, updatedAt = updatedAt,
    )

    private fun syncDua(completed: Int, createdAt: Long, updatedAt: Long) = SyncDuaProgress(
        id = 0, duaId = 12, date = DAY, completedCount = completed, targetCount = 33,
        isCompleted = false, createdAt = createdAt, updatedAt = updatedAt,
    )

    private fun khatam(
        id: Long, createdAt: Long, active: Boolean, updatedAt: Long = createdAt, total: Int = 0,
    ) = KhatamEntity(
        id = id, name = "Khatam $id", notes = null, status = "active", isActive = active,
        dailyTarget = 20, deadline = null, reminderEnabled = false, reminderTime = null,
        totalAyahsRead = total, createdAt = createdAt, startedAt = null, completedAt = null,
        updatedAt = updatedAt,
    )

    private fun syncKhatam(
        id: Long, createdAt: Long, active: Boolean, updatedAt: Long = createdAt, total: Int = 0,
    ) = SyncKhatam(
        id = id, name = "Khatam $createdAt", notes = null, status = "active", isActive = active,
        dailyTarget = 20, deadline = null, reminderEnabled = false, reminderTime = null,
        totalAyahsRead = total, createdAt = createdAt, startedAt = null, completedAt = null,
        updatedAt = updatedAt,
    )

    private companion object {
        const val DAY = 20_000L
        const val NINE = 32_400_000L
        const val TEN = 36_000_000L
    }
}
