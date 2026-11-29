package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * How a highlighted verse is painted on a mushaf page: a light wash with a border round it.
 *
 * Both mushaf renderers draw it, so the verse being recited looks the same whichever page layout
 * the reader picked. It is drawn behind the text, once per line the verse occupies on that line,
 * never once per word — a box per word read as a row of chips rather than as one verse.
 */
internal data class MushafAyahHighlightStyle(val fill: Color, val border: Color)

/** Draws [style] round [rect], a verse's extent on one line, slightly outset so ink never touches the border. */
internal fun DrawScope.drawMushafAyahHighlight(rect: Rect, style: MushafAyahHighlightStyle) {
    if (rect.isEmpty) return
    val outset = 3.dp.toPx()
    val box = Rect(
        left = (rect.left - outset).coerceAtLeast(0f),
        top = rect.top,
        right = (rect.right + outset).coerceAtMost(size.width),
        bottom = rect.bottom,
    )
    val corner = CornerRadius(8.dp.toPx())
    drawRoundRect(
        color = style.fill,
        topLeft = Offset(box.left, box.top),
        size = Size(box.width, box.height),
        cornerRadius = corner,
    )
    val stroke = 1.5.dp.toPx()
    drawRoundRect(
        color = style.border,
        topLeft = Offset(box.left + stroke / 2, box.top + stroke / 2),
        size = Size(box.width - stroke, box.height - stroke),
        cornerRadius = corner,
        style = Stroke(width = stroke),
    )
}
