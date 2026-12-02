package com.arshadshah.nimaz.presentation.components.molecules

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadge
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeEmphasis
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButtonSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButtonStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconVariant
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.theme.NimazTheme

/** One tile in [SurahStatTiles]: an icon, a figure, and what the figure is. */
internal data class SurahStatTile(
    val icon: ImageVector,
    val value: String,
    /** Null where [value] already says what it is ("Juz 30"). */
    val label: String?,
)

/**
 * Where the surah was revealed, as a chip — and, only for the fourteen surahs with a verse of
 * prostration, a "Sajdah" chip beside it (surah info, Option B).
 */
@Composable
internal fun SurahFactChips(
    isMeccan: Boolean,
    hasSajdah: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NimazBadge(
            text = stringResource(
                if (isMeccan) R.string.surah_info_revealed_in_makkah
                else R.string.surah_info_revealed_in_madinah
            ),
            icon = Icons.Default.Mosque,
            tone = NimazTone.ACCENT,
            emphasis = NimazBadgeEmphasis.SOFT,
        )
        if (hasSajdah) {
            NimazBadge(
                text = stringResource(R.string.surah_info_sajdah),
                icon = Icons.Default.SelfImprovement,
                tone = NimazTone.ACCENT,
                emphasis = NimazBadgeEmphasis.SOFT,
            )
        }
    }
}

/**
 * The surah's figures as one row of tiles — verses, juz, pages, rukūʿ (surah info, Option B).
 *
 * Each figure is the whole span, not where the surah starts: Al-Baqarah is juz 1–3 and pages
 * 2–49, which "Juz 1 · Page 2" never said. A figure never wraps or is cut off: on a narrow
 * phone at large text it steps its size down to fit its tile. On a tablet the row simply gets
 * wider.
 */
@Composable
internal fun SurahStatTiles(
    tiles: List<SurahStatTile>,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        tiles.forEach { tile ->
            NimazCard(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .semantics(mergeDescendants = true) {},
                style = NimazCardStyle.FILLED,
                tone = NimazTone.NEUTRAL,
                elevation = 0.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    NimazIcon(
                        imageVector = tile.icon,
                        contentDescription = null,
                        variant = NimazIconVariant.PRIMARY,
                        iconSize = 20.dp,
                    )
                    val valueStyle = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    BasicText(
                        text = tile.value,
                        style = valueStyle,
                        maxLines = 1,
                        softWrap = false,
                        autoSize = TextAutoSize.StepBased(
                            minFontSize = 11.sp,
                            maxFontSize = valueStyle.fontSize,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (tile.label != null) {
                        Text(
                            text = tile.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SurahAudioControlBar(
    isPlaying: Boolean,
    isDownloading: Boolean,
    isPreparing: Boolean,
    downloadProgress: Float,
    downloadedCount: Int,
    totalToDownload: Int,
    currentAyah: Int,
    totalAyahs: Int,
    surahProgress: Float,
    onPlayPauseClick: () -> Unit,
    onStopClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer)
    ) {
        // Show download progress bar when preparing/downloading
        if (isPreparing && totalToDownload > 0) {
            LinearProgressIndicator(
                progress = { downloadProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp),
                color = MaterialTheme.colorScheme.tertiary,
                trackColor = MaterialTheme.colorScheme.primaryContainer,
            )
        } else {
            // Surah progress bar
            LinearProgressIndicator(
                progress = { surahProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primaryContainer,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Audio info with surah progress or download status
            Column(modifier = Modifier.weight(1f)) {
                if (isPreparing && totalToDownload > 0) {
                    // Show download status
                    Text(
                        text = stringResource(R.string.audio_preparing),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                    )
                    Text(
                        text = stringResource(
                            R.string.audio_downloading_format,
                            downloadedCount,
                            totalToDownload
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = stringResource(
                            R.string.audio_percent_complete_format,
                            (downloadProgress * 100).toInt()
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                    )
                } else {
                    // Show playback status
                    Text(
                        text = if (isPlaying) stringResource(R.string.audio_now_playing)
                        else stringResource(R.string.audio_paused),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                    )
                    Text(
                        text = stringResource(
                            R.string.audio_ayah_progress_format,
                            currentAyah,
                            totalAyahs
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = stringResource(
                            R.string.audio_percent_complete_format,
                            (surahProgress * 100).toInt()
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                    )
                }
            }

            // Play/Pause, then Stop: design-system buttons, so TalkBack calls them buttons and
            // reads the label in the reader's language. Pause used to say the English word in
            // every language, and Stop drew a close (X) icon.
            if (isDownloading || isPreparing) {
                Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            } else {
                NimazIconButton(
                    icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    onClick = onPlayPauseClick,
                    contentDescription = if (isPlaying) stringResource(R.string.cd_pause)
                    else stringResource(R.string.cd_play),
                    style = NimazIconButtonStyle.FILLED,
                    size = NimazIconButtonSize.LARGE,
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            NimazIconButton(
                icon = Icons.Default.Stop,
                onClick = onStopClick,
                contentDescription = stringResource(R.string.cd_stop),
                style = NimazIconButtonStyle.FILLED_TONAL,
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 400, name = "Surah stats")
@Composable
private fun SurahStatTilesPreview() {
    NimazTheme {
        Column(modifier = Modifier.padding(20.dp)) {
            SurahFactChips(isMeccan = false, hasSajdah = false)
            Spacer(modifier = Modifier.height(12.dp))
            SurahStatTiles(
                tiles = listOf(
                    SurahStatTile(Icons.Default.FormatListNumbered, "286", "Verses"),
                    SurahStatTile(Icons.Default.Layers, "1–3", "Juz"),
                    SurahStatTile(Icons.Default.Description, "2–49", "Pages"),
                    SurahStatTile(Icons.AutoMirrored.Filled.MenuBook, "40", "Rukūʿ"),
                )
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SurahAudioControlBarPreview() {
    NimazTheme {
        SurahAudioControlBar(
            isPlaying = true,
            isDownloading = false,
            isPreparing = false,
            downloadProgress = 0f,
            downloadedCount = 0,
            totalToDownload = 0,
            currentAyah = 3,
            totalAyahs = 7,
            surahProgress = 0.43f,
            onPlayPauseClick = {},
            onStopClick = {}
        )
    }
}
