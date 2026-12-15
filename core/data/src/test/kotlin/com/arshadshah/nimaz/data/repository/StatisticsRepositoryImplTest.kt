package com.arshadshah.nimaz.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.core.common.toUtcMidnightMillis
import com.arshadshah.nimaz.data.local.database.dao.QaidaDao
import com.arshadshah.nimaz.data.local.user.NimazUserDatabase
import com.arshadshah.nimaz.domain.model.FastType
import com.arshadshah.nimaz.domain.model.PrayerName
import com.arshadshah.nimaz.domain.model.PrayerOutcomeCounts
import com.arshadshah.nimaz.domain.model.PrayerStatus
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * The Statistics page's figures, on a real in-memory user database: the SQL and the mapping
 * together, because a statistic with the wrong `WHERE` raises no error — it is just a wrong number.
 */
@RunWith(RobolectricTestRunner::class)
class StatisticsRepositoryImplTest {

    private lateinit var db: NimazUserDatabase
    private lateinit var repository: StatisticsRepositoryImpl
    private val qaidaDao: QaidaDao = mockk { coEvery { lessonCount() } returns 30 }

    private val today = LocalDate.of(2026, 12, 15)
    private val clock = Clock.fixed(Instant.parse("2026-12-15T12:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            NimazUserDatabase::class.java,
        ).allowMainThreadQueries().build()
        repository = StatisticsRepositoryImpl(db.statisticsDao(), qaidaDao, clock)
    }

    @After
    fun tearDown() = db.close()

    private fun sql(statement: String, vararg args: Any?) =
        db.openHelper.writableDatabase.execSQL(statement, args)

    private fun day(offset: Long) = today.minusDays(offset)

    private fun prayer(day: LocalDate, name: String, status: String, jamaah: Boolean = false, qadaFor: Long? = null) = sql(
        "INSERT INTO prayer_records (date, prayerName, status, scheduledTime, isJamaah, isQadaFor, createdAt, updatedAt) " +
            "VALUES (?, ?, ?, 0, ?, ?, 0, 0)",
        day.toUtcMidnightMillis(), name, status, if (jamaah) 1 else 0, qadaFor,
    )

    private fun allFive(day: LocalDate, status: String = "prayed") =
        listOf("fajr", "dhuhr", "asr", "maghrib", "isha").forEach { prayer(day, it, status) }

    // --- Prayer -------------------------------------------------------------------------------

    @Test
    fun `a new user has used nothing, and the page is empty`() = runTest {
        assertThat(repository.observeFirstActivityDay().first()).isNull()
        assertThat(repository.observePrayer(day(29), today, today).first().everUsed).isFalse()
        assertThat(repository.observeFasting(day(29), today).first().everUsed).isFalse()
        assertThat(repository.observeQuran(day(29), today).first().everUsed).isFalse()
        assertThat(repository.observeTasbih(day(29), today).first().everUsed).isFalse()
        assertThat(repository.observeSaved().first().everUsed).isFalse()
        assertThat(repository.observeLearning().first().everUsed).isFalse()
    }

    @Test
    fun `prayer outcomes are counted per prayer, sunrise and unrecorded statuses left out`() = runTest {
        allFive(day(1))
        prayer(day(1), "sunrise", "prayed")
        prayer(day(2), "fajr", "late")
        prayer(day(2), "dhuhr", "missed")
        prayer(day(2), "asr", "qada")
        prayer(day(2), "maghrib", "pending")
        prayer(day(2), "isha", "not_prayed")

        val stats = repository.observePrayer(day(6), today, today).first().inRange!!

        assertThat(stats.total).isEqualTo(PrayerOutcomeCounts(onTime = 5, late = 1, madeUp = 1, notPrayed = 1))
        assertThat(stats.byPrayer[PrayerName.FAJR]).isEqualTo(PrayerOutcomeCounts(onTime = 1, late = 1))
        assertThat(stats.byPrayer).doesNotContainKey(PrayerName.SUNRISE)
    }

    @Test
    fun `days with all five prayed count late prayers but not made-up ones`() = runTest {
        allFive(day(1))
        allFive(day(2), status = "late")
        allFive(day(3))
        sql("UPDATE prayer_records SET status = 'qada' WHERE date = ? AND prayerName = 'isha'", day(3).toUtcMidnightMillis())

        val stats = repository.observePrayer(day(6), today, today).first().inRange!!

        assertThat(stats.daysWithAllFivePrayed).isEqualTo(2)
    }

    @Test
    fun `unrecorded counts only passed days from the first record, never today or before install`() = runTest {
        // First record three days ago; two of its five prayers recorded. Yesterday and the day
        // before have nothing; today has nothing but has not finished.
        prayer(day(3), "fajr", "prayed")
        prayer(day(3), "dhuhr", "prayed")

        val stats = repository.observePrayer(day(29), today, today).first().inRange!!

        // 3 passed days (3, 2, 1 days ago) x 5, less the 2 recorded.
        assertThat(stats.unrecorded).isEqualTo(13)
    }

    @Test
    fun `congregation counts prayed prayers only, and qada owed is the qada list`() = runTest {
        prayer(day(1), "fajr", "prayed", jamaah = true)
        prayer(day(1), "dhuhr", "late", jamaah = true)
        prayer(day(1), "asr", "missed")
        prayer(day(100), "isha", "missed")
        prayer(day(2), "asr", "qada", qadaFor = 1)

        val stats = repository.observePrayer(day(6), today, today).first().inRange!!

        assertThat(stats.inCongregation).isEqualTo(2)
        // Owed is not windowed: the one 100 days ago still counts.
        assertThat(stats.qadaOwed).isEqualTo(2)
    }

    @Test
    fun `a used area with nothing in the window says so rather than showing zeros`() = runTest {
        prayer(day(60), "fajr", "prayed")

        val stats = repository.observePrayer(day(6), today, today).first()

        assertThat(stats.everUsed).isTrue()
        assertThat(stats.inRange).isNull()
    }

    @Test
    fun `the day grid carries each day's recorded statuses`() = runTest {
        prayer(day(1), "fajr", "prayed")
        prayer(day(1), "isha", "missed")
        prayer(day(1), "maghrib", "pending")

        val days = repository.observePrayerDays(day(6), today).first()

        assertThat(days).hasSize(1)
        assertThat(days.single().date).isEqualTo(day(1))
        assertThat(days.single().statuses)
            .containsExactly(PrayerName.FAJR, PrayerStatus.PRAYED, PrayerName.ISHA, PrayerStatus.MISSED)
    }

    // --- Fasting ------------------------------------------------------------------------------

    private fun fast(day: LocalDate, type: String, status: String, hijriYear: Int? = null) = sql(
        "INSERT INTO fast_records (date, hijriYear, fastType, status, createdAt, updatedAt) VALUES (?, ?, ?, ?, 0, 0)",
        day.toUtcMidnightMillis(), hijriYear, type, status,
    )

    private fun makeup(status: String, completedAt: Long? = null) = sql(
        "INSERT INTO makeup_fasts (originalDate, reason, status, completedDate, createdAt, updatedAt) VALUES (0, 'travel', ?, ?, 0, 0)",
        status, completedAt,
    )

    @Test
    fun `fasts are counted by type, with Ramadans by year and the make-up debt all time`() = runTest {
        fast(day(1), "ramadan", "fasted", hijriYear = 1447)
        fast(day(2), "ramadan", "exempted", hijriYear = 1447)
        fast(day(3), "voluntary", "fasted")
        fast(day(4), "ramadan", "not_fasted", hijriYear = 1447)
        fast(day(400), "ramadan", "fasted", hijriYear = 1446)
        makeup("pending")
        makeup("pending")
        makeup("completed", completedAt = clock.millis() - 1000)
        makeup("fidya_paid")

        val stats = repository.observeFasting(day(29), today).first().inRange!!

        assertThat(stats.fastedByType).containsExactly(FastType.RAMADAN, 1, FastType.VOLUNTARY, 1)
        assertThat(stats.excused).isEqualTo(1)
        assertThat(stats.notFasted).isEqualTo(1)
        assertThat(stats.makeupOwed).isEqualTo(2)
        assertThat(stats.makeupKept).isEqualTo(1)
        assertThat(stats.fidyaPaid).isEqualTo(1)
        assertThat(stats.ramadans.map { it.hijriYear to it.fasted }).containsExactly(1447 to 1, 1446 to 1).inOrder()
    }

    // --- Qur'an -------------------------------------------------------------------------------

    @Test
    fun `the reading log and khatam ticks are reported apart, never added`() = runTest {
        val d1 = day(1).toUtcMidnightMillis()
        sql("INSERT INTO quran_read_ayahs (date, ayah_id, surah, page, read_at, updated_at) VALUES (?, 1, 1, 1, 0, 0)", d1)
        sql("INSERT INTO quran_read_ayahs (date, ayah_id, surah, page, read_at, updated_at) VALUES (?, 8, 2, 2, 0, 0)", d1)
        sql("INSERT INTO quran_reading_days (date, seconds, updated_at) VALUES (?, 600, 0)", d1)
        sql("INSERT INTO quran_reading_days (date, seconds, updated_at) VALUES (?, 120, 0)", day(2).toUtcMidnightMillis())
        sql(
            "INSERT INTO khatams (id, name, status, is_active, daily_target, reminder_enabled, total_ayahs_read, created_at, updated_at) " +
                "VALUES (1, 'Ramadan', 'active', 1, 0, 0, 0, 0, 0)"
        )
        listOf(1, 2, 3).forEach { ayah ->
            sql("INSERT INTO khatam_ayahs (khatam_id, ayah_id, read_at, updatedAt) VALUES (1, ?, ?, 0)", ayah, clock.millis() - 1000)
        }

        val stats = repository.observeQuran(day(6), today).first().inRange!!

        assertThat(stats.ayahsRead).isEqualTo(2)
        assertThat(stats.surahsTouched).isEqualTo(2)
        assertThat(stats.secondsRead).isEqualTo(720)
        assertThat(stats.daysRead).isEqualTo(2)
        assertThat(stats.khatamAyahsMarked).isEqualTo(3)
        assertThat(stats.activeKhatam?.ayahsRead).isEqualTo(3)
        assertThat(repository.observeFirstActivityDay().first()).isEqualTo(day(2))
    }

    // --- Tasbih, saved, learning --------------------------------------------------------------

    @Test
    fun `tasbih counts include completed laps and rank the dhikr`() = runTest {
        val d = day(1).toUtcMidnightMillis()
        fun session(name: String?, count: Int, laps: Int) = sql(
            "INSERT INTO tasbih_sessions (presetName, date, currentCount, targetCount, totalLaps, isCompleted, duration, startedAt, updatedAt) " +
                "VALUES (?, ?, ?, 33, ?, 1, 60000, 0, 0)",
            name, d, count, laps,
        )
        session("SubhanAllah", 10, 2)
        session("Alhamdulillah", 5, 0)
        session(null, 7, 0)

        val stats = repository.observeTasbih(day(6), today).first().inRange!!

        assertThat(stats.totalCount).isEqualTo(76 + 5 + 7)
        assertThat(stats.sessions).isEqualTo(3)
        assertThat(stats.top.first().name).isEqualTo("SubhanAllah")
        assertThat(stats.top.map { it.name }).contains(null)
    }

    @Test
    fun `saved counts bookmarks and favourites by kind, and notes on verses`() = runTest {
        fun bookmark(kind: String, id: Int, bookmarked: Boolean, favourite: Boolean = false, note: String? = null) = sql(
            "INSERT INTO bookmarks (kind, target_id, bookmarked, favourite, note, created_at, updated_at) VALUES (?, ?, ?, ?, ?, 0, 0)",
            kind, id, if (bookmarked) 1 else 0, if (favourite) 1 else 0, note,
        )
        bookmark("AYAH", 1, bookmarked = true, note = "remember")
        bookmark("AYAH", 2, bookmarked = false, note = "  ")
        bookmark("HADITH", 3, bookmarked = true)
        bookmark("ASMA_UL_HUSNA", 4, bookmarked = false, favourite = true)
        bookmark("ASMA_UN_NABI", 5, bookmarked = false, favourite = true)
        bookmark("DUA", 6, bookmarked = false)

        val saved = repository.observeSaved().first().inRange!!

        assertThat(saved.verses).isEqualTo(1)
        assertThat(saved.verseNotes).isEqualTo(1)
        assertThat(saved.hadith).isEqualTo(1)
        assertThat(saved.names).isEqualTo(2)
        assertThat(saved.duas).isEqualTo(0)
    }

    @Test
    fun `learning reports qaida lessons completed of the course, with stars`() = runTest {
        fun lesson(id: Int, done: Boolean, stars: Int?) = sql(
            "INSERT INTO progress (kind, target_id, date, completed, is_completed, score, created_at, updated_at) " +
                "VALUES ('QAIDA_LESSON', ?, 0, 0, ?, ?, 0, 0)",
            id, if (done) 1 else 0, stars,
        )
        lesson(1, done = true, stars = 3)
        lesson(2, done = true, stars = 2)
        lesson(3, done = false, stars = null)

        val learning = repository.observeLearning().first().inRange!!

        assertThat(learning.qaidaLessonsCompleted).isEqualTo(2)
        assertThat(learning.qaidaLessonsTotal).isEqualTo(30)
        assertThat(learning.qaidaStars).isEqualTo(5)
    }
}
