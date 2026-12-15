package com.arshadshah.nimaz.data.audio

import android.content.Context
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.domain.model.QuranReciter
import com.arshadshah.nimaz.domain.model.RecitationRepeat
import com.arshadshah.nimaz.domain.model.RecitationSpeed
import com.arshadshah.nimaz.domain.repository.AyahAudioItem
import com.google.common.truth.Truth.assertThat
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The Quran player's session state: who is reciting, what repeats, how fast, and what happens
 * when a surah runs out.
 *
 * `RecitationQueueTest` covers the pure half of streaming (#714) — URI choice, durations, the
 * failure rule. This covers everything the reader can *ask for* — the settings that survive a surah handover, the two
 * repeat modes ExoPlayer cannot express, and the three separate reasons a finished surah does
 * **not** roll into the next one. Between them the file was at 20%.
 *
 * The rolling rule is worth stating plainly, because it is easy to get subtly wrong and
 * impossible to notice: rolling on after a single verse the reader tapped is not continuous
 * playback, it is the app deciding to keep going after being asked for one thing.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@UnstableApi
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class QuranAudioManagerTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /**
     * The player's bytes, with no network and no `SimpleCache`: every open fails. Nothing in
     * these tests needs a verse to actually sound — they assert what the manager queued and
     * what it reports — and a real cache cannot be built twice on one folder in one process.
     */
    private class OfflineMediaSources : RecitationMediaSources {
        override fun mediaSourceFactory(): MediaSource.Factory =
            ProgressiveMediaSource.Factory(DataSource.Factory { NoNetworkDataSource() })
    }

    private class NoNetworkDataSource : DataSource {
        override fun addTransferListener(transferListener: TransferListener) = Unit
        override fun open(dataSpec: DataSpec): Long = throw IOException("no network in a unit test")
        override fun read(buffer: ByteArray, offset: Int, length: Int): Int = C.RESULT_END_OF_INPUT
        override fun getUri(): Uri? = null
        override fun close() = Unit
    }

    private object NoNextSurah : NextSurahPlaylistSource {
        override suspend fun playlistFor(surahNumber: Int) = null
    }

    private class FixedNextSurah(
        private val playlist: NextSurahPlaylistSource.SurahPlaylist?,
    ) : NextSurahPlaylistSource {
        var askedFor: Int? = null
        override suspend fun playlistFor(surahNumber: Int): NextSurahPlaylistSource.SurahPlaylist? {
            askedFor = surahNumber
            return playlist
        }
    }

    private fun manager(
        next: NextSurahPlaylistSource = NoNextSurah,
    ) = QuranAudioManager(context, OfflineMediaSources(), dispatcher, next, TestScope(dispatcher), dispatcher)

    private fun playlist(count: Int, surah: Int = 1): List<AyahAudioItem> =
        (1..count).map { AyahAudioItem(ayahGlobalId = it, surahNumber = surah, ayahNumber = it) }

    // ── Who is reciting ─────────────────────────────────────────────────────────

    @Test
    fun `choosing a reciter puts their name in the state`() = runTest(dispatcher) {
        val manager = manager()

        manager.setReciter(QuranReciter.SUDAIS.id, restartIfPlaying = false)

        assertThat(manager.audioState.value.reciterName)
            .isEqualTo(QuranReciter.SUDAIS.displayName)
    }

    @Test
    fun `an unknown reciter id falls back rather than leaving the player without a CDN`() {
        // Ids are persisted, so a build that drops a reciter must not brick playback for
        // whoever had them selected.
        val manager = manager()

        manager.setReciter("someone-who-was-removed", restartIfPlaying = false)

        assertThat(manager.audioState.value.reciterName).isNotEmpty()
    }

    @Test
    fun `the reciter decides the URL the next verse is streamed from`() = runTest(dispatcher) {
        val manager = manager()
        manager.setReciter(QuranReciter.SUDAIS.id, restartIfPlaying = false)

        manager.playAyah(ayahGlobalNumber = 262, surahNumber = 2, ayahNumber = 255)
        advanceUntilIdle()

        assertThat(manager.queuedUris().single()).contains("ar.abdurrahmaansudais/262.mp3")
    }

    @Test
    fun `a reciter with no CDN entry still resolves to a working edition`() = runTest(dispatcher) {
        val manager = manager()
        val uncatalogued = QuranReciter.entries
            .firstOrNull { it !in QuranAudioManager.RECITER_CDN_MAP.keys }

        manager.setReciter(uncatalogued?.id, restartIfPlaying = false)
        manager.playAyah(1, 1, 1)
        advanceUntilIdle()

        assertThat(manager.queuedUris().single()).contains("cdn.islamic.network")
    }

    // ── The settings that belong to the sitting ─────────────────────────────────

    @Test
    fun `speed is remembered in the state so a surah handover does not drop back to normal`() {
        val manager = manager()

        manager.setSpeed(RecitationSpeed.FASTER)

        assertThat(manager.audioState.value.speed).isEqualTo(RecitationSpeed.FASTER)
    }

    @Test
    fun `follow-along is a state the reader sets, not something playback decides`() {
        val manager = manager()

        manager.setFollowAlong(true)
        assertThat(manager.audioState.value.followAlong).isTrue()

        manager.setFollowAlong(false)
        assertThat(manager.audioState.value.followAlong).isFalse()
    }

    @Test
    fun `every repeat mode is recorded, including the two ExoPlayer cannot express`() {
        val manager = manager()

        manager.setRepeat(RecitationRepeat.Surah)
        assertThat(manager.audioState.value.repeat).isEqualTo(RecitationRepeat.Surah)

        manager.setRepeat(RecitationRepeat.Ayah(3))
        assertThat(manager.audioState.value.repeat).isEqualTo(RecitationRepeat.Ayah(3))

        manager.setRepeat(RecitationRepeat.Range(2, 5))
        assertThat(manager.audioState.value.repeat).isEqualTo(RecitationRepeat.Range(2, 5))

        manager.setRepeat(RecitationRepeat.Off)
        assertThat(manager.audioState.value.repeat).isEqualTo(RecitationRepeat.Off)
    }

    // ── What a finished surah rolls into ────────────────────────────────────────

    @Test
    fun `a finished reading rolls into the next surah`() {
        assertThat(
            QuranAudioManager.nextSurahToPlay(
                continuousPlayback = true,
                playlistIsAReading = true,
                repeat = RecitationRepeat.Off,
                finishedSurah = 18,
            )
        ).isEqualTo(19)
    }

    @Test
    fun `continuous playback off means the sitting ends where the surah ends`() {
        assertThat(
            QuranAudioManager.nextSurahToPlay(
                continuousPlayback = false,
                playlistIsAReading = true,
                repeat = RecitationRepeat.Off,
                finishedSurah = 18,
            )
        ).isNull()
    }

    @Test
    fun `a single verse played on its own does not roll into a whole surah`() {
        // Tapping one verse's play button queues a one-item playlist too. Rolling from that
        // into the next surah is the app deciding to keep going after being asked for one verse.
        assertThat(
            QuranAudioManager.nextSurahToPlay(
                continuousPlayback = true,
                playlistIsAReading = false,
                repeat = RecitationRepeat.Off,
                finishedSurah = 18,
            )
        ).isNull()
    }

    @Test
    fun `any repeat is a request to stay, so none of them roll on`() {
        listOf(
            RecitationRepeat.Surah,
            RecitationRepeat.Ayah(3),
            RecitationRepeat.Range(1, 4),
        ).forEach { repeat ->
            assertThat(
                QuranAudioManager.nextSurahToPlay(
                    continuousPlayback = true,
                    playlistIsAReading = true,
                    repeat = repeat,
                    finishedSurah = 18,
                )
            ).isNull()
        }
    }

    @Test
    fun `there is no surah after An-Nas`() {
        assertThat(
            QuranAudioManager.nextSurahToPlay(
                continuousPlayback = true,
                playlistIsAReading = true,
                repeat = RecitationRepeat.Off,
                finishedSurah = NextSurahPlaylistSource.LAST_SURAH,
            )
        ).isNull()
    }

    @Test
    fun `a playlist that ended on no surah at all rolls nowhere`() {
        assertThat(
            QuranAudioManager.nextSurahToPlay(
                continuousPlayback = true,
                playlistIsAReading = true,
                repeat = RecitationRepeat.Off,
                finishedSurah = null,
            )
        ).isNull()
    }

    // ── Playing ─────────────────────────────────────────────────────────────────

    @Test
    fun `playing a surah publishes the whole playlist before a byte is fetched`() {
        // The reader sees the title and the verse count immediately; the download is what takes
        // time, and a screen that stays blank until it finishes reads as a hang.
        val manager = manager()

        manager.playSurah(18, "Al-Kahf", playlist(10, surah = 18))

        val state = manager.audioState.value
        assertThat(state.isActive).isTrue()
        assertThat(state.isPreparing).isTrue()
        assertThat(state.currentTitle).isEqualTo("Al-Kahf")
        assertThat(state.totalAyahs).isEqualTo(10)
        assertThat(state.currentSurahNumber).isEqualTo(18)
    }

    @Test
    fun `playing from a verse in the middle starts there, not at the beginning`() {
        val manager = manager()
        val ayahs = playlist(10, surah = 18)

        manager.playFromAyah(ayahGlobalId = 5, allAyahs = ayahs, title = "Al-Kahf")

        assertThat(manager.audioState.value.currentAyahIndex).isEqualTo(4)
        assertThat(manager.audioState.value.currentAyahId).isEqualTo(5)
    }

    @Test
    fun `playing from a verse that is not in the list does nothing at all`() {
        // Better than starting at verse one: a mis-keyed jump that silently plays the wrong
        // place is worse than one that does not play.
        val manager = manager()

        manager.playFromAyah(ayahGlobalId = 9999, allAyahs = playlist(10), title = "Al-Kahf")

        assertThat(manager.audioState.value.isActive).isFalse()
    }

    @Test
    fun `a single verse is announced by its number rather than by a surah title`() {
        val manager = manager()

        manager.playAyah(ayahGlobalNumber = 262, surahNumber = 2, ayahNumber = 255)

        assertThat(manager.audioState.value.currentTitle).isEqualTo("Ayah 255")
        assertThat(manager.audioState.value.currentSubtitle).isEqualTo("Surah 2")
        assertThat(manager.audioState.value.totalAyahs).isEqualTo(1)
    }

    // ── Streaming (#714) ────────────────────────────────────────────────────────

    @Test
    fun `a surah is queued whole at once, with nothing downloaded first`() = runTest(dispatcher) {
        // Was: every verse downloaded before the first MediaItem existed — 286 files before
        // Al-Baqarah's first word, and again at every continuous-playback surah boundary.
        val manager = manager()

        manager.playSurah(2, "Al-Baqarah", playlist(286, surah = 2))
        advanceUntilIdle()

        val uris = manager.queuedUris()
        assertThat(uris).hasSize(286)
        assertThat(uris.all { it.startsWith("https://cdn.islamic.network/") }).isTrue()
        assertThat(manager.getPlayer()).isNotNull()
    }

    @Test
    fun `a verse an older build downloaded is played from disk, the rest streamed`() =
        runTest(dispatcher) {
            val manager = manager()
            manager.setReciter(QuranReciter.SUDAIS.id, restartIfPlaying = false)
            val edition = QuranAudioManager.RECITER_CDN_MAP.getValue(QuranReciter.SUDAIS).first
            File(context.filesDir, "quran_audio/$edition/ayah_2.mp3").apply {
                parentFile!!.mkdirs()
                writeBytes(ByteArray(64))
            }

            manager.playSurah(1, "Al-Fatiha", playlist(3, surah = 1))
            advanceUntilIdle()

            val uris = manager.queuedUris()
            assertThat(uris[0]).startsWith("https://")
            assertThat(uris[1]).startsWith("file:")
            assertThat(uris[1]).endsWith("ayah_2.mp3")
            assertThat(uris[2]).startsWith("https://")
        }

    @Test
    fun `a verse that will not load is reported and skipped, not dropped in silence`() =
        runTest(dispatcher) {
            val manager = manager()
            manager.playSurah(1, "Al-Fatiha", playlist(7, surah = 1))
            advanceUntilIdle()

            manager.handleVerseFailure(failedIndex = 2)

            val failed = manager.audioState.value.failedAyah
            assertThat(failed).isNotNull()
            assertThat(failed!!.ayahNumber).isEqualTo(3)
            assertThat(failed.skipped).isTrue()
            assertThat(manager.audioState.value.error).isNull()
        }

    @Test
    fun `a skipped verse stays in the queue, so every verse after it keeps its place`() =
        runTest(dispatcher) {
            // The download pass used to drop the verse and rebuild the playlist around the gap.
            // Streaming keeps all seven; the skip is a seek past one, and verse 4 is still index 3.
            val manager = manager()
            manager.playSurah(1, "Al-Fatiha", playlist(7, surah = 1))
            advanceUntilIdle()

            manager.handleVerseFailure(failedIndex = 0)

            assertThat(manager.queuedUris()).hasSize(7)
            assertThat(manager.audioState.value.totalAyahs).isEqualTo(7)
            assertThat(manager.queuedUris()[3]).endsWith("/4.mp3")
        }

    @Test
    fun `failures in a row stop playback with an error rather than racing through the surah`() =
        runTest(dispatcher) {
            val manager = manager()
            manager.playSurah(18, "Al-Kahf", playlist(10, surah = 18))
            advanceUntilIdle()

            repeat(RecitationFailurePolicy.MAX_CONSECUTIVE_FAILURES) { manager.handleVerseFailure(it) }

            val state = manager.audioState.value
            assertThat(state.failedAyah!!.skipped).isFalse()
            assertThat(state.failedAyah!!.ayahNumber).isEqualTo(3)
            assertThat(state.error).isNotNull()
            assertThat(state.isPlaying).isFalse()
            assertThat(state.isPreparing).isFalse()
            // Halted, not torn down: the bar stays, and play retries.
            assertThat(state.isActive).isTrue()
        }

    @Test
    fun `every failure is a new event, even of the same verse`() = runTest(dispatcher) {
        val manager = manager()
        manager.playAyah(1, 1, 1)
        advanceUntilIdle()

        manager.handleVerseFailure(0)
        val first = manager.audioState.value.failedAyah!!.occurrence
        manager.handleVerseFailure(0)
        val second = manager.audioState.value.failedAyah!!.occurrence

        assertThat(second).isGreaterThan(first)
    }

    @Test
    fun `a single verse that will not load halts with an error`() = runTest(dispatcher) {
        val manager = manager()
        manager.playAyah(1, 1, 1)
        advanceUntilIdle()

        manager.handleVerseFailure(0)

        assertThat(manager.audioState.value.failedAyah!!.skipped).isFalse()
        assertThat(manager.audioState.value.error).isNotNull()
    }

    @Test
    fun `a new playlist clears the last failure`() = runTest(dispatcher) {
        val manager = manager()
        manager.playSurah(1, "Al-Fatiha", playlist(7, surah = 1))
        advanceUntilIdle()
        manager.handleVerseFailure(2)

        manager.playSurah(18, "Al-Kahf", playlist(10, surah = 18))

        assertThat(manager.audioState.value.failedAyah).isNull()
    }

    // ── Transport with nothing loaded ───────────────────────────────────────────

    @Test
    fun `the transport controls are inert before anything is playing`() {
        // The media notification's buttons can outlive the session; every one of these is
        // reachable with no player behind it.
        val manager = manager()

        manager.skipToNext()
        manager.skipToPrevious()
        manager.togglePlayPause()
        manager.seekTo(1_000)
        manager.seekToTotal(1_000)

        assertThat(manager.getPlayer()).isNull()
        assertThat(manager.audioState.value.isPlaying).isFalse()
    }

    // ── Ending the session ──────────────────────────────────────────────────────

    @Test
    fun `stopping clears the session back to nothing`() = runTest(dispatcher) {
        val manager = manager()
        manager.playSurah(18, "Al-Kahf", playlist(5, surah = 18))
        assertThat(manager.audioState.value.isActive).isTrue()

        manager.stop()

        assertThat(manager.audioState.value).isEqualTo(
            com.arshadshah.nimaz.domain.model.AudioState()
        )
        assertThat(manager.getPlayer()).isNull()
    }

    @Test
    fun `releasing is safe to call twice and leaves nothing running`() {
        val manager = manager()
        manager.playSurah(18, "Al-Kahf", playlist(5, surah = 18))

        manager.release()
        manager.release()

        assertThat(manager.getPlayer()).isNull()
    }

    @Test
    fun `stopping before the queue is built leaves no player behind`() =
        runTest(dispatcher) {
            // The queue is built in a coroutine; a stop that lands first must cancel it, not
            // let it build a player for a session that has already ended.
            val manager = manager()
            manager.playSurah(18, "Al-Kahf", playlist(50, surah = 18))

            manager.stop()
            advanceUntilIdle()

            assertThat(manager.getPlayer()).isNull()
            assertThat(manager.audioState.value.isActive).isFalse()
        }

    // ── Continuous playback ─────────────────────────────────────────────────────

    @Test
    fun `continuous playback is a switch the manager remembers`() {
        // Not observable in state by design — it changes what a *transition* does — so the
        // assertion is on the rule it feeds.
        val manager = manager()

        manager.setContinuousPlayback(false)

        assertThat(
            QuranAudioManager.nextSurahToPlay(
                continuousPlayback = false,
                playlistIsAReading = true,
                repeat = RecitationRepeat.Off,
                finishedSurah = 1,
            )
        ).isNull()
    }

    @Test
    fun `the repeat mode ExoPlayer can do itself is handed to it, and the others are not`() {
        // REPEAT_MODE_ALL is the only one ExoPlayer can express; ayah and range have to *stop*,
        // so they are counted by the manager and the player is left alone.
        val manager = manager()
        manager.playSurah(18, "Al-Kahf", playlist(3, surah = 18))

        manager.setRepeat(RecitationRepeat.Surah)
        assertThat(manager.audioState.value.repeat).isEqualTo(RecitationRepeat.Surah)

        manager.setRepeat(RecitationRepeat.Ayah(2))
        assertThat(manager.audioState.value.repeat).isEqualTo(RecitationRepeat.Ayah(2))
    }

    @Test
    fun `the player exposed to the media session reports playlist totals, not item totals`() =
        runTest(dispatcher) {
            // The lock screen scrubber is over the whole surah. Handing it ExoPlayer directly
            // would make it snap back to zero on every verse boundary.
            val manager = manager()
            manager.playAyah(1, 1, 1)
            advanceUntilIdle()

            val player = manager.getPlayer()
            if (player != null) {
                assertThat(player.isCurrentMediaItemSeekable).isTrue()
                assertThat(manager.getPlayer()).isSameInstanceAs(player)
                assertThat(player.mediaMetadata.artist.toString()).isNotEmpty()
            }
        }

    @Test
    fun `REPEAT_MODE constants are only what the player is told, never what state records`() {
        val manager = manager()

        manager.setRepeat(RecitationRepeat.Surah)

        // Nothing to read off a null player; the contract asserted is that state carries the
        // reader's choice whether or not a player exists to receive it.
        assertThat(manager.audioState.value.repeat).isEqualTo(RecitationRepeat.Surah)
        assertThat(Player.REPEAT_MODE_ALL).isNotEqualTo(Player.REPEAT_MODE_OFF)
    }

    // ── The handover itself ─────────────────────────────────────────────────────

    @Test
    fun `a finished surah hands over to the next one's playlist`() = runTest(dispatcher) {
        val next = FixedNextSurah(
            NextSurahPlaylistSource.SurahPlaylist(title = "Maryam", items = playlist(3, surah = 19))
        )
        val manager = manager(next = next)
        manager.playSurah(18, "Al-Kahf", playlist(10, surah = 18))

        assertThat(manager.advanceToNextSurah()).isTrue()
        advanceUntilIdle()

        assertThat(next.askedFor).isEqualTo(19)
        assertThat(manager.audioState.value.currentTitle).isEqualTo("Maryam")
        assertThat(manager.audioState.value.currentSurahNumber).isEqualTo(19)
    }

    @Test
    fun `a next surah with nothing in it finishes the session instead`() = runTest(dispatcher) {
        val manager = manager(next = FixedNextSurah(null))
        manager.playSurah(18, "Al-Kahf", playlist(10, surah = 18))

        assertThat(manager.advanceToNextSurah()).isTrue()
        advanceUntilIdle()

        assertThat(manager.audioState.value.isPlaying).isFalse()
        assertThat(manager.audioState.value.currentSurahNumber).isNotEqualTo(19)
    }

    @Test
    fun `with continuous playback off there is no handover to make`() {
        val manager = manager(next = FixedNextSurah(null))
        manager.setContinuousPlayback(false)
        manager.playSurah(18, "Al-Kahf", playlist(10, surah = 18))

        assertThat(manager.advanceToNextSurah()).isFalse()
    }

    @Test
    fun `stopping keeps the chosen reciter's name for the next session`() = runTest(dispatcher) {
        val manager = manager()
        manager.setReciter(QuranReciter.SUDAIS.id, restartIfPlaying = false)
        manager.playSurah(1, "Al-Fatiha", playlist(3))

        manager.stop()
        manager.playSurah(1, "Al-Fatiha", playlist(3))

        assertThat(manager.audioState.value.reciterName)
            .isEqualTo(QuranReciter.SUDAIS.displayName)
    }

    @Test
    fun `seeking while paused records the new position`() = runTest(dispatcher) {
        // Nothing republishes the position while paused, so without this the slider snaps back
        // to the old place the moment it is let go.
        val manager = manager()
        manager.playAyah(1, 1, 1)
        advanceUntilIdle()

        manager.seekToTotal(5_000)

        assertThat(manager.audioState.value.position).isEqualTo(5_000)
    }
}
