package com.arshadshah.nimaz.presentation.theme

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** U26: a grid keeps its phone columns and adds more on a tablet instead of growing tiles. */
class NimazGridCellsTest {

    private fun columns(cells: NimazGridCells, widthDp: Int, spacingDp: Int = 12): List<Int> =
        with(cells) { Density(1f).calculateCrossAxisCellSizes(widthDp, spacingDp) }

    @Test
    fun `a two-column phone grid stays two columns on every phone width`() {
        val cells = NimazGridCells(phoneColumns = 2, maxCellWidth = 200.dp)
        listOf(328, 343, 379).forEach { assertThat(columns(cells, it)).hasSize(2) }
    }

    @Test
    fun `on a tablet the same grid adds columns and no tile exceeds the cap`() {
        val cells = NimazGridCells(phoneColumns = 2, maxCellWidth = 200.dp)
        val tablet = columns(cells, 1168)
        assertThat(tablet.size).isAtLeast(5)
        assertThat(tablet.max()).isAtMost(200)
        assertThat(tablet.sum() + 12 * (tablet.size - 1)).isEqualTo(1168)
    }

    @Test
    fun `screen gutter is the one 16dp margin`() {
        assertThat(NimazLayout.ScreenGutter).isEqualTo(16.dp)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `a grid needs at least one column`() {
        NimazGridCells(phoneColumns = 0, maxCellWidth = 200.dp)
    }
}
