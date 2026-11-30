package com.arshadshah.nimaz.data.audio

import com.arshadshah.nimaz.domain.model.RecitationRepeat
import com.arshadshah.nimaz.domain.repository.AyahAudioItem

/**
 * Decides, each time a verse finishes, whether to say it again, go back to the start of a range,
 * or carry on.
 *
 * Pulled out of `QuranAudioManager` so the rule can be driven without an ExoPlayer: the player
 * only tells us *that* a verse ended, and everything else is here.
 */
internal class RecitationRepeatCounter {

    /** The playlist index being repeated, or -1 when nothing is being counted. */
    private var countedIndex = -1

    /** How many times [countedIndex] has been played to the end. */
    private var playsDone = 0

    fun reset() {
        countedIndex = -1
        playsDone = 0
    }

    /**
     * The verse at [finishedIndex] played to its end — whether the player then moved on to the
     * next item or, at the end of the playlist, stopped. The answer is the same either way; the
     * difference is only in how the manager hears about it.
     *
     * Returns the playlist index to jump to, or null to carry on as normal.
     */
    fun onVerseFinished(
        repeat: RecitationRepeat,
        finishedIndex: Int,
        playlist: List<AyahAudioItem>,
    ): Int? = when (repeat) {
        is RecitationRepeat.Ayah -> {
            if (countedIndex != finishedIndex) {
                countedIndex = finishedIndex
                playsDone = 0
            }
            playsDone += 1
            if (playsDone < repeat.times) {
                finishedIndex
            } else {
                reset()
                null
            }
        }

        is RecitationRepeat.Range -> rangeJump(repeat, finishedIndex, playlist)

        // Surah repeat is ExoPlayer's own REPEAT_MODE_ALL, which never reaches the end.
        RecitationRepeat.Off, RecitationRepeat.Surah -> null
    }

    /**
     * Where a range goes back to once [finishedIndex] reaches its last verse.
     *
     * The range's verses are looked up by number in the surah being played, not by position:
     * a playlist missing a verse that failed to download, or one that starts mid-surah (a juz),
     * would otherwise loop the wrong verses.
     */
    private fun rangeJump(
        repeat: RecitationRepeat.Range,
        finishedIndex: Int,
        playlist: List<AyahAudioItem>,
    ): Int? {
        val finished = playlist.getOrNull(finishedIndex) ?: return null
        val surah = finished.surahNumber
        fun indexOf(ayah: Int): Int? = playlist.indexOfFirst {
            it.surahNumber == surah && it.ayahNumber == ayah
        }.takeIf { it >= 0 }
        val fromIndex = indexOf(repeat.fromAyah)
            ?: playlist.indexOfFirst { it.surahNumber == surah && it.ayahNumber > repeat.fromAyah }
                .takeIf { it >= 0 }
            ?: return null
        val toIndex = indexOf(repeat.toAyah)
            ?: playlist.indexOfLast { it.surahNumber == surah && it.ayahNumber < repeat.toAyah }
                .takeIf { it >= 0 }
            ?: return null
        return if (finished.ayahNumber >= playlist[toIndex].ayahNumber) fromIndex else null
    }

    /**
     * The player moved to [newIndex] because something other than a verse ending moved it.
     *
     * The manager's own jump back to the verse being repeated arrives here too, as a seek to
     * the same index — which is why only a move to a *different* verse starts the count again.
     */
    fun onMovedByHand(newIndex: Int) {
        if (newIndex != countedIndex) reset()
    }
}
