package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadge
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButtonSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButtonStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconVariant
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.theme.NimazPalette
import com.arshadshah.nimaz.presentation.theme.NimazTheme

/**
 * The Qur'an reader's recitation player (Q15, approved designs Nimaz-player-compact and
 * Nimaz-player-proposal-2).
 *
 * **Phone: one slim bar**, about 68dp instead of three rows: a thin progress line across the
 * top, a 48dp play/pause, the surah and "Ayah n / N · -time" (or the repeat and speed that are
 * on), then previous, next and recitation settings. A dot on settings means repeat or speed is
 * on. Tapping the bar opens the recitation sheet, which carries the seek bar, the clocks and the
 * transport at its top. Long names end in "…"; the controls never move.
 *
 * **Tablet (600dp and wider): one centred row, at most 900dp** — what is playing on the left,
 * previous / play / next in the middle, the repeat and speed chips and settings on the right —
 * with the seek bar on its own full-width row beneath and the reciter under that.
 *
 * Every control is a 48dp design-system button; the old bar's 38dp plain IconButtons were under
 * the minimum. No waveform: nothing here moves except the progress.
 *
 * It draws nothing at all until audio is active or preparing.
 *
 * @param positionMs / [durationMs] whole-surah coordinates, the same ones [onSeek] speaks.
 * @param onExpand opens the recitation sheet.
 */
@Composable
internal fun AudioBottomBar(
    isAudioActive: Boolean,
    isPlaying: Boolean,
    isDownloading: Boolean,
    isPreparing: Boolean,
    downloadProgress: Float,
    downloadedCount: Int,
    totalToDownload: Int,
    surahName: String,
    currentAyahInSurah: Int,
    totalAyahsInSurah: Int,
    pageNumber: Int,
    juzNumber: Int,
    onPlayClick: () -> Unit,
    modifier: Modifier = Modifier,
    positionMs: Long = 0L,
    durationMs: Long = 0L,
    reciterName: String = "",
    speedLabel: String? = null,
    repeatLabel: String? = null,
    /** The repeat in a word or two for the compact line and the chip: "3×", "1–7". */
    repeatShort: String? = null,
    onSeek: (Long) -> Unit = {},
    onNextAyah: () -> Unit = {},
    onPreviousAyah: () -> Unit = {},
    onExpand: () -> Unit = {},
) {
    if (!isAudioActive && !isPreparing) return

    val state = PlayerBarState(
        isPlaying = isPlaying,
        isBusy = isDownloading || isPreparing,
        showDownload = isPreparing && totalToDownload > 0,
        downloadProgress = downloadProgress,
        downloadedCount = downloadedCount,
        totalToDownload = totalToDownload,
        surahName = surahName,
        currentAyah = currentAyahInSurah,
        totalAyahs = totalAyahsInSurah,
        pageNumber = pageNumber,
        juzNumber = juzNumber,
        positionMs = positionMs,
        durationMs = durationMs,
        reciterName = reciterName,
        speedLabel = speedLabel,
        repeatLabel = repeatLabel,
        repeatShort = repeatShort,
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        if (maxWidth >= TabletBarMinWidth) {
            TabletPlayerBar(
                state = state,
                onPlayClick = onPlayClick,
                onPreviousAyah = onPreviousAyah,
                onNextAyah = onNextAyah,
                onSeek = onSeek,
                onExpand = onExpand,
                modifier = Modifier.widthIn(max = TabletBarMaxWidth),
            )
        } else {
            CompactPlayerBar(
                state = state,
                onPlayClick = onPlayClick,
                onPreviousAyah = onPreviousAyah,
                onNextAyah = onNextAyah,
                onExpand = onExpand,
            )
        }
    }
}

/** Below this the bar is the phone's compact one. */
private val TabletBarMinWidth = 600.dp

/** The tablet bar's row stays readable as one line of controls on a wide screen. */
private val TabletBarMaxWidth = 900.dp

/** Everything the bar shows, passed as one value to the two layouts. */
private data class PlayerBarState(
    val isPlaying: Boolean,
    val isBusy: Boolean,
    val showDownload: Boolean,
    val downloadProgress: Float,
    val downloadedCount: Int,
    val totalToDownload: Int,
    val surahName: String,
    val currentAyah: Int,
    val totalAyahs: Int,
    val pageNumber: Int,
    val juzNumber: Int,
    val positionMs: Long,
    val durationMs: Long,
    val reciterName: String,
    val speedLabel: String?,
    val repeatLabel: String?,
    val repeatShort: String?,
) {
    val hasSettingsOn: Boolean get() = repeatLabel != null || speedLabel != null
    val progress: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

@Composable
private fun CompactPlayerBar(
    state: PlayerBarState,
    onPlayClick: () -> Unit,
    onPreviousAyah: () -> Unit,
    onNextAyah: () -> Unit,
    onExpand: () -> Unit,
) {
    val openLabel = stringResource(R.string.audio_open_controls)
    NimazCard(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { onClick(label = openLabel) { onExpand(); true } },
        style = NimazCardStyle.ELEVATED,
        onClick = onExpand,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (state.showDownload) {
                DownloadStrip(
                    downloadedCount = state.downloadedCount,
                    totalToDownload = state.totalToDownload,
                    progress = state.downloadProgress,
                )
            } else {
                ProgressLine(progress = state.progress)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlayPauseButton(isPlaying = state.isPlaying, isBusy = state.isBusy, onClick = onPlayClick)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.surahName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    CompactSubline(state)
                }
                TransportButton(
                    icon = Icons.Default.SkipPrevious,
                    description = stringResource(R.string.cd_previous_ayah_audio),
                    onClick = onPreviousAyah,
                )
                TransportButton(
                    icon = Icons.Default.SkipNext,
                    description = stringResource(R.string.cd_next_ayah_audio),
                    onClick = onNextAyah,
                )
                SettingsButton(isOn = state.hasSettingsOn, onClick = onExpand)
            }
        }
    }
}

/**
 * "Ayah 2 / 118 · -24:31", or — when repeat or speed is on — "13 / 13 · [repeat] 3× · [speed]
 * 1.25×", so the dot on settings is explained without opening anything.
 */
@Composable
private fun CompactSubline(state: PlayerBarState) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        val style = MaterialTheme.typography.labelMedium
        Text(
            text = if (state.hasSettingsOn) {
                stringResource(R.string.audio_position_short_format, state.currentAyah, state.totalAyahs)
            } else {
                stringResource(R.string.audio_position_ayah_format, state.currentAyah, state.totalAyahs)
            },
            style = style,
            color = muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (state.hasSettingsOn) {
            if (state.repeatLabel != null) {
                InlineSetting(
                    icon = Icons.Default.Repeat,
                    text = state.repeatShort,
                    description = state.repeatLabel,
                )
            }
            if (state.speedLabel != null) {
                InlineSetting(
                    icon = Icons.Default.Speed,
                    text = state.speedLabel,
                    description = state.speedLabel,
                )
            }
        } else if (state.durationMs > 0) {
            Text(
                text = "· " + stringResource(
                    R.string.audio_time_remaining,
                    formatClock(state.durationMs - state.positionMs),
                ),
                style = style,
                color = muted,
                maxLines = 1,
            )
        }
    }
}

/** A setting that is on, in the accent: its icon and a word. */
@Composable
private fun InlineSetting(icon: ImageVector, text: String?, description: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = description },
    ) {
        NimazIcon(
            imageVector = icon,
            contentDescription = null,
            variant = NimazIconVariant.PRIMARY,
            iconSize = 14.dp,
        )
        if (!text.isNullOrBlank()) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                modifier = Modifier.padding(start = 2.dp),
            )
        }
    }
}

@Composable
private fun TabletPlayerBar(
    state: PlayerBarState,
    onPlayClick: () -> Unit,
    onPreviousAyah: () -> Unit,
    onNextAyah: () -> Unit,
    onSeek: (Long) -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NimazCard(
        modifier = modifier.fillMaxWidth(),
        style = NimazCardStyle.ELEVATED,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (state.showDownload) {
                DownloadStrip(
                    downloadedCount = state.downloadedCount,
                    totalToDownload = state.totalToDownload,
                    progress = state.downloadProgress,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Equal weights either side keep the transport in the middle of the bar
                // whatever the name and the chips measure.
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.surahName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = positionLine(state),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TransportButton(
                        icon = Icons.Default.SkipPrevious,
                        description = stringResource(R.string.cd_previous_ayah_audio),
                        onClick = onPreviousAyah,
                    )
                    PlayPauseButton(
                        isPlaying = state.isPlaying,
                        isBusy = state.isBusy,
                        onClick = onPlayClick,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    TransportButton(
                        icon = Icons.Default.SkipNext,
                        description = stringResource(R.string.cd_next_ayah_audio),
                        onClick = onNextAyah,
                    )
                }
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    state.repeatLabel?.let {
                        NimazBadge(
                            text = state.repeatShort ?: it,
                            icon = Icons.Default.Repeat,
                            tone = NimazTone.ACCENT,
                            modifier = Modifier.semantics { contentDescription = it },
                        )
                    }
                    state.speedLabel?.let {
                        NimazBadge(text = it, icon = Icons.Default.Speed, tone = NimazTone.ACCENT)
                    }
                    SettingsButton(isOn = false, onClick = onExpand)
                }
            }
            if (state.durationMs > 0 && !state.showDownload) {
                SeekRow(
                    positionMs = state.positionMs,
                    durationMs = state.durationMs,
                    onSeek = onSeek,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
            if (state.reciterName.isNotBlank()) {
                Row(
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NimazIcon(
                        imageVector = Icons.Default.RecordVoiceOver,
                        contentDescription = null,
                        variant = NimazIconVariant.MUTED,
                        iconSize = 16.dp,
                    )
                    Text(
                        text = state.reciterName,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

/** "Ayah 13 / 13 · Juz 28 · p. 552", dropping what is not known. */
@Composable
private fun positionLine(state: PlayerBarState): String = listOfNotNull(
    stringResource(R.string.audio_position_ayah_format, state.currentAyah, state.totalAyahs),
    state.juzNumber.takeIf { it > 0 }
        ?.let { stringResource(R.string.audio_position_juz_format, it) },
    state.pageNumber.takeIf { it > 0 }
        ?.let { stringResource(R.string.audio_position_page_format, it) },
).joinToString(" · ")

/** The thin line across the top of the compact bar: how far through the recitation. */
@Composable
private fun ProgressLine(progress: Float) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(3.dp)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.primary)
        )
    }
}

/** The one big control: a filled 48dp circle. */
@Composable
internal fun PlayPauseButton(
    isPlaying: Boolean,
    isBusy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (isBusy) {
        Box(modifier = modifier.size(48.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
        }
    } else {
        NimazIconButton(
            icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
            onClick = onClick,
            contentDescription = stringResource(
                if (isPlaying) R.string.cd_pause else R.string.cd_play
            ),
            style = NimazIconButtonStyle.FILLED,
            size = NimazIconButtonSize.LARGE,
            modifier = modifier,
        )
    }
}

@Composable
internal fun TransportButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    NimazIconButton(
        icon = icon,
        onClick = onClick,
        contentDescription = description,
        size = NimazIconButtonSize.LARGE,
    )
}

/** Recitation settings, with a dot while repeat or speed is on. */
@Composable
private fun SettingsButton(isOn: Boolean, onClick: () -> Unit) {
    Box {
        NimazIconButton(
            icon = Icons.Default.Tune,
            onClick = onClick,
            contentDescription = stringResource(
                if (isOn) R.string.recitation_settings_active else R.string.recitation_settings
            ),
            size = NimazIconButtonSize.LARGE,
            colors = IconButtonDefaults.iconButtonColors(
                contentColor = if (isOn) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        )
        if (isOn) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 10.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

/**
 * "Downloading 5 of 110", with its own progress rail, across the top of the card.
 *
 * Violet rather than the accent: this is the app fetching files, not the reader's progress
 * through the recitation, and the two rails would otherwise be the same colour a few
 * millimetres apart.
 */
@Composable
private fun DownloadStrip(downloadedCount: Int, totalToDownload: Int, progress: Float) {
    val violet = NimazPalette.Violet500
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(violet.copy(alpha = 0.10f))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        NimazIcon(
            imageVector = Icons.Default.Download,
            contentDescription = null,
            tint = violet,
            iconSize = 14.dp,
        )
        Text(
            text = stringResource(R.string.audio_downloading, downloadedCount, totalToDownload),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = violet,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        // Drawn here rather than through NimazProgressTrack: the tone ramp has no violet, and
        // adding one for a single strip would put a colour in the shared vocabulary that
        // nothing else means.
        Box(
            modifier = Modifier
                .weight(1f)
                .height(3.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(violet.copy(alpha = 0.22f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(99.dp))
                    .background(violet)
            )
        }
    }
}

/**
 * Elapsed · a draggable rail · remaining, on one row.
 *
 * The rail speaks whole-surah milliseconds, the same coordinates `seekToTotal` takes, so a
 * reader dragging to the middle of a 286-verse surah lands in the middle of the *recitation*
 * rather than the middle of whichever file happens to be playing.
 */
@Composable
internal fun SeekRow(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    // While a finger is down the rail follows the finger, not the player: publishing position
    // every 400 ms would otherwise yank the thumb back under it between drags.
    var scrubbing by remember { mutableStateOf<Float?>(null) }
    val fraction = scrubbing ?: (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ClockText(text = formatClock((fraction * durationMs).toLong()))
        Slider(
            value = fraction,
            onValueChange = { scrubbing = it },
            onValueChangeFinished = {
                scrubbing?.let { onSeek((it * durationMs).toLong()) }
                scrubbing = null
            },
            modifier = Modifier.weight(1f),
        )
        ClockText(
            text = stringResource(
                R.string.audio_time_remaining,
                formatClock(durationMs - (fraction * durationMs).toLong()),
            ),
            alignEnd = true,
        )
    }
}

/** Elapsed / remaining. Fixed width so the rail does not jog as the digits change. */
@Composable
private fun ClockText(text: String, alignEnd: Boolean = false) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = if (alignEnd) TextAlign.End else TextAlign.Start,
        maxLines = 1,
        modifier = Modifier.widthIn(min = 40.dp),
    )
}

/** `m:ss`, or `h:mm:ss` for the long surahs. Not a duration a locale formats differently. */
internal fun formatClock(millis: Long): String {
    val total = (millis / 1000).coerceAtLeast(0)
    val seconds = total % 60
    val minutes = (total / 60) % 60
    val hours = total / 3600
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

@Preview(showBackground = true, widthDp = 400, name = "Idle - mid surah")
@Composable
internal fun AudioBottomBarIdlePreview() {
    NimazTheme {
        AudioBottomBar(
            isAudioActive = false,
            isPlaying = false,
            isDownloading = false,
            isPreparing = false,
            downloadProgress = 0f,
            downloadedCount = 0,
            totalToDownload = 0,
            surahName = "Al-Baqarah",
            currentAyahInSurah = 47,
            totalAyahsInSurah = 286,
            pageNumber = 8,
            juzNumber = 1,
            onPlayClick = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 400, name = "Playing")
@Composable
internal fun AudioBottomBarPlayingPreview() {
    NimazTheme {
        AudioBottomBar(
            isAudioActive = true,
            isPlaying = true,
            isDownloading = false,
            isPreparing = false,
            downloadProgress = 0f,
            downloadedCount = 0,
            totalToDownload = 0,
            surahName = "Al-Fatihah",
            currentAyahInSurah = 4,
            totalAyahsInSurah = 7,
            pageNumber = 1,
            juzNumber = 1,
            onPlayClick = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 400, name = "Downloading")
@Composable
internal fun AudioBottomBarDownloadingPreview() {
    NimazTheme {
        AudioBottomBar(
            isAudioActive = true,
            isPlaying = false,
            isDownloading = true,
            isPreparing = true,
            downloadProgress = 0.65f,
            downloadedCount = 5,
            totalToDownload = 7,
            surahName = "Al-Baqarah",
            currentAyahInSurah = 1,
            totalAyahsInSurah = 286,
            pageNumber = 2,
            juzNumber = 1,
            onPlayClick = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 400, name = "End of long surah")
@Composable
internal fun AudioBottomBarEndPreview() {
    NimazTheme {
        AudioBottomBar(
            isAudioActive = false,
            isPlaying = false,
            isDownloading = false,
            isPreparing = false,
            downloadProgress = 0f,
            downloadedCount = 0,
            totalToDownload = 0,
            surahName = "Al-Baqarah",
            currentAyahInSurah = 286,
            totalAyahsInSurah = 286,
            pageNumber = 49,
            juzNumber = 3,
            onPlayClick = {},
        )
    }
}
