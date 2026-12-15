package com.arshadshah.nimaz.presentation.components.atoms

import android.content.res.Configuration
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.components.molecules.NimazLoadingState
import com.arshadshah.nimaz.presentation.components.molecules.NimazLoadingVariant
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode

/**
 * The one big control of an audio player: play, pause, or a spinner while the audio loads.
 *
 * Material 3 Expressive (#830): the button is **round while paused and a soft square while
 * playing**, springing between the two on the motion scheme, so the state reads from the shape as
 * well as the glyph. It is a plain button rather than Material's toggle on purpose: a toggle
 * would announce "Pause, switch, on", where this keeps TalkBack saying "Play" or "Pause".
 *
 * Every player uses this, so a change to how play looks is made here once.
 *
 * @param isPlaying whether audio is playing now; drives the glyph, the shape and the label.
 * @param isBusy shows a spinner in the button's footprint while audio loads, so the transport
 *   around it does not shift.
 */
@Composable
fun NimazPlayPauseButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isBusy: Boolean = false,
) {
    val footprint = modifier.size(width = NimazPlayPauseDefaults.Width, height = NimazPlayPauseDefaults.Height)
    if (isBusy) {
        Box(modifier = footprint, contentAlignment = Alignment.Center) {
            NimazLoadingState(variant = NimazLoadingVariant.INLINE, spinnerSize = 24.dp)
        }
        return
    }
    val corner by animateDpAsState(
        targetValue = if (isPlaying) NimazPlayPauseDefaults.PlayingCorner else NimazPlayPauseDefaults.Height / 2,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "play_pause_corner",
    )
    FilledIconButton(
        onClick = onClick,
        modifier = footprint,
        shape = RoundedCornerShape(corner),
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
    ) {
        NimazIcon(
            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = stringResource(if (isPlaying) R.string.cd_pause else R.string.cd_play),
            iconSize = 28.dp,
            tint = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

/** The play button's footprint: wider than tall, because it is the player's main target. */
object NimazPlayPauseDefaults {
    val Width: Dp = 56.dp
    val Height: Dp = 48.dp
    internal val PlayingCorner: Dp = 14.dp
}

// ==================== PREVIEWS ====================

@Composable
private fun NimazPlayPauseShowcase() {
    Row(
        modifier = Modifier.padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NimazPlayPauseButton(isPlaying = false, onClick = {})
        NimazPlayPauseButton(isPlaying = true, onClick = {})
        NimazPlayPauseButton(isPlaying = false, isBusy = true, onClick = {})
    }
}

@Preview(showBackground = true, name = "NimazPlayPauseButton — Light")
@Composable
private fun NimazPlayPauseLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) { NimazPlayPauseShowcase() }
}

@Preview(
    showBackground = true, name = "NimazPlayPauseButton — Dark",
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
@Composable
private fun NimazPlayPauseDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) { NimazPlayPauseShowcase() }
}
