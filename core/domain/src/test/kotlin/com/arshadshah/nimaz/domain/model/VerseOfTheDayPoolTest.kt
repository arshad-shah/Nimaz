package com.arshadshah.nimaz.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class VerseOfTheDayPoolTest {

    @Test
    fun `the surah table covers the whole Quran`() {
        assertThat(VerseOfTheDayPool.SURAH_AYAH_COUNTS).hasSize(114)
        assertThat(VerseOfTheDayPool.SURAH_AYAH_COUNTS.sum()).isEqualTo(6236)
    }

    @Test
    fun `references map onto the global ids the database uses`() {
        assertThat(VerseOfTheDayPool.ayahId(1, 1)).isEqualTo(1)
        assertThat(VerseOfTheDayPool.ayahId(2, 255)).isEqualTo(262) // Ayat al-Kursi: 7 + 255
        assertThat(VerseOfTheDayPool.ayahId(114, 6)).isEqualTo(6236)
    }

    @Test
    fun `every pooled verse exists and none repeats`() {
        // `ayahId` throws on a reference past a surah's end, so building the list checks them all.
        val ids = VerseOfTheDayPool.ayahIds
        assertThat(ids).containsNoDuplicates()
        assertThat(ids.all { it in 1..6236 }).isTrue()
    }

    /** The verse that started it (#774): words to Iblis, offered as a Saturday's verse. */
    @Test
    fun `the pool does not walk into passages like 17_63`() {
        assertThat(VerseOfTheDayPool.references).doesNotContain(17 to 63)
    }
}
