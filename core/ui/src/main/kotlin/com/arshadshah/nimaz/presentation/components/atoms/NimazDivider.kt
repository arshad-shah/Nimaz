package com.arshadshah.nimaz.presentation.components.atoms

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.presentation.theme.NimazTheme

/**
 * A horizontal hairline that fills its container's width.
 *
 * [alpha] **replaces** [color]'s own alpha rather than multiplying it, so a call site that wants
 * a faint line passes `alpha = 0.4f` with the opaque colour, not `color.copy(alpha = 0.4f)`.
 * For the vertical rule between two side-by-side panes, use [NimazVerticalDivider]; inside a
 * `NimazMenuGroup`, use `NimazMenuDivider`, which knows the group's insets and raised-surface
 * contrast.
 */
@Composable
fun NimazDivider(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.outlineVariant,
    thickness: Dp = 1.dp,
    alpha: Float = 1f
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(thickness)
            .background(color.copy(alpha = alpha))
    )
}

/**
 * The vertical counterpart of [NimazDivider]: a hairline that fills its container's height —
 * the spine between two Mushaf pages, the rule between two stats in a row.
 *
 * Same colour/thickness/alpha contract as [NimazDivider] ([alpha] replaces [color]'s own alpha).
 * Give it a bounded height (`Modifier.height(…)`, or a parent with `IntrinsicSize.Min`), or it
 * stretches to whatever height the parent allows.
 */
@Composable
fun NimazVerticalDivider(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.outlineVariant,
    thickness: Dp = 1.dp,
    alpha: Float = 1f
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(thickness)
            .background(color.copy(alpha = alpha))
    )
}

@Preview(showBackground = true, widthDp = 400, name = "NimazDivider - Default")
@Composable
private fun NimazDividerPreview() {
    NimazTheme {
        NimazDivider(modifier = Modifier.padding(horizontal = 16.dp))
    }
}

@Preview(showBackground = true, widthDp = 200, heightDp = 60, name = "NimazVerticalDivider")
@Composable
private fun NimazVerticalDividerPreview() {
    NimazTheme {
        Row(modifier = Modifier.padding(16.dp)) {
            NimazVerticalDivider()
        }
    }
}
