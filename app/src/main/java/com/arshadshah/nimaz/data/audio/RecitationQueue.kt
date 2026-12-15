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
 * one and the few it buffers ahead. Until then a verse is **estimated**, so the whole-surah
 * scrubber has a plausible length from the first verse and tightens as the sitting goes on. With
 * nothing known yet the total is 0, which callers read as "fall back to the current item's own
 * duration".
 *
 * The estimate is the reciter's **pace times the verse's length**: the milliseconds per letter of
 * the verses already loaded, applied to each unloaded verse's Arabic text ([weights]). It used to
 * be the plain mean of the loaded verses, and since verses range from a few words to a page,
 * "time left" climbed mid-recitation whenever a long verse loaded and dragged the mean up (#714).
 * A verse whose length is unknown (weight 0), or a playlist built without weights, falls back to
 * that mean.
 *
 * @param weights each verse's Arabic text length, index for index; `null` when not known.
 */
internal class PlaylistDurations(val size: Int, private val weights: IntArray? = null) {
    private val known = LongArray(size) { UNKNOWN }

    private fun weightOf(index: Int): Int =
        weights?.getOrNull(index)?.coerceAtLeast(0) ?: 0

    /** Record a verse's real duration; ignores unknown/non-positive values and bad indices. */
    fun record(index: Int, durationMs: Long) {
        if (index !in 0 until size || durationMs <= 0L) return
        known[index] = durationMs
    }

    fun isKnown(index: Int): Boolean = index in 0 until size && known[index] != UNKNOWN

    /** What the estimate is built from, worked out once per question rather than per verse. */
    private class Pace(val mean: Long, val msPerUnit: Double?)

    private fun pace(): Pace {
        var sum = 0L
        var count = 0
        var weightedSum = 0L
        var weightTotal = 0L
        for (i in 0 until size) {
            val d = known[i]
            if (d == UNKNOWN) continue
            sum += d
            count++
            val w = weightOf(i)
            if (w > 0) { weightedSum += d; weightTotal += w }
        }
        val mean = if (count == 0) 0L else sum / count
        val msPerUnit = if (weightTotal > 0) weightedSum.toDouble() / weightTotal else null
        return Pace(mean, msPerUnit)
    }

    private fun estimateOf(index: Int, pace: Pace): Long {
        val w = weightOf(index)
        val rate = pace.msPerUnit
        return if (w > 0 && rate != null) Math.round(rate * w) else pace.mean
    }

    private fun durationOf(index: Int, pace: Pace): Long =
        known[index].takeIf { it != UNKNOWN } ?: estimateOf(index, pace)

    /** The real duration of [index] if loaded, else the estimate. */
    fun of(index: Int): Long {
        if (index !in 0 until size) return 0L
        return durationOf(index, pace())
    }

    fun total(): Long {
        val pace = pace()
        if (pace.mean == 0L) return 0L
        var sum = 0L
        for (i in 0 until size) sum += durationOf(i, pace)
        return sum
    }

    /** Where verse [index] starts, in whole-playlist milliseconds. */
    fun startOf(index: Int): Long {
        val pace = pace()
        var sum = 0L
        for (i in 0 until index.coerceIn(0, size)) sum += durationOf(i, pace)
        return sum
    }

    /**
     * The verse and offset that whole-playlist position [totalMs] falls in, or `null` when
     * nothing is known yet. Past the end lands on the last verse's end.
     */
    fun locate(totalMs: Long): Pair<Int, Long>? {
        if (size == 0 || total() <= 0L) return null
        val pace = pace()
        var cumulative = 0L
        for (i in 0 until size) {
            val d = durationOf(i, pace)
            if (d <= 0L) continue
            if (cumulative + d > totalMs) return i to (totalMs - cumulative).coerceAtLeast(0L)
            cumulative += d
        }
        return (size - 1) to durationOf(size - 1, pace)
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
