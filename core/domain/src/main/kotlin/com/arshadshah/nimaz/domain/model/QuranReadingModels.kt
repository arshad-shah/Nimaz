package com.arshadshah.nimaz.domain.model

/** A verse read on a day, as the reading log stores it. */
data class QuranReadAyah(
    val ayahId: Int,
    val surah: Int,
    val page: Int,
)
