package com.arshadshah.nimaz.data.repository

import com.arshadshah.nimaz.data.local.user.QuranReadAyahEntity
import com.arshadshah.nimaz.data.local.user.QuranReadingDao
import com.arshadshah.nimaz.domain.model.QuranReadAyah
import com.arshadshah.nimaz.domain.repository.QuranReadingRepository
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class QuranReadingRepositoryImpl @Inject constructor(
    private val dao: QuranReadingDao,
    private val clock: Clock,
) : QuranReadingRepository {

    override suspend fun recordReading(date: Long, ayahs: List<QuranReadAyah>, seconds: Long) {
        val now = clock.millis()
        if (ayahs.isNotEmpty()) {
            dao.insertReadAyahs(
                ayahs.map {
                    QuranReadAyahEntity(
                        date = date,
                        ayahId = it.ayahId,
                        surah = it.surah,
                        page = it.page,
                        readAt = now,
                        updatedAt = now,
                    )
                }
            )
        }
        if (seconds > 0) dao.addSeconds(date, seconds, now)
    }
}
