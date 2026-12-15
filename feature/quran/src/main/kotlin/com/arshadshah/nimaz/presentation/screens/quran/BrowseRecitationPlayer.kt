package com.arshadshah.nimaz.presentation.screens.quran

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.RecitationRepeat
import com.arshadshah.nimaz.domain.model.RecitationSpeed
import com.arshadshah.nimaz.presentation.components.molecules.AudioBottomBar
import com.arshadshah.nimaz.presentation.components.molecules.RecitationNowPlaying
import com.arshadshah.nimaz.presentation.components.molecules.RecitationSheet
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranRecitationEvent
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranRecitationViewModel

/**
 * The recitation player for Browse — the one screen besides the reader that can *start* a
 * recitation (surah info's "Listen").
 *
 * Browse used to draw nothing for it. "Listen" starts a whole-surah playlist and
 * `playAyahsSequentially` downloads every verse before the first note, so on a long surah the
 * tap read as a dead button: no download strip, no transport, and no way to stop it short of
 * opening a surah to find a player. [AudioBottomBar] draws nothing unless audio is active or
 * preparing, and `isPreparing` is set in the same frame as the tap, so the strip appears at once.
 *
 * Coordinates come from `AudioState` alone: the list has no reading position to borrow, so page
 * and juz are 0 rather than invented — the same as the reader for a verse off its page. Stop
 * lives where it does everywhere else, in the [RecitationSheet] the bar opens.
 */
@Composable
internal fun BrowseRecitationPlayer(
    quranViewModel: QuranRecitationViewModel,
    onNavigateToReciters: () -> Unit,
) {
    val audioState by quranViewModel.audioState.collectAsStateWithLifecycle()
    var showRecitationSheet by rememberSaveable { mutableStateOf(false) }

    // No "start" branch: the bar is not drawn when nothing is loaded, so the only two things
    // this button can mean here are pause and resume.
    val onPlayClick: () -> Unit = {
        if (audioState.isPlaying) {
            quranViewModel.onEvent(QuranRecitationEvent.PauseAudio)
        } else if (audioState.isActive && !audioState.isPreparing) {
            quranViewModel.onEvent(QuranRecitationEvent.ResumeAudio)
        }
    }
    val ayahInSurah = audioState.currentAyahIndex + 1

    AudioBottomBar(
        isAudioActive = audioState.isActive,
        isPlaying = audioState.isPlaying,
        isDownloading = audioState.isDownloading,
        isPreparing = audioState.isPreparing,
        downloadProgress = audioState.downloadProgress,
        downloadedCount = audioState.downloadedCount,
        totalToDownload = audioState.totalToDownload,
        surahName = audioState.currentTitle,
        currentAyahInSurah = ayahInSurah,
        totalAyahsInSurah = audioState.totalAyahs,
        pageNumber = 0,
        juzNumber = 0,
        onPlayClick = onPlayClick,
        positionMs = audioState.position,
        durationMs = audioState.duration,
        reciterName = audioState.reciterName,
        speedLabel = audioState.speed
            .takeIf { it != RecitationSpeed.DEFAULT }
            ?.let { stringResource(R.string.recitation_speed_label, it.multiplier) },
        repeatLabel = when (val repeat = audioState.repeat) {
            RecitationRepeat.Off -> null
            is RecitationRepeat.Ayah -> stringResource(
                R.string.recitation_repeat_summary_ayah, repeat.times
            )

            is RecitationRepeat.Range -> stringResource(
                R.string.recitation_repeat_summary_range,
                repeat.fromAyah,
                repeat.toAyah
            )

            RecitationRepeat.Surah -> stringResource(R.string.recitation_repeat_summary_surah)
        },
        repeatShort = when (val repeat = audioState.repeat) {
            is RecitationRepeat.Ayah -> stringResource(
                R.string.recitation_speed_label, repeat.times.toString()
            )

            is RecitationRepeat.Range -> stringResource(
                R.string.surah_info_number_range, repeat.fromAyah, repeat.toAyah
            )

            else -> null
        },
        onSeek = { quranViewModel.onEvent(QuranRecitationEvent.SeekAudioTo(it)) },
        onNextAyah = { quranViewModel.onEvent(QuranRecitationEvent.NextAyahAudio) },
        onPreviousAyah = { quranViewModel.onEvent(QuranRecitationEvent.PreviousAyahAudio) },
        onExpand = { showRecitationSheet = true },
    )

    if (showRecitationSheet) {
        RecitationSheet(
            reciterName = audioState.reciterName,
            repeat = audioState.repeat,
            speed = audioState.speed,
            followAlong = audioState.followAlong,
            // The playlist's own length: there is no surah on screen to count, and the playlist
            // is what a repeat range is expressed in anyway.
            ayahCount = audioState.totalAyahs,
            onOpenReciters = {
                showRecitationSheet = false
                onNavigateToReciters()
            },
            onRepeatChange = { quranViewModel.onEvent(QuranRecitationEvent.SetRecitationRepeat(it)) },
            onSpeedChange = { quranViewModel.onEvent(QuranRecitationEvent.SetPlaybackSpeed(it)) },
            onFollowAlongChange = { quranViewModel.onEvent(QuranRecitationEvent.SetFollowAlong(it)) },
            onStop = {
                quranViewModel.onEvent(QuranRecitationEvent.StopAudio)
                showRecitationSheet = false
            },
            onDismiss = { showRecitationSheet = false },
            nowPlaying = RecitationNowPlaying(
                title = audioState.currentTitle,
                subtitle = stringResource(
                    R.string.audio_position_ayah_format,
                    ayahInSurah,
                    audioState.totalAyahs,
                ),
                isPlaying = audioState.isPlaying,
                isBusy = audioState.isDownloading || audioState.isPreparing,
                positionMs = audioState.position,
                durationMs = audioState.duration,
                onPlayPause = onPlayClick,
                onPrevious = { quranViewModel.onEvent(QuranRecitationEvent.PreviousAyahAudio) },
                onNext = { quranViewModel.onEvent(QuranRecitationEvent.NextAyahAudio) },
                onSeek = { quranViewModel.onEvent(QuranRecitationEvent.SeekAudioTo(it)) },
            ).takeIf { audioState.isActive || audioState.isPreparing },
        )
    }
}
