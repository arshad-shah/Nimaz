package com.arshadshah.nimaz.presentation.components.organisms

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R as CoreR
import com.arshadshah.nimaz.domain.model.MakhrajArea
import com.arshadshah.nimaz.domain.model.QaidaCell
import com.arshadshah.nimaz.domain.model.QaidaLetter
import com.arshadshah.nimaz.domain.model.TokenType
import com.arshadshah.nimaz.feature.content.R
import com.arshadshah.nimaz.presentation.components.atoms.ArabicTextSize
import com.arshadshah.nimaz.presentation.components.atoms.HarakatArabicText
import com.arshadshah.nimaz.presentation.components.atoms.NimazButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazButtonVariant
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButtonSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButtonStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcons
import com.arshadshah.nimaz.presentation.components.molecules.makhrajLabel
import com.arshadshah.nimaz.presentation.theme.NimazSpacing
import com.arshadshah.nimaz.presentation.theme.NimazTheme

/**
 * "Tap a cell: say it big." The body of the sheet a cell opens: the sound huge, with only its
 * taught mark coloured; what it says; the letter it is built on (a button that opens the letter
 * card) and where in the mouth that letter is said; then previous / speaker / next, and
 * "I read it", which counts the cell.
 *
 * The speaker appears only when [audioReady] — no recordings exist yet, and the sheet must work
 * fully without them. When they arrive, the same sheet plays them.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QaidaCellSheet(
    cell: QaidaCell,
    letter: QaidaLetter?,
    showTransliteration: Boolean,
    audioReady: Boolean,
    isPlaying: Boolean,
    isRead: Boolean,
    hasPrevious: Boolean,
    hasNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onPlay: () -> Unit,
    onStop: () -> Unit,
    onReadIt: () -> Unit,
    onOpenLetter: (QaidaLetter) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = NimazSpacing.Large),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(NimazSpacing.Medium),
    ) {
        HarakatArabicText(
            text = cell.textArabic,
            highlightGroup = cell.highlightGroup,
            size = ArabicTextSize.DISPLAY,
            modifier = Modifier.fillMaxWidth(),
        )
        if (showTransliteration && cell.transliteration.isNotBlank()) {
            Text(
                text = cell.transliteration,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
            )
        }
        if (letter != null) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(NimazSpacing.Small, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(NimazSpacing.Small),
                modifier = Modifier.fillMaxWidth(),
            ) {
                NimazButton(
                    text = stringResource(R.string.qaida_letter_chip, letter.nameTransliteration),
                    onClick = { onOpenLetter(letter) },
                    variant = NimazButtonVariant.QUIET,
                    leadingIcon = Icons.Filled.Translate,
                )
                Surface(
                    shape = RoundedCornerShape(15.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = NimazSpacing.Large, vertical = NimazSpacing.Small),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(NimazSpacing.Small),
                    ) {
                        NimazIcon(Icons.Filled.Face, contentDescription = null, iconSize = 18.dp)
                        Text(
                            text = stringResource(CoreR.string.qaida_made_with_format, makhrajLabel(letter.makhrajArea)),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
        cell.notes?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NimazIconButton(
                icon = NimazIcons.Previous,
                onClick = onPrevious,
                enabled = hasPrevious,
                style = NimazIconButtonStyle.FILLED_TONAL,
                size = NimazIconButtonSize.EXTRA_LARGE,
                contentDescription = stringResource(R.string.qaida_previous_sound),
            )
            if (audioReady) {
                NimazIconButton(
                    icon = if (isPlaying) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                    onClick = if (isPlaying) onStop else onPlay,
                    modifier = Modifier.size(88.dp),
                    style = NimazIconButtonStyle.FILLED,
                    size = NimazIconButtonSize.EXTRA_LARGE,
                    contentDescription = stringResource(if (isPlaying) R.string.qaida_stop_sound else R.string.qaida_play_sound),
                )
            } else {
                Spacer(Modifier.size(88.dp))
            }
            NimazIconButton(
                icon = NimazIcons.Next,
                onClick = onNext,
                enabled = hasNext,
                style = NimazIconButtonStyle.FILLED_TONAL,
                size = NimazIconButtonSize.EXTRA_LARGE,
                contentDescription = stringResource(R.string.qaida_next_sound),
            )
        }
        NimazButton(
            text = stringResource(R.string.qaida_i_read_it),
            onClick = onReadIt,
            leadingIcon = Icons.Filled.Check,
            variant = if (isRead) NimazButtonVariant.QUIET else NimazButtonVariant.PRIMARY,
            fullWidth = true,
            modifier = Modifier.heightIn(min = 56.dp),
        )
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun QaidaCellSheetPreview() {
    NimazTheme {
        QaidaCellSheet(
            cell = QaidaCell(1, 1, 4, 1, "تَ", "ta", TokenType.HARAKAH, "k", "", "fatha", 3, null),
            letter = QaidaLetter(
                3, "ت", "تاء", "taa", "ت", "تـ", "ـتـ", "ـت", true, MakhrajArea.LISAN,
                "Tip of the tongue", null, "taa", "", 3,
            ),
            showTransliteration = true, audioReady = false, isPlaying = false, isRead = false,
            hasPrevious = true, hasNext = true, onPrevious = {}, onNext = {}, onPlay = {}, onStop = {},
            onReadIt = {}, onOpenLetter = {},
        )
    }
}
