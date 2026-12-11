package com.arshadshah.nimaz.presentation.components.atoms

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode

/** How thick [NimazProgressLine] is. */
val NimazProgressLineThickness: Dp = 3.dp

/**
 * A thin, square-ended line that runs the **full width of its container along one edge** and
 * fills from the start by [progress] — the line across the top of the Qur'an player and along
 * the bottom of the Mushaf page bar.
 *
 * Not [NimazProgressTrack]: that is a rounded pill meant to sit *inside* content with space
 * around it. This one is part of the container's edge, so it has no rounding and no padding —
 * the caller places it flush against the edge it belongs to.
 *
 * @param progress fraction complete. `NaN` reads as `0f`; everything else is clamped to `0f..1f`.
 * @param contentDescription what the line measures, for TalkBack. When given, the line also
 *   reports [progress] as a determinate range, so a screen reader announces it as a progress
 *   bar. `null` leaves it decorative — right when the same number is already spoken nearby (the
 *   player's "-24:31") and when the container must not expose a seek bar of its own.
 */
@Composable
fun NimazProgressLine(
    progress: Float,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val safeProgress = if (progress.isNaN()) 0f else progress.coerceIn(0f, 1f)
    val semanticsModifier = if (contentDescription != null) {
        Modifier.semantics {
            this.contentDescription = contentDescription
            progressBarRangeInfo = ProgressBarRangeInfo(current = safeProgress, range = 0f..1f)
        }
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(NimazProgressLineThickness)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
            .then(semanticsModifier)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                // Measured, as in NimazProgressTrack, so an empty line lays out a 0-wide fill.
                .layout { measurable, constraints ->
                    val width = (constraints.maxWidth * safeProgress).toInt()
                    val placeable = measurable.measure(
                        constraints.copy(minWidth = width, maxWidth = width)
                    )
                    layout(width, placeable.height) { placeable.placeRelative(0, 0) }
                }
                .background(MaterialTheme.colorScheme.primary)
        )
    }
}

/**
 * The **indeterminate** form of [NimazProgressLine]: the same edge-to-edge line, with a segment
 * sweeping along it, for work whose length is unknown — a clip buffering, an answer on its way.
 *
 * Same thickness and colours as the determinate line, so a bar that starts indeterminate and
 * later learns its progress does not change shape underneath the reader.
 *
 * @param contentDescription what is in progress, for TalkBack. The line always reports itself
 *   as an indeterminate progress bar; this names it.
 */
@Composable
fun NimazProgressLine(
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val primary = MaterialTheme.colorScheme.primary
    // The caller's modifier sizes a plain Box: Material's indicator widens its own semantic
    // bounds vertically for touch, so measuring it would report ~23 dp for a 3 dp line.
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(NimazProgressLineThickness)
    ) {
        LinearProgressIndicator(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (contentDescription != null) {
                        Modifier.semantics { this.contentDescription = contentDescription }
                    } else {
                        Modifier
                    }
                ),
            color = primary,
            trackColor = primary.copy(alpha = 0.15f),
            strokeCap = StrokeCap.Butt,
            gapSize = 0.dp,
        )
    }
}

// ==================== PREVIEWS ====================

@Composable
private fun NimazProgressLineShowcase() {
    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        NimazProgressLine(progress = 0f)
        NimazProgressLine(progress = 0.42f)
        NimazProgressLine(progress = 1f)
        NimazProgressLine()
    }
}

@Preview(showBackground = true, widthDp = 360, name = "NimazProgressLine — Light")
@Composable
private fun NimazProgressLineLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) { NimazProgressLineShowcase() }
}

@Preview(
    showBackground = true, widthDp = 360, name = "NimazProgressLine — Dark",
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
@Composable
private fun NimazProgressLineDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) { NimazProgressLineShowcase() }
}
