package com.arshadshah.nimaz.data.audio

import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * The pure half of the streamed Quran playlist (#714): which URI a verse plays from, how long a
 * playlist is believed to be before its verses have loaded, and what a verse that will not load
 * does to the rest of the sitting. None of it needs a player, so none of it gets one.
 */
class RecitationQueueTest {

    @get:Rule
    val tmp = TemporaryFolder()

    // ── Where a verse plays from ────────────────────────────────────────────────

    @Test
    fun `the CDN URL names the bitrate, the edition and the verse`() {
        assertThat(ayahAudioUrl(bitrate = 64, cdnId = "ar.abdurrahmaansudais", ayahGlobalId = 262))
            .isEqualTo("https://cdn.islamic.network/quran/audio/64/ar.abdurrahmaansudais/262.mp3")
    }

    @Test
    fun `a verse an older build downloaded plays from disk`() {
        val file = tmp.newFile("ayah_1.mp3").apply { writeBytes(ByteArray(32)) }

        val uri = recitationUri(file, "https://cdn.example/1.mp3")

        assertThat(uri).startsWith("file:")
        assertThat(uri).endsWith("ayah_1.mp3")
    }

    @Test
    fun `a verse with no file on disk is streamed`() {
        val missing = tmp.root.resolve("ayah_2.mp3")

        assertThat(recitationUri(missing, "https://cdn.example/2.mp3"))
            .isEqualTo("https://cdn.example/2.mp3")
    }

    @Test
    fun `an empty file is not a downloaded verse`() {
        // A zero-byte file is a download that never wrote anything; playing it is silence.
        val empty = tmp.newFile("ayah_3.mp3")

        assertThat(recitationUri(empty, "https://cdn.example/3.mp3"))
            .isEqualTo("https://cdn.example/3.mp3")
    }

    @Test
    fun `a directory where a verse should be is not a verse`() {
        val dir = tmp.newFolder("ayah_4.mp3")

        assertThat(recitationUri(dir, "https://cdn.example/4.mp3"))
            .isEqualTo("https://cdn.example/4.mp3")
    }

    // ── How long the playlist is ────────────────────────────────────────────────

    @Test
    fun `nothing loaded means no total, so the caller falls back to the item's own`() {
        val durations = PlaylistDurations(5)

        assertThat(durations.total()).isEqualTo(0L)
        assertThat(durations.locate(1_000)).isNull()
    }

    @Test
    fun `unloaded verses are estimated as the mean of the loaded ones`() {
        val durations = PlaylistDurations(4)
        durations.record(0, 10_000)
        durations.record(1, 20_000)

        assertThat(durations.of(2)).isEqualTo(15_000)
        assertThat(durations.total()).isEqualTo(10_000 + 20_000 + 15_000 + 15_000)
    }

    @Test
    fun `with verse lengths known, an unloaded verse is estimated from the reciter's pace`() {
        // Al-Baqarah's verses run from a few words to a page. Estimating each unloaded one as
        // the mean of those loaded made "time left" climb mid-recitation (#714): a long verse
        // loading raised the mean, and every unloaded verse with it.
        val durations = PlaylistDurations(size = 3, weights = intArrayOf(10, 30, 20))
        durations.record(0, 1_000) // 100 ms a letter, at this reciter's pace

        assertThat(durations.of(1)).isEqualTo(3_000)
        assertThat(durations.of(2)).isEqualTo(2_000)
        assertThat(durations.total()).isEqualTo(6_000)
    }

    @Test
    fun `time left barely moves when a long verse finishes loading`() {
        val weights = intArrayOf(10, 10, 40, 10)
        val weighted = PlaylistDurations(size = 4, weights = weights)
        val meanOnly = PlaylistDurations(size = 4)
        listOf(weighted, meanOnly).forEach { it.record(0, 1_000); it.record(1, 1_000) }
        val weightedBefore = weighted.total()
        val meanBefore = meanOnly.total()

        // The long verse loads, close to what its length predicted.
        listOf(weighted, meanOnly).forEach { it.record(2, 4_100) }

        // The weighted total moves by about the 100 ms the prediction was off by (a little more:
        // the pace itself is refined, which nudges the verse still unloaded)...
        assertThat(weighted.total() - weightedBefore).isIn(com.google.common.collect.Range.closed(100L, 200L))
        // ...where the mean jumped by more than three seconds.
        assertThat(meanOnly.total() - meanBefore).isGreaterThan(3_000)
    }

    @Test
    fun `a verse with no known length falls back to the mean`() {
        val durations = PlaylistDurations(size = 3, weights = intArrayOf(10, 0, 20))
        durations.record(0, 1_000)
        durations.record(2, 2_000)

        assertThat(durations.of(1)).isEqualTo(1_500)
    }

    @Test
    fun `a loaded verse's real length replaces its estimate`() {
        val durations = PlaylistDurations(3)
        durations.record(0, 10_000)
        assertThat(durations.of(2)).isEqualTo(10_000)

        durations.record(2, 4_000)

        assertThat(durations.isKnown(2)).isTrue()
        assertThat(durations.of(2)).isEqualTo(4_000)
    }

    @Test
    fun `unknown and out-of-range durations are ignored`() {
        val durations = PlaylistDurations(2)
        durations.record(0, -9_223_372_036_854_775_807L) // C.TIME_UNSET
        durations.record(0, 0L)
        durations.record(7, 5_000)

        assertThat(durations.isKnown(0)).isFalse()
        assertThat(durations.total()).isEqualTo(0L)
    }

    @Test
    fun `a verse starts where the ones before it end`() {
        val durations = PlaylistDurations(3)
        durations.record(0, 5_000)
        durations.record(1, 7_000)
        durations.record(2, 3_000)

        assertThat(durations.startOf(0)).isEqualTo(0)
        assertThat(durations.startOf(2)).isEqualTo(12_000)
    }

    @Test
    fun `a whole-playlist position resolves to a verse and an offset`() {
        val durations = PlaylistDurations(3)
        durations.record(0, 5_000)
        durations.record(1, 7_000)
        durations.record(2, 3_000)

        assertThat(durations.locate(0)).isEqualTo(0 to 0L)
        assertThat(durations.locate(6_000)).isEqualTo(1 to 1_000L)
        assertThat(durations.locate(12_500)).isEqualTo(2 to 500L)
    }

    @Test
    fun `a position past the end lands on the end of the last verse`() {
        val durations = PlaylistDurations(2)
        durations.record(0, 5_000)
        durations.record(1, 5_000)

        assertThat(durations.locate(99_000)).isEqualTo(1 to 5_000L)
    }

    // ── A verse that will not load ──────────────────────────────────────────────

    @Test
    fun `one bad verse mid-surah is skipped, not the end of the recitation`() {
        assertThat(
            RecitationFailurePolicy.decide(failedIndex = 4, playlistSize = 7, consecutiveFailures = 1)
        ).isEqualTo(RecitationFailurePolicy.Decision.SkipTo(5))
    }

    @Test
    fun `failures in a row are no connection, so playback stops rather than racing through`() {
        assertThat(
            RecitationFailurePolicy.decide(
                failedIndex = 4,
                playlistSize = 286,
                consecutiveFailures = RecitationFailurePolicy.MAX_CONSECUTIVE_FAILURES,
            )
        ).isEqualTo(RecitationFailurePolicy.Decision.Halt)
    }

    @Test
    fun `the last verse has nothing to skip to`() {
        assertThat(
            RecitationFailurePolicy.decide(failedIndex = 6, playlistSize = 7, consecutiveFailures = 1)
        ).isEqualTo(RecitationFailurePolicy.Decision.Halt)
    }

    @Test
    fun `a single verse played alone halts when it fails`() {
        assertThat(
            RecitationFailurePolicy.decide(failedIndex = 0, playlistSize = 1, consecutiveFailures = 1)
        ).isEqualTo(RecitationFailurePolicy.Decision.Halt)
    }
}
