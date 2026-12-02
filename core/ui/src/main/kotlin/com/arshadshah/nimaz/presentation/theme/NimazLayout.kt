package com.arshadshah.nimaz.presentation.theme

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.max

/**
 * The screen-level layout tokens every screen shares (U9, U26, U29).
 */
object NimazLayout {
    /**
     * The one side margin between the screen edge and its first card. Screens used 12, 16 and
     * 20dp, so content edges jumped as you moved between them; every screen uses this now.
     */
    val ScreenGutter: Dp = 16.dp
}

/**
 * Fills the available width up to [maxWidth] and centres itself in what is left.
 *
 * On a phone pass `Dp.Unspecified` (which [AdaptiveSpacing.maxContentWidth] and
 * [AdaptiveSpacing.maxFormWidth] return there) and nothing changes; on a tablet the content stops
 * at a readable width instead of running edge to edge, where a prayer's name and its time ended
 * up a whole tablet-width apart.
 *
 * ```kotlin
 * LazyColumn(modifier = Modifier.fillMaxSize().nimazContentWidth(AdaptiveSpacing.maxContentWidth()))
 * ```
 */
fun Modifier.nimazContentWidth(maxWidth: Dp): Modifier =
    if (maxWidth == Dp.Unspecified) {
        this.fillMaxWidth()
    } else {
        this
            .fillMaxWidth()
            .wrapContentWidth(Alignment.CenterHorizontally)
            .widthIn(max = maxWidth)
            // ...and the content takes the whole capped width, whatever it would measure to.
            .fillMaxWidth()
    }

/**
 * Grid columns that keep the phone layout exactly and add columns as the window widens (U26).
 *
 * A fixed `GridCells.Fixed(2)` gives two ~170dp tiles on a phone and two ~600dp tiles on a
 * tablet. This gives [phoneColumns] columns until each would be wider than [maxCellWidth], then
 * as many as it takes to keep every tile at or under it.
 */
class NimazGridCells(
    private val phoneColumns: Int,
    private val maxCellWidth: Dp,
) : GridCells {
    init {
        require(phoneColumns > 0) { "phoneColumns must be positive" }
    }

    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): List<Int> {
        val maxCell = maxCellWidth.roundToPx()
        val needed = ceil((availableSize + spacing).toDouble() / (maxCell + spacing)).toInt()
        val count = max(phoneColumns, needed)
        val gridWithoutSpacing = availableSize - spacing * (count - 1)
        val slot = gridWithoutSpacing / count
        val remainder = gridWithoutSpacing % count
        return List(count) { slot + if (it < remainder) 1 else 0 }
    }

    override fun equals(other: Any?): Boolean =
        other is NimazGridCells && other.phoneColumns == phoneColumns &&
            other.maxCellWidth == maxCellWidth

    override fun hashCode(): Int = phoneColumns * 31 + maxCellWidth.hashCode()
}
