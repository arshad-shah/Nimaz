package com.arshadshah.nimaz.domain.reading

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * The reading log's honesty, rule by rule: a verse counts as read only after enough foreground
 * time on screen, spent in reading order — never because it scrolled past.
 */
class QuranReadingDetectorTest {

    private val detector = QuranReadingDetector()

    /** 100 letters: 6 s at 60 ms a letter. */
    private fun ayah(id: Int, letters: Int = 100) = VisibleAyah(id = id, surah = 2, page = 3, letters = letters)

    @Test
    fun `a fling credits nothing`() {
        var t = 0L
        val credited = (1..40).flatMap { id ->
            val credit = detector.onVisible(listOf(ayah(id), ayah(id + 1)), t)
            t += 300
            credit.ayahs
        } + detector.onPause(t).ayahs

        assertThat(credited).isEmpty()
    }

    @Test
    fun `a verse is read once it has been on screen long enough for its letters`() {
        detector.onVisible(listOf(ayah(1)), 0)

        assertThat(detector.onVisible(listOf(ayah(1)), 5_999).ayahs).isEmpty()
        assertThat(detector.onVisible(listOf(ayah(1)), 6_000).ayahs.map { it.id }).containsExactly(1)
    }

    @Test
    fun `a short verse still needs the minimum dwell`() {
        detector.onVisible(listOf(ayah(1, letters = 5)), 0)

        assertThat(detector.onVisible(emptyList(), 1_499).ayahs).isEmpty()
        detector.onVisible(listOf(ayah(1, letters = 5)), 2_000)
        assertThat(detector.onPause(2_001).ayahs.map { it.id }).containsExactly(1)
    }

    @Test
    fun `time on a screen of several verses is spent on them in reading order`() {
        val page = listOf(ayah(1), ayah(2), ayah(3))
        detector.onVisible(page, 0)

        // 13 s: verse 1 (6 s) and verse 2 (6 s) are read, verse 3 has 1 s of its 6.
        assertThat(detector.onPause(13_000).ayahs.map { it.id }).containsExactly(1, 2).inOrder()

        detector.onResume(20_000)
        assertThat(detector.onPause(25_000).ayahs.map { it.id }).containsExactly(3)
    }

    @Test
    fun `time is not counted while paused`() {
        detector.onVisible(listOf(ayah(1)), 0)
        detector.onPause(1_000)

        // An hour in another app, then back for a moment.
        detector.onResume(3_601_000)
        val credit = detector.onPause(3_602_000)

        assertThat(credit.ayahs).isEmpty()
        assertThat(credit.activeMillis).isEqualTo(1_000)
    }

    @Test
    fun `one unchanged screen counts for at most five minutes`() {
        detector.onVisible(listOf(ayah(1)), 0)

        val credit = detector.onPause(8 * 60 * 60_000L)

        assertThat(credit.activeMillis).isEqualTo(QuranReadingDetector.IDLE_CAP_MILLIS)
        assertThat(credit.ayahs.map { it.id }).containsExactly(1)
    }

    @Test
    fun `an empty screen counts no time`() {
        detector.onVisible(emptyList(), 0)

        assertThat(detector.onPause(60_000).activeMillis).isEqualTo(0)
    }

    @Test
    fun `a verse is credited once a day, and again after the day changes`() {
        detector.onVisible(listOf(ayah(1)), 0)
        assertThat(detector.onVisible(listOf(ayah(1)), 7_000).ayahs).hasSize(1)
        assertThat(detector.onVisible(listOf(ayah(1)), 20_000).ayahs).isEmpty()

        detector.startNewDay()

        assertThat(detector.onVisible(listOf(ayah(1)), 27_000).ayahs).hasSize(1)
    }

    @Test
    fun `progress on a partly read verse survives scrolling away and back`() {
        detector.onVisible(listOf(ayah(1)), 0)
        detector.onVisible(listOf(ayah(2)), 4_000) // 4 s of verse 1's 6
        detector.onVisible(listOf(ayah(1)), 4_500) // 0.5 s of verse 2

        assertThat(detector.onPause(6_500).ayahs.map { it.id }).containsExactly(1)
    }

    @Test
    fun `letters are the Arabic letters only, without harakat, marks or spaces`() {
        // بِسْمِ ٱللَّهِ — ب س م ٱ ل ل ه
        assertThat(QuranReadingDetector.arabicLetterCount("بِسْمِ ٱللَّهِ")).isEqualTo(7)
        assertThat(QuranReadingDetector.arabicLetterCount("١٢٣ ۝")).isEqualTo(0)
    }
}
