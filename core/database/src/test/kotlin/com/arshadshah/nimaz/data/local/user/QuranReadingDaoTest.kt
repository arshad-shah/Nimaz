package com.arshadshah.nimaz.data.local.user

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The Qur'an reading log: one row per verse per day, and a running total of seconds per day. */
@RunWith(RobolectricTestRunner::class)
class QuranReadingDaoTest {

    private lateinit var db: NimazUserDatabase
    private lateinit var dao: QuranReadingDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            NimazUserDatabase::class.java
        ).allowMainThreadQueries().build()
        dao = db.quranReadingDao()
    }

    @After
    fun tearDown() = db.close()

    private fun read(date: Long, ayahId: Int, at: Long) =
        QuranReadAyahEntity(date = date, ayahId = ayahId, surah = 1, page = 1, readAt = at, updatedAt = at)

    @Test
    fun `a verse read twice on a day is one row that keeps its first time`() = runTest {
        dao.insertReadAyahs(listOf(read(DAY, 1, at = 100)))
        dao.insertReadAyahs(listOf(read(DAY, 1, at = 900), read(DAY, 2, at = 900)))

        assertThat(dao.allReadAyahs().map { it.ayahId to it.readAt })
            .containsExactly(1 to 100L, 2 to 900L).inOrder()
    }

    @Test
    fun `the same verse on two days is two rows`() = runTest {
        dao.insertReadAyahs(listOf(read(DAY, 1, at = 100), read(DAY + ONE_DAY, 1, at = 200)))

        assertThat(dao.allReadAyahs()).hasSize(2)
    }

    @Test
    fun `seconds add up per day`() = runTest {
        dao.addSeconds(DAY, 30, now = 1)
        dao.addSeconds(DAY, 45, now = 2)
        dao.addSeconds(DAY + ONE_DAY, 10, now = 3)

        assertThat(dao.allDays().map { it.date to it.seconds })
            .containsExactly(DAY to 75L, DAY + ONE_DAY to 10L).inOrder()
        assertThat(dao.getDay(DAY)?.updatedAt).isEqualTo(2L)
    }

    @Test
    fun `clearing empties both tables`() = runTest {
        dao.insertReadAyahs(listOf(read(DAY, 1, at = 100)))
        dao.addSeconds(DAY, 30, now = 1)

        dao.clearReadAyahs()
        dao.clearDays()

        assertThat(dao.allReadAyahs()).isEmpty()
        assertThat(dao.allDays()).isEmpty()
    }

    private companion object {
        const val ONE_DAY = 86_400_000L
        const val DAY = 20_000 * ONE_DAY
    }
}
