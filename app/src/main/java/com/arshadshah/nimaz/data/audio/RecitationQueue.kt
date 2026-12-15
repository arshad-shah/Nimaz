package com.arshadshah.nimaz.data.audio

import java.io.File

/*
 * The pure parts of the streamed Quran playlist (#714), pulled out of `QuranAudioManager` so they
 * can be tested without an ExoPlayer: which URI each verse plays from, how long the playlist is
 * believed to be before every verse has loaded, and what a verse that will not load does to the
 * rest of the sitting.
 */

/** The CDN file for one ayah in one reciter's edition. */
internal fun ayahAudioUrl(bitrate: Int, cdnId: String, ayahGlobalId: Int): String =
    "https://cdn.islamic.network/quran/audio/$bitrate/$cdnId/$ayahGlobalId.mp3"

/**
 * Where one verse plays from: the file an earlier build downloaded, if it is there and not
 * empty, otherwise the CDN URL (which the player streams through its cache).
 *
 * The local file wins because it is the one source that is certainly offline. Only the finished
 * name counts — a `.part` left by a cancelled download of an older build never matches.
 */
internal fun recitationUri(localFile: File, remoteUrl: String): String =
    if (localFile.isFile && localFile.length() > 0L) localFile.toURI().toString() else remoteUrl

/**
 * Per-verse durations for a playlist whose verses load one at a time.
 *
 * Downloading everything first meant every duration could be read off the files before the first
 * note. Streaming means a verse's length is known only once ExoPlayer has loaded it — the playing
 * one and the few it buffers ahead. Until then a verse is **estimated** as the mean of the ones
 * that are known, so the whole-surah scrubber has a plausible length from the first verse and
 * tightens as the sitting goes on. With nothing known yet the total is 0, which callers read as
 * "fall back to the current item's own duration".
 */
internal class PlaylistDurations(val size: Int) {
    private val known = LongArray(size) { UNKNOWN }

    /** Record a verse's real duration; ignores unknown/non-positive values and bad indices. */
    fun record(index: Int, durationMs: Long) {
        if (index !in 0 until size || durationMs <= 0L) return
        known[index] = durationMs
    }

    fun isKnown(index: Int): Boolean = index in 0 until size && known[index] != UNKNOWN

    private fun estimate(): Long {
        var sum = 0L
        var count = 0
        for (d in known) if (d != UNKNOWN) { sum += d; count++ }
        return if (count == 0) 0L else sum / count
    }

    /** The real duration of [index] if loaded, else the estimate. */
    fun of(index: Int): Long {
        if (index !in 0 until size) return 0L
        return known[index].takeIf { it != UNKNOWN } ?: estimate()
    }

    fun total(): Long {
        val est = estimate()
        var sum = 0L
        for (d in known) sum += if (d != UNKNOWN) d else est
        return sum
    }

    /** Where verse [index] starts, in whole-playlist milliseconds. */
    fun startOf(index: Int): Long {
        val est = estimate()
        var sum = 0L
        for (i in 0 until index.coerceIn(0, size)) sum += known[i].takeIf { it != UNKNOWN } ?: est
        return sum
    }

    /**
     * The verse and offset that whole-playlist position [totalMs] falls in, or `null` when
     * nothing is known yet. Past the end lands on the last verse's end.
     */
    fun locate(totalMs: Long): Pair<Int, Long>? {
        if (size == 0 || total() <= 0L) return null
        var cumulative = 0L
        for (i in 0 until size) {
            val d = of(i)
            if (d <= 0L) continue
            if (cumulative + d > totalMs) return i to (totalMs - cumulative).coerceAtLeast(0L)
            cumulative += d
        }
        return (size - 1) to of(size - 1)
    }

    private companion object {
        const val UNKNOWN = -1L
    }
}

/**
 * What a verse that would not load does to the rest of the sitting.
 *
 * Before #714 a verse whose download failed three times was dropped from the queue without a
 * word, so the reader heard verse 5 and then verse 7. Now the failure is reported, and the
 * playlist either moves past it or stops, by this rule:
 *
 * - one bad verse in a working session is **skipped**, and said to be — a missing file on the
 *   CDN should not end a recitation of Al-Baqarah;
 * - [MAX_CONSECUTIVE_FAILURES] in a row is not a bad verse, it is no connection, and skipping
 *   would race through the whole surah failing each one — so it **halts**, paused on the verse
 *   that failed, for the reader to retry with play;
 * - the last verse of the playlist has nothing to skip to, so it halts too.
 */
internal object RecitationFailurePolicy {
    const val MAX_CONSECUTIVE_FAILURES = 3

    sealed interface Decision {
        data class SkipTo(val index: Int) : Decision
        data object Halt : Decision
    }

    /**
     * @param failedIndex the playlist index of the verse that failed.
     * @param consecutiveFailures failures since a verse last played, **including** this one.
     */
    fun decide(failedIndex: Int, playlistSize: Int, consecutiveFailures: Int): Decision = when {
        consecutiveFailures >= MAX_CONSECUTIVE_FAILURES -> Decision.Halt
        failedIndex < 0 || failedIndex >= playlistSize - 1 -> Decision.Halt
        else -> Decision.SkipTo(failedIndex + 1)
    }
}
