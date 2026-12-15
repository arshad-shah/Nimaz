package com.arshadshah.nimaz.presentation.foundation.geometry

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import kotlin.math.cos
import kotlin.math.sin

/**
 * Shared path builders for the Quran "manuscript" ornament language — the
 * shamsa medallion and the small bud/finial marks.
 *
 * These are the single source of geometry so every Quran ornament (the
 * surah-list number medallion, page frames, …) is drawn
 * by the same code and can never drift apart. Keep them free of colour/size
 * policy — callers own the paint.
 */

private fun polar(center: Offset, radius: Float, degrees: Float): Offset {
    val rad = Math.toRadians(degrees.toDouble())
    return Offset(
        center.x + radius * cos(rad).toFloat(),
        center.y + radius * sin(rad).toFloat(),
    )
}

/** Ring of [lobes] outward scallops around [c]; lobe apex lands ~ on radius [r]. */
// The path builders below are public for the same reason as `NimazToneColors`: they are
// generic geometry, drawn with from feature modules across the module boundary.
fun scallopPath(c: Offset, r: Float, lobes: Int, anchor: Float, control: Float): Path {
    val step = 360f / lobes
    return Path().apply {
        val start = polar(c, r * anchor, -90f)
        moveTo(start.x, start.y)
        for (i in 0 until lobes) {
            val cp = polar(c, r * control, -90f + (i + 0.5f) * step)
            val p = polar(c, r * anchor, -90f + (i + 1f) * step)
            quadraticTo(cp.x, cp.y, p.x, p.y)
        }
        close()
    }
}

/** Small solid diamond centred on [c] with half-diagonal [r] — the bud/finial mark. */
fun diamondPath(c: Offset, r: Float): Path = Path().apply {
    moveTo(c.x, c.y - r); lineTo(c.x + r, c.y)
    lineTo(c.x, c.y + r); lineTo(c.x - r, c.y)
    close()
}

/** Circle centred on [c] with radius [r]. */
fun circlePath(c: Offset, r: Float): Path = Path().apply {
    addOval(Rect(c.x - r, c.y - r, c.x + r, c.y + r))
}
