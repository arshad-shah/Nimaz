package com.arshadshah.nimaz.data.local.user

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert

/** The Qur'an reading log: verses read per day, and time spent per day. */
@Dao
interface QuranReadingDao {

    /** A verse already logged for that day keeps its first `read_at`. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertReadAyahs(rows: List<QuranReadAyahEntity>)

    @Query("SELECT * FROM quran_reading_days WHERE date = :date")
    suspend fun getDay(date: Long): QuranReadingDayEntity?

    @Upsert
    suspend fun upsertDay(row: QuranReadingDayEntity)

    /** Adds [seconds] to [date]'s total, creating the day if it is the first reading of it. */
    @Transaction
    suspend fun addSeconds(date: Long, seconds: Long, now: Long) {
        val current = getDay(date)?.seconds ?: 0L
        upsertDay(QuranReadingDayEntity(date = date, seconds = current + seconds, updatedAt = now))
    }

    @Query("SELECT * FROM quran_read_ayahs ORDER BY date ASC, ayah_id ASC")
    suspend fun allReadAyahs(): List<QuranReadAyahEntity>

    @Query("SELECT * FROM quran_reading_days ORDER BY date ASC")
    suspend fun allDays(): List<QuranReadingDayEntity>

    @Query("DELETE FROM quran_read_ayahs")
    suspend fun clearReadAyahs()

    @Query("DELETE FROM quran_reading_days")
    suspend fun clearDays()
}
