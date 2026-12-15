package com.arshadshah.nimaz.domain.usecase

import com.arshadshah.nimaz.domain.model.QuranReadAyah
import com.arshadshah.nimaz.domain.repository.QuranReadingRepository
import javax.inject.Inject

data class QuranReadingUseCases(
    val recordReading: RecordQuranReadingUseCase,
)

class RecordQuranReadingUseCase @Inject constructor(private val repository: QuranReadingRepository) {
    suspend operator fun invoke(date: Long, ayahs: List<QuranReadAyah>, seconds: Long) {
        if (ayahs.isEmpty() && seconds <= 0) return
        repository.recordReading(date, ayahs, seconds.coerceAtLeast(0))
    }
}
