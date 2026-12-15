package com.arshadshah.nimaz.data.local.user

import androidx.room.Dao
import androidx.room.Query
import com.arshadshah.nimaz.data.local.database.dao.COUNTS_AS_PRAYED_SQL
import kotlinx.coroutines.flow.Flow

/**
 * The statuses a user actually asserted about a prayer. `pending` and `not_prayed` both read as
 * "not recorded" everywhere in the app (`PrayerTrackerDayCard`), so they are not records here
 * either; `missed` is the one that means "not prayed".
 */
const val RECORDED_PRAYER_SQL = "('prayed', 'late', 'qada', 'missed')"

/**
 * Read-only aggregates for the Statistics page, across the user database's tables.
 *
 * Its own DAO rather than methods on each area's: every query here is a `GROUP BY` or a `COUNT`
 * nothing else needs, and keeping them together leaves the areas' DAOs — and every test double of
 * them — unchanged.
 *
 * Two kinds of time are stored, and each query says which it takes:
 * - **days** (`date` columns of `prayer_records`, `fast_records`, `tasbih_sessions` and the
 *   reading log) are the UTC midnight of a local day; both bounds inclusive.
 * - **instants** (`read_at`, `completed_at`, `completedDate`) are epoch millis; `[start, end)`.
 */
@Dao
interface StatisticsDao {

    // --- Prayer (days) ------------------------------------------------------------------------

    /** One row per prayer × status × congregation flag. Sunrise is never a prayer here. */
    @Query(
        """
        SELECT prayerName, status, isJamaah, COUNT(*) AS count FROM prayer_records
        WHERE date BETWEEN :startDate AND :endDate AND prayerName != 'sunrise'
        AND status IN $RECORDED_PRAYER_SQL
        GROUP BY prayerName, status, isJamaah
        """
    )
    fun observePrayerStatusCounts(startDate: Long, endDate: Long): Flow<List<PrayerStatusCountRow>>

    /** Days on which all five were prayed, on time or late — `PrayerDao.getPerfectDays`' rule. */
    @Query(
        """
        SELECT COUNT(*) FROM (
            SELECT date FROM prayer_records
            WHERE status IN $COUNTS_AS_PRAYED_SQL AND prayerName != 'sunrise'
            AND date BETWEEN :startDate AND :endDate
            GROUP BY date HAVING COUNT(DISTINCT prayerName) = 5
        )
        """
    )
    fun observeDaysWithAllFivePrayed(startDate: Long, endDate: Long): Flow<Int>

    /** Distinct prayers with a record, for the unrecorded count. */
    @Query(
        """
        SELECT COUNT(DISTINCT date || prayerName) FROM prayer_records
        WHERE date BETWEEN :startDate AND :endDate AND prayerName != 'sunrise'
        AND status IN $RECORDED_PRAYER_SQL
        """
    )
    fun observeRecordedPrayerCount(startDate: Long, endDate: Long): Flow<Int>

    @Query(
        """
        SELECT date, prayerName, status FROM prayer_records
        WHERE date BETWEEN :startDate AND :endDate AND prayerName != 'sunrise'
        AND status IN $RECORDED_PRAYER_SQL ORDER BY date
        """
    )
    fun observePrayerDays(startDate: Long, endDate: Long): Flow<List<PrayerDayRow>>

    @Query("SELECT MIN(date) FROM prayer_records WHERE status IN $RECORDED_PRAYER_SQL AND prayerName != 'sunrise'")
    fun observeFirstPrayerDay(): Flow<Long?>

    /** Prayers marked missed and not yet made up — `PrayerDao.getMissedPrayersRequiringQada`. */
    @Query("SELECT COUNT(*) FROM prayer_records WHERE status = 'missed' AND isQadaFor IS NULL")
    fun observeQadaOwed(): Flow<Int>

    // --- Fasting ------------------------------------------------------------------------------

    @Query(
        """
        SELECT fastType, status, COUNT(*) AS count FROM fast_records
        WHERE date BETWEEN :startDate AND :endDate GROUP BY fastType, status
        """
    )
    fun observeFastCounts(startDate: Long, endDate: Long): Flow<List<FastCountRow>>

    @Query(
        """
        SELECT hijriYear, status, COUNT(*) AS count FROM fast_records
        WHERE LOWER(fastType) = 'ramadan' AND hijriYear > 0
        GROUP BY hijriYear, status ORDER BY hijriYear DESC
        """
    )
    fun observeRamadanCounts(): Flow<List<RamadanCountRow>>

    @Query("SELECT LOWER(status) AS status, COUNT(*) AS count FROM makeup_fasts GROUP BY LOWER(status)")
    fun observeMakeupStatusCounts(): Flow<List<StatusCountRow>>

    /** Make-up fasts kept in an instant window. */
    @Query(
        """
        SELECT COUNT(*) FROM makeup_fasts
        WHERE LOWER(status) = 'completed' AND completedDate >= :startMillis AND completedDate < :endMillis
        """
    )
    fun observeMakeupKept(startMillis: Long, endMillis: Long): Flow<Int>

    @Query("SELECT MIN(date) FROM fast_records")
    fun observeFirstFastDay(): Flow<Long?>

    // --- Qur'an -------------------------------------------------------------------------------

    @Query(
        """
        SELECT COUNT(*) AS ayahs, COUNT(DISTINCT surah) AS surahs
        FROM quran_read_ayahs WHERE date BETWEEN :startDate AND :endDate
        """
    )
    fun observeReadingTotals(startDate: Long, endDate: Long): Flow<ReadingTotalsRow>

    @Query("SELECT COALESCE(SUM(seconds), 0) FROM quran_reading_days WHERE date BETWEEN :startDate AND :endDate")
    fun observeReadingSeconds(startDate: Long, endDate: Long): Flow<Long>

    /** Days on which there was any reading — time or verses. */
    @Query(
        """
        SELECT COUNT(*) FROM (
            SELECT date FROM quran_reading_days WHERE seconds > 0 AND date BETWEEN :startDate AND :endDate
            UNION SELECT date FROM quran_read_ayahs WHERE date BETWEEN :startDate AND :endDate
        )
        """
    )
    fun observeReadingDayCount(startDate: Long, endDate: Long): Flow<Int>

    @Query(
        """
        SELECT MIN(d) FROM (
            SELECT MIN(date) AS d FROM quran_reading_days WHERE seconds > 0
            UNION ALL SELECT MIN(date) FROM quran_read_ayahs
        )
        """
    )
    fun observeFirstReadingDay(): Flow<Long?>

    /** Khatam ticks in an instant window. */
    @Query("SELECT COUNT(*) FROM khatam_ayahs WHERE read_at >= :startMillis AND read_at < :endMillis")
    fun observeKhatamAyahsMarked(startMillis: Long, endMillis: Long): Flow<Int>

    @Query("SELECT MIN(read_at) FROM khatam_ayahs")
    fun observeFirstKhatamMarkMillis(): Flow<Long?>

    @Query(
        """
        SELECT COUNT(*) FROM khatams
        WHERE status = 'completed' AND completed_at >= :startMillis AND completed_at < :endMillis
        """
    )
    fun observeKhatamsCompleted(startMillis: Long, endMillis: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM khatams WHERE status = 'completed'")
    fun observeKhatamsCompletedAllTime(): Flow<Int>

    @Query("SELECT COUNT(*) FROM khatams")
    fun observeKhatamCount(): Flow<Int>

    @Query(
        """
        SELECT k.id AS id, k.name AS name, (SELECT COUNT(*) FROM khatam_ayahs a WHERE a.khatam_id = k.id) AS ayahsRead
        FROM khatams k WHERE k.is_active = 1 AND k.status != 'completed' LIMIT 1
        """
    )
    fun observeActiveKhatam(): Flow<ActiveKhatamRow?>

    // --- Tasbih (days) ------------------------------------------------------------------------

    @Query(
        """
        SELECT COALESCE(SUM(currentCount + (totalLaps * targetCount)), 0) AS total,
               COUNT(*) AS sessions, COALESCE(SUM(duration), 0) AS duration
        FROM tasbih_sessions WHERE date BETWEEN :startDate AND :endDate
        """
    )
    fun observeTasbihTotals(startDate: Long, endDate: Long): Flow<TasbihTotalsRow>

    @Query(
        """
        SELECT presetName AS name, SUM(currentCount + (totalLaps * targetCount)) AS total
        FROM tasbih_sessions WHERE date BETWEEN :startDate AND :endDate
        GROUP BY presetName HAVING total > 0 ORDER BY total DESC LIMIT :limit
        """
    )
    fun observeTopDhikr(startDate: Long, endDate: Long, limit: Int): Flow<List<DhikrTotalRow>>

    @Query("SELECT MIN(date) FROM tasbih_sessions")
    fun observeFirstTasbihDay(): Flow<Long?>

    // --- Saved, learning, zakat (all time) ----------------------------------------------------

    @Query(
        """
        SELECT kind,
               COALESCE(SUM(CASE WHEN bookmarked = 1 OR favourite = 1 THEN 1 ELSE 0 END), 0) AS saved,
               COALESCE(SUM(CASE WHEN note IS NOT NULL AND TRIM(note) != '' THEN 1 ELSE 0 END), 0) AS noted
        FROM bookmarks GROUP BY kind
        """
    )
    fun observeBookmarkCounts(): Flow<List<BookmarkCountRow>>

    @Query("SELECT COUNT(*) FROM tafseer_highlights")
    fun observeTafseerHighlightCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM tafseer_notes")
    fun observeTafseerNoteCount(): Flow<Int>

    /** Qaida lessons: how many were started, how many finished, and their stars (`score`). */
    @Query(
        """
        SELECT COUNT(*) AS started,
               COALESCE(SUM(CASE WHEN is_completed = 1 THEN 1 ELSE 0 END), 0) AS completed,
               COALESCE(SUM(COALESCE(score, 0)), 0) AS stars
        FROM progress WHERE kind = 'QAIDA_LESSON'
        """
    )
    fun observeQaidaTotals(): Flow<QaidaTotalsRow>

    @Query("SELECT MIN(calculatedAt) FROM zakat_history")
    fun observeFirstZakatMillis(): Flow<Long?>
}

data class PrayerStatusCountRow(val prayerName: String, val status: String, val isJamaah: Boolean, val count: Int)
data class PrayerDayRow(val date: Long, val prayerName: String, val status: String)
data class FastCountRow(val fastType: String, val status: String, val count: Int)
data class RamadanCountRow(val hijriYear: Int, val status: String, val count: Int)
data class StatusCountRow(val status: String, val count: Int)
data class ReadingTotalsRow(val ayahs: Int, val surahs: Int)
data class ActiveKhatamRow(val id: Long, val name: String, val ayahsRead: Int)
data class TasbihTotalsRow(val total: Int, val sessions: Int, val duration: Long)
data class DhikrTotalRow(val name: String?, val total: Int)
data class BookmarkCountRow(val kind: String, val saved: Int, val noted: Int)
data class QaidaTotalsRow(val started: Int, val completed: Int, val stars: Int)
