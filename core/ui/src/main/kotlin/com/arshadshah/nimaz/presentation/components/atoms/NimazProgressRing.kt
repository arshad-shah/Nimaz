package com.arshadshah.nimaz.presentation.components.atoms

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode

/**
 * A **determinate** circular progress ring — the ring behind a Mushaf page or juz medallion
 * while a khatam is under way, the big ring on the sync screen.
 *
 * The circular counterpart of [NimazProgressTrack]. Not `NimazLoadingState`: that is a spinner
 * for work of unknown length, and this one always knows how far along it is. Not
 * `KhatamProgressRing` either: that one carries the khatam palette and prints its own percentage,
 * where this one is a bare ring that callers draw their own content over.
 *
 * @param progress fraction complete. `NaN` reads as `0f`; everything else is clamped to `0f..1f`.
 * @param size the ring's diameter.
 * @param strokeWidth the ring's thickness.
 * @param contentDescription what the ring measures, for TalkBack. The ring always reports its
 *   fraction as a determinate range; this names it.
 */
@Composable
fun NimazProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    strokeWidth: Dp = 3.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    contentDescription: String? = null,
) {
    val safeProgress = if (progress.isNaN()) 0f else progress.coerceIn(0f, 1f)
    CircularProgressIndicator(
        progress = { safeProgress },
        modifier = modifier
            .size(size)
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                }
            ),
        color = color,
        strokeWidth = strokeWidth,
        trackColor = trackColor,
    )
}

// ==================== PREVIEWS ====================

@Composable
private fun NimazProgressRingShowcase() {
    Row(
        modifier = Modifier.padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        NimazProgressRing(progress = 0f)
        NimazProgressRing(progress = 0.42f, color = MaterialTheme.colorScheme.tertiary)
        NimazProgressRing(progress = 1f, size = 52.dp)
        NimazProgressRing(progress = 0.7f, size = 80.dp, strokeWidth = 6.dp)
    }
}

@Preview(showBackground = true, widthDp = 360, name = "NimazProgressRing — Light")
@Composable
private fun NimazProgressRingLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) { NimazProgressRingShowcase() }
}

@Preview(
    showBackground = true, widthDp = 360, name = "NimazProgressRing — Dark",
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
@Composable
private fun NimazProgressRingDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) { NimazProgressRingShowcase() }
}
