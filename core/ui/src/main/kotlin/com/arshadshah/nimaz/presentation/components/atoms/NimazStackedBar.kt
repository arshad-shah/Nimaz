package com.arshadshah.nimaz.presentation.components.atoms

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.theme.NimazTheme

/**
 * One part of a [NimazStackedBar]: a count, the colour it is drawn in, and the label a screen
 * reader says for it.
 */
data class NimazBarSegment(
    val value: Int,
    val color: Color,
    val label: String,
)

/**
 * A single bar split into parts that add up to a whole — the prayers in a range as on time, late,
 * made up and not prayed; a Ramadan as fasted, excused and not fasted.
 *
 * Each part's width is its share of the **sum of the parts**, so the bar always fills its width
 * when anything is in it; a zero part takes no space. With nothing in any part it draws only the
 * empty track. Pair it with [NimazLegendItem]s in the same colours — the bar says *how much*, the
 * legend says *of what*.
 *
 * Not [NimazProgressTrack]: a progress bar has one filled part and a remainder that means "not
 * yet". Here every part means something, and none of them is a remainder.
 *
 * It speaks as one node: [contentDescription] if given, otherwise each non-zero part's label and
 * value in order ("On time 20, Late 3"), so a screen reader hears the numbers the colours carry.
 */
@Composable
fun NimazStackedBar(
    segments: List<NimazBarSegment>,
    modifier: Modifier = Modifier,
    height: Dp = 10.dp,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    contentDescription: String? = null,
) {
    val shown = segments.filter { it.value > 0 }
    val spoken = contentDescription ?: shown.joinToString(", ") { "${it.label} ${it.value}" }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(trackColor)
            .semantics { this.contentDescription = spoken },
    ) {
        shown.forEach { segment ->
            Box(
                modifier = Modifier
                    .weight(segment.value.toFloat())
                    .fillMaxHeight()
                    .background(segment.color),
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 320)
@Composable
private fun NimazStackedBarPreview() {
    NimazTheme {
        NimazStackedBar(
            segments = listOf(
                NimazBarSegment(20, NimazColors.StatusColors.Prayed, "On time"),
                NimazBarSegment(3, NimazColors.StatusColors.Pending, "Late"),
                NimazBarSegment(1, NimazColors.StatusColors.Qada, "Made up"),
                NimazBarSegment(2, NimazColors.FastingColors.NotFasted, "Not prayed"),
            ),
        )
    }
}
