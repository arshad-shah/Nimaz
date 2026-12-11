package com.arshadshah.nimaz.presentation.components.organisms

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.domain.model.LineType
import com.arshadshah.nimaz.domain.model.QaidaCell
import com.arshadshah.nimaz.domain.model.QaidaLine
import com.arshadshah.nimaz.domain.model.QaidaLineContent
import com.arshadshah.nimaz.domain.model.TokenType
import com.arshadshah.nimaz.feature.content.R
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardDefaults
import com.arshadshah.nimaz.presentation.components.molecules.QaidaCellTile
import com.arshadshah.nimaz.presentation.components.molecules.QaidaPlayLineButton
import com.arshadshah.nimaz.presentation.theme.NimazLayout
import com.arshadshah.nimaz.presentation.theme.NimazSpacing
import com.arshadshah.nimaz.presentation.theme.NimazTheme

/** What a lesson's lines need to draw: the same for every line, so it travels as one value. */
data class QaidaLinesState(
    val selectedCellId: Int? = null,
    val playingCellId: Int? = null,
    val completedCellIds: Set<Int> = emptySet(),
    val showTransliteration: Boolean = true,
    /** Recordings exist for this lesson; only then is "play line" offered. */
    val audioReady: Boolean = false,
)

/**
 * A lesson laid out like a printed qaida page: one item per line, in order. A `HEADING` line is
 * its instruction, as a heading; every other line is a card of big cells, right to left, with
 * its instruction (if it has one) above them.
 */
fun LazyListScope.qaidaLessonLines(
    lines: List<QaidaLineContent>,
    state: QaidaLinesState,
    onCellTap: (QaidaCell) -> Unit,
    onPlayLine: (Int) -> Unit,
    instruction: @Composable (QaidaLine) -> String?,
) {
    items(lines, key = { it.line.id }) { line ->
        if (line.line.lineType == LineType.HEADING || line.cells.isEmpty()) {
            val text = instruction(line.line)
            if (text != null) QaidaLineHeading(text)
        } else {
            QaidaLineCard(
                line = line,
                state = state,
                onCellTap = onCellTap,
                onPlayLine = onPlayLine,
                instruction = instruction(line.line),
                modifier = Modifier.padding(horizontal = NimazLayout.ScreenGutter),
            )
        }
    }
}

@Composable
fun QaidaLineHeading(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = NimazLayout.ScreenGutter + NimazSpacing.Small, vertical = NimazSpacing.Small)
            .semantics { heading() },
    )
}

/**
 * One line of a lesson: its number (and a "play line" button when recordings exist), an optional
 * instruction, and its cells in equal columns, right to left. The column count follows the
 * width and the longest word on the line, so a cell is never narrower than its Arabic at the
 * current text size, with the cells spread evenly over the rows (see [qaidaLineColumns]).
 */
@Composable
fun QaidaLineCard(
    line: QaidaLineContent,
    state: QaidaLinesState,
    onCellTap: (QaidaCell) -> Unit,
    onPlayLine: (Int) -> Unit,
    modifier: Modifier = Modifier,
    instruction: String? = null,
) {
    NimazCard(
        modifier = modifier.fillMaxWidth(),
        colors = NimazCardDefaults.colors(
            container = MaterialTheme.colorScheme.surfaceContainerLow,
            content = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Column(
            modifier = Modifier.padding(NimazSpacing.Medium),
            verticalArrangement = Arrangement.spacedBy(NimazSpacing.Small),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(NimazSpacing.Small),
            ) {
                Text(
                    text = stringResource(R.string.qaida_line_label, line.line.lineNumber),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (state.audioReady) {
                    QaidaPlayLineButton(onClick = { onPlayLine(line.line.id) })
                }
            }
            if (instruction != null) {
                Text(
                    text = instruction,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val columns = qaidaLineColumns(maxWidth, line.cells, LocalDensity.current.fontScale)
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Column(verticalArrangement = Arrangement.spacedBy(NimazSpacing.Small)) {
                        line.cells.chunked(columns).forEach { row ->
                            // On a wide pane a cell stops at 168dp rather than stretching across it.
                            Row(
                                modifier = Modifier.widthIn(max = (MAX_CELL_WIDTH + 8.dp) * columns),
                                horizontalArrangement = Arrangement.spacedBy(NimazSpacing.Small),
                            ) {
                                row.forEach { cell ->
                                    // The cell content is laid out left to right again inside.
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        QaidaCellTile(
                                            cell = cell,
                                            isPlaying = cell.id == state.playingCellId,
                                            isSelected = cell.id == state.selectedCellId,
                                            isCompleted = cell.id in state.completedCellIds,
                                            showTransliteration = state.showTransliteration,
                                            onTap = onCellTap,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val MAX_CELL_WIDTH = 168.dp

/**
 * How many columns a line's cells are laid out in. Each cell needs room for its longest Arabic
 * (about 20dp per letter at the reader's size, scaled with the system text size) plus padding,
 * and never less than 72dp; at most six fit a row.
 *
 * The rows are then **balanced**: the line takes as few rows as the width allows, and the cells
 * are spread evenly across them. Six cells where five fit are two rows of three, not five and an
 * orphan — the orphan read as a separate line and left a cell-sized hole beside it.
 */
internal fun qaidaLineColumns(width: Dp, cells: List<QaidaCell>, fontScale: Float): Int {
    val letters = cells.maxOfOrNull { cell -> cell.textArabic.count { !it.isQaidaMark() } } ?: 1
    val need = ((letters * 20f + 28f) * fontScale).coerceAtLeast(72f)
    val gap = 8f
    val count = cells.size.coerceAtLeast(1)
    val fit = ((width.value + gap) / (need + gap)).toInt().coerceIn(1, minOf(6, count))
    val rows = (count + fit - 1) / fit
    return (count + rows - 1) / rows
}

private fun Char.isQaidaMark(): Boolean = code in 0x064B..0x065F || code == 0x0670

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun QaidaLineCardPreview() {
    fun cell(id: Int, arabic: String, translit: String, group: String) = QaidaCell(
        id, 1, 4, id, arabic, translit, TokenType.HARAKAH, "k$id", "", group, 3, null,
    )
    NimazTheme {
        QaidaLineCard(
            line = QaidaLineContent(
                QaidaLine(1, 4, 3, LineType.PRACTICE, null, null, 3),
                listOf(cell(1, "تَ", "ta", "fatha"), cell(2, "تِ", "ti", "kasra"), cell(3, "تُ", "tu", "damma")),
            ),
            state = QaidaLinesState(selectedCellId = 1, completedCellIds = setOf(2)),
            onCellTap = {},
            onPlayLine = {},
        )
    }
}
