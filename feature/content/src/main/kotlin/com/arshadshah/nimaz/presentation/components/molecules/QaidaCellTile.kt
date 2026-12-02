package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.feature.content.R as FeatureR
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.text.style.TextAlign
import com.arshadshah.nimaz.domain.model.QaidaCell
import com.arshadshah.nimaz.domain.model.TokenType
import com.arshadshah.nimaz.presentation.components.atoms.ArabicTextSize
import com.arshadshah.nimaz.presentation.components.atoms.HarakatArabicText
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardDefaults
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconVariant
import com.arshadshah.nimaz.presentation.theme.NimazCornerRadius
import com.arshadshah.nimaz.presentation.theme.NimazSpacing
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode

/**
 * A single tappable Qaida cell (one sound) on a lesson line: the Arabic big, with only the mark
 * the lesson teaches coloured, and (optionally) its transliteration underneath. A big touch target
 * (at least 72 × 88dp) for a child's finger.
 *
 * [isSelected] (the cell open in the sound sheet) draws the accent outline; [isPlaying] fills it
 * teal while its sound plays; [isCompleted] (read or heard) shows a small check in the corner.
 */
@Composable
fun QaidaCellTile(
    cell: QaidaCell,
    isPlaying: Boolean,
    showTransliteration: Boolean,
    onTap: (QaidaCell) -> Unit,
    modifier: Modifier = Modifier,
    isCompleted: Boolean = false,
    isSelected: Boolean = false,
) {
    val container by animateColorAsState(
        when {
            isPlaying -> MaterialTheme.colorScheme.primary
            isSelected -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surface
        },
        label = "cellContainer",
    )
    val elevation by animateDpAsState(if (isPlaying) 6.dp else 0.dp, label = "cellElevation")
    val translitColor = when {
        isPlaying -> MaterialTheme.colorScheme.onPrimary
        isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val name = cell.transliteration.ifBlank { cell.textArabic }
    val cellDescription = if (isCompleted) {
        stringResource(FeatureR.string.qaida_a11y_cell_read, name)
    } else {
        stringResource(FeatureR.string.qaida_a11y_cell, name)
    }

    Box(modifier = modifier) {
        NimazCard(
            onClick = { onTap(cell) },
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minWidth = 72.dp, minHeight = 88.dp)
                .semantics {
                    contentDescription = cellDescription
                },
            selected = isSelected || isPlaying,
            shape = RoundedCornerShape(NimazCornerRadius.Large),
            colors = NimazCardDefaults.selectable(
                container = container,
                content = MaterialTheme.colorScheme.onSurface,
                border = MaterialTheme.colorScheme.outlineVariant,
                activeContainer = container,
                activeContent = MaterialTheme.colorScheme.onSurface,
                activeBorder = MaterialTheme.colorScheme.primary,
            ),
            elevation = elevation,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = NimazSpacing.Small, vertical = NimazSpacing.Small),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                HarakatArabicText(
                    text = cell.textArabic,
                    highlightGroup = cell.highlightGroup,
                    size = ArabicTextSize.EXTRA_LARGE,
                    playing = isPlaying,
                )
                if (showTransliteration && cell.transliteration.isNotBlank()) {
                    Text(
                        text = cell.transliteration,
                        style = MaterialTheme.typography.labelLarge,
                        color = translitColor,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        // "Read" check in the top-start corner (hidden while playing).
        if (isCompleted && !isPlaying) {
            NimazIcon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                variant = NimazIconVariant.PRIMARY,
                size = NimazIconSize.SMALL,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface),
            )
        }
    }
}


// ==================== PREVIEWS ====================

private fun sampleQaidaCell(
    id: Int = 1,
    textArabic: String = "بَ",
    transliteration: String = "ba",
) = QaidaCell(
    id = id,
    lineId = 1,
    lessonId = 1,
    position = id,
    textArabic = textArabic,
    transliteration = transliteration,
    tokenType = TokenType.SYLLABLE,
    audioKey = "ba",
    audioPath = "",
    highlightGroup = "fatha",
    letterId = 2,
    notes = null,
)

@Composable
private fun QaidaCellTileShowcase() {
    Row(
        modifier = Modifier.padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        QaidaCellTile(
            cell = sampleQaidaCell(id = 1, textArabic = "بَ", transliteration = "ba"),
            isPlaying = false,
            showTransliteration = true,
            onTap = {},
        )
        QaidaCellTile(
            cell = sampleQaidaCell(id = 2, textArabic = "بِ", transliteration = "bi"),
            isPlaying = true,
            showTransliteration = true,
            onTap = {},
        )
        QaidaCellTile(
            cell = sampleQaidaCell(id = 3, textArabic = "بُ", transliteration = "bu"),
            isPlaying = false,
            showTransliteration = true,
            onTap = {},
            isCompleted = true,
        )
    }
}

@Preview(showBackground = true, name = "Qaida Cell Tile — Light")
@Composable
private fun QaidaCellTileLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) {
        QaidaCellTileShowcase()
    }
}

@Preview(showBackground = true, name = "Qaida Cell Tile — Dark")
@Composable
private fun QaidaCellTileDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) {
        QaidaCellTileShowcase()
    }
}
