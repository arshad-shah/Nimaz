package com.arshadshah.nimaz.data.local.user

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One verse the reader actually read on one day — not one that scrolled past.
 *
 * Written by `QuranReadingDetector` (`:core:domain`), which credits a verse only once it has been
 * on screen, in the foreground, long enough to be read: time on screen is spent on the visible
 * verses **in reading order**, and each needs about 60 ms a letter (1.5 s at least). A fling
 * through Al-Baqarah credits nothing; a page left open for half a minute credits the page.
 *
 * One row per (day, verse), so reading Al-Kahf every Friday is four rows a month and re-reading it
 * the same afternoon is still one. `surah` and `page` are copied from the content database so the
 * statistics can group without opening it — the two databases cannot be joined. `date` is the
 * UTC midnight of the local day, like every other per-day row in this database.
 *
 * Local only: nothing here leaves the device except through the user's own device-to-device sync.
 */
@Entity(tableName = "quran_read_ayahs", primaryKeys = ["date", "ayah_id"])
data class QuranReadAyahEntity(
    val date: Long,
    @ColumnInfo(name = "ayah_id") val ayahId: Int,
    val surah: Int,
    val page: Int,
    /** When the verse was first credited that day. */
    @ColumnInfo(name = "read_at") val readAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

/**
 * Time spent reading on one day, in seconds.
 *
 * Counted only while the reader is in the foreground with verses on screen, and never more than
 * five minutes for one unchanged screen — a phone left open on a page overnight is five minutes,
 * not eight hours.
 */
@Entity(tableName = "quran_reading_days")
data class QuranReadingDayEntity(
    @PrimaryKey val date: Long,
    val seconds: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)
