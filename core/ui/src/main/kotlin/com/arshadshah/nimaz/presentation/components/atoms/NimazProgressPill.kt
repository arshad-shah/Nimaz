package com.arshadshah.nimaz.presentation.components.atoms

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode

/**
 * A pill that **is** its own progress bar: a `surfaceContainerHighest` track that fills from the left with
 * `primaryContainer` in proportion to [progress], with [label] — a percentage — drawn on top.
 * At 100% the pill turns solid `primary` and reads the localised "Done" in `onPrimary`.
 *
 * Made for the Qur'an reader's khatam progress in the top bar (owner-approved option A), which
 * used to be a tonal chip with a progress icon: the icon cost the title its room ("Al Qur…") and
 * said less than the fill now does.
 *
 * 32dp tall, at least 72dp wide, fully rounded. The fill is a straight-edged block clipped by the
 * pill's rounding. The text colour is whichever of `onPrimaryContainer` and `onSurface` reads
 * better over **both** the fill and the track, since a label at 40% straddles the two
 * ([NimazProgressPillDefaults.contentColor]). Tappable through [onClick], with Material's 48dp
 * touch target around the visible 32dp; [contentDescription] replaces the bare "31%" for TalkBack.
 *
 * @param progress fraction complete. `NaN` reads as `0f`; everything else is clamped to `0f..1f`.
 */
@Composable
fun NimazProgressPill(
    progress: Float,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val safeProgress = if (progress.isNaN()) 0f else progress.coerceIn(0f, 1f)
    val done = safeProgress >= 1f
    val colors = NimazProgressPillDefaults.colors(MaterialTheme.colorScheme)
    val shown = if (done) stringResource(R.string.done) else label
    Surface(
        onClick = onClick,
        modifier = modifier.semantics {
            role = Role.Button
            if (contentDescription != null) this.contentDescription = contentDescription
        },
        shape = CircleShape,
        color = if (done) colors.doneFill else colors.track,
        contentColor = if (done) colors.doneContent else colors.content,
    ) {
        Box(
            modifier = Modifier
                .height(NimazProgressPillHeight)
                .defaultMinSize(minWidth = NimazProgressPillMinWidth),
            contentAlignment = Alignment.Center,
        ) {
            if (!done) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .wrapFill(safeProgress)
                        .testTag(NimazProgressPillFillTag)
                        .background(colors.fill)
                )
            } else {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .testTag(NimazProgressPillFillTag)
                )
            }
            Text(
                text = shown,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    // Tabular figures, so "9%" → "10%" does not nudge the pill's width per digit.
                    fontFeatureSettings = "tnum",
                ),
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
    }
}

/** Lays the fill out at [fraction] of the pill's width, from the start edge. */
private fun Modifier.wrapFill(fraction: Float): Modifier = layout { measurable, constraints ->
    val width = (constraints.maxWidth * fraction).toInt()
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) { placeable.placeRelative(0, 0) }
}.fillMaxHeight()

/** The pill's colours for one scheme. */
@Immutable
data class NimazProgressPillColors(
    val track: Color,
    val fill: Color,
    val content: Color,
    val doneFill: Color,
    val doneContent: Color,
)

/** The colour rules behind [NimazProgressPill], pure so they can be checked on their own. */
object NimazProgressPillDefaults {

    fun colors(scheme: ColorScheme): NimazProgressPillColors = NimazProgressPillColors(
        // Highest, not High: the reader's glass action group is `surfaceContainer`, and on the
        // light theme `surfaceContainerHigh` is the same grey, so the empty part of the pill
        // vanished into the group and 31% read as a half-moon. One step up holds in both themes.
        track = scheme.surfaceContainerHighest,
        fill = scheme.primaryContainer,
        content = contentColor(scheme),
        doneFill = scheme.primary,
        doneContent = scheme.onPrimary,
    )

    /**
     * The label colour over a part-filled pill: the candidate whose *worse* contrast — over the
     * fill or over the track — is the higher, so the label reads wherever the fill edge falls.
     */
    fun contentColor(scheme: ColorScheme): Color =
        listOf(scheme.onPrimaryContainer, scheme.onSurface).maxBy {
            minOf(
                NimazPillDefaults.contrastRatio(it, scheme.primaryContainer),
                NimazPillDefaults.contrastRatio(it, scheme.surfaceContainerHighest),
            )
        }
}

private val NimazProgressPillHeight = 32.dp
private val NimazProgressPillMinWidth = 72.dp

/** The fill block inside a [NimazProgressPill]; full width (unpainted) when done. */
const val NimazProgressPillFillTag = "nimaz_progress_pill_fill"

// ==================== PREVIEWS ====================

@Composable
private fun NimazProgressPillShowcase() {
    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        listOf(0.03f, 0.31f, 0.74f, 1f).forEach { p ->
            NimazProgressPill(progress = p, label = "${(p * 100).toInt()}%", onClick = {})
        }
    }
}

@Preview(showBackground = true, name = "NimazProgressPill — Light")
@Composable
private fun NimazProgressPillLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) { NimazProgressPillShowcase() }
}

@Preview(
    showBackground = true, name = "NimazProgressPill — Dark",
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
@Composable
private fun NimazProgressPillDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) { NimazProgressPillShowcase() }
}
