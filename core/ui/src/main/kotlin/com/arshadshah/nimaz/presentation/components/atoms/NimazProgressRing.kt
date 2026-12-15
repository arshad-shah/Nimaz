package com.arshadshah.nimaz.presentation.components.atoms

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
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
 * The arc is Material 3 Expressive's **wavy** indicator (#830): it ripples while the work is under
 * way and lies flat below 10% and from 95% (Material's own amplitude), so a finished ring reads as
 * finished. The wavelength scales with the ring — a few long, gentle swells on the 80 dp Sync
 * ring, a light ripple on a 32 dp page badge — rather than Material's fixed tight ripple, which
 * reads as busy at 80 dp.
 * The wave is the one change, made here so every ring in the app gets it with no call site
 * touched.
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
    val strokePx = with(LocalDensity.current) { strokeWidth.toPx() }
    val stroke = remember(strokePx) { Stroke(width = strokePx, cap = StrokeCap.Round) }
    CircularWavyProgressIndicator(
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
        trackColor = trackColor,
        stroke = stroke,
        trackStroke = stroke,
        // Wavelength grows with the ring, so an 80 dp ring gets long gentle waves rather than
        // the default's tight ripple, which reads as busy at that size.
        wavelength = (size * WAVELENGTH_PER_DIAMETER).coerceAtLeast(MIN_WAVELENGTH),
    )
}

/** Owner's pick (#830, option C): the wave's length as a share of the ring's diameter. */
private const val WAVELENGTH_PER_DIAMETER = 0.4f
private val MIN_WAVELENGTH = 12.dp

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
