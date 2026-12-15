package com.arshadshah.nimaz.domain.repository

import com.arshadshah.nimaz.domain.model.QuranReadAyah

/**
 * The Qur'an reading log: which verses the user read on which day, and for how long.
 *
 * What counts as "read" is decided before anything reaches here, by
 * `domain.reading.QuranReadingDetector`; this only stores it. Local to the device.
 */
interface QuranReadingRepository {

    /**
     * Logs [ayahs] as read on [date] (UTC midnight of the local day) and adds [seconds] to that
     * day's reading time. A verse already logged for [date] keeps its first time.
     */
    suspend fun recordReading(date: Long, ayahs: List<QuranReadAyah>, seconds: Long)
}
