package com.arshadshah.nimaz.data.audio

import com.arshadshah.nimaz.domain.model.RecitationRepeat
import com.arshadshah.nimaz.domain.repository.AyahAudioItem
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * The repeat rules, fed the same sequence of events the player produces.
 *
 * When a verse ends under "repeat 3 times" the manager seeks back to it. That seek is itself a
 * transition the player reports, and it used to look like the reader moving by hand, which
 * reset the count — so the count never reached 3 and the verse repeated forever (Q2).
 *
 * The last verse of a playlist never produces a transition at all: the player just stops. So a
 * repeat on the last verse, or a range ending on it, played once and finished (Q3).
 */
class RecitationRepeatCounterTest {

    private fun playlist(count: Int, surah: Int = 1, firstAyah: Int = 1) =
        (0 until count).map {
            AyahAudioItem(
                ayahGlobalId = 1000 * surah + firstAyah + it,
                surahNumber = surah,
                ayahNumber = firstAyah + it,
            )
        }

    @Test
    fun `repeat 3 times plays the verse three times and then carries on`() {
        val counter = RecitationRepeatCounter()
        val items = playlist(5)
        val decisions = mutableListOf<Int?>()

        repeat(3) {
            // The verse at index 1 ends on its own…
            val jump = counter.onVerseFinished(RecitationRepeat.Ayah(3), 1, items)
            decisions += jump
            // …and the manager's own seek back is reported as a transition to the same verse.
            if (jump != null) counter.onMovedByHand(jump)
        }

        assertThat(decisions).containsExactly(1, 1, null).inOrder()
    }

    @Test
    fun `moving to another verse by hand starts the count again`() {
        val counter = RecitationRepeatCounter()
        val items = playlist(5)

        counter.onVerseFinished(RecitationRepeat.Ayah(3), 1, items)
        counter.onMovedByHand(1)
        // The reader taps next: verse 2 should get its own three plays.
        counter.onMovedByHand(2)

        assertThat(counter.onVerseFinished(RecitationRepeat.Ayah(3), 2, items))
            .isEqualTo(2)
        counter.onMovedByHand(2)
        assertThat(counter.onVerseFinished(RecitationRepeat.Ayah(3), 2, items))
            .isEqualTo(2)
        counter.onMovedByHand(2)
        assertThat(counter.onVerseFinished(RecitationRepeat.Ayah(3), 2, items))
            .isNull()
    }

    @Test
    fun `repeating the last verse repeats it`() {
        val counter = RecitationRepeatCounter()
        val items = playlist(7)

        val first = counter.onVerseFinished(RecitationRepeat.Ayah(2), 6, items)
        assertThat(first).isEqualTo(6)
        counter.onMovedByHand(6)
        assertThat(counter.onVerseFinished(RecitationRepeat.Ayah(2), 6, items)).isNull()
    }

    @Test
    fun `a range that ends on the last verse goes back to its start`() {
        val counter = RecitationRepeatCounter()
        val items = playlist(7)

        assertThat(counter.onVerseFinished(RecitationRepeat.Range(1, 7), 6, items))
            .isEqualTo(0)
    }

    @Test
    fun `a range finds its verses by number, not by position`() {
        // A playlist that is missing a verse (a failed download) or does not start at verse 1
        // (a juz) must still loop the verses the reader chose.
        val counter = RecitationRepeatCounter()
        val items = playlist(10, surah = 4, firstAyah = 24)

        // Verses 26..28 are indices 2..4 here.
        assertThat(counter.onVerseFinished(RecitationRepeat.Range(26, 28), 4, items))
            .isEqualTo(2)
        assertThat(counter.onVerseFinished(RecitationRepeat.Range(26, 28), 3, items))
            .isNull()
    }

    @Test
    fun `off and surah never jump`() {
        val counter = RecitationRepeatCounter()
        val items = playlist(3)

        assertThat(counter.onVerseFinished(RecitationRepeat.Off, 2, items)).isNull()
        assertThat(counter.onVerseFinished(RecitationRepeat.Surah, 1, items)).isNull()
    }
}
