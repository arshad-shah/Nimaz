package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.domain.model.QaidaMark
import com.arshadshah.nimaz.feature.content.R
import com.arshadshah.nimaz.presentation.components.atoms.ArabicTextSize
import com.arshadshah.nimaz.presentation.components.atoms.HarakatArabicText
import com.arshadshah.nimaz.presentation.theme.NimazSpacing
import com.arshadshah.nimaz.presentation.theme.NimazTheme

/**
 * The colour key at the top of a lesson: one chip per mark the lesson teaches, the mark drawn in
 * its colour beside the sound it makes ("a", "i", "u") or its name ("Sukoon"). Nothing at all
 * for a lesson that teaches no single mark, since nothing in it is coloured.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QaidaColourKey(marks: List<QaidaMark>, modifier: Modifier = Modifier) {
    if (marks.isEmpty()) return
    val keyLabel = stringResource(R.string.qaida_colour_key)
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = keyLabel },
        horizontalArrangement = Arrangement.spacedBy(NimazSpacing.Small),
        verticalArrangement = Arrangement.spacedBy(NimazSpacing.Small),
    ) {
        marks.forEach { mark -> QaidaColourKeyChip(mark) }
    }
}

@Composable
private fun QaidaColourKeyChip(mark: QaidaMark) {
    val name = stringResource(QaidaCopy.markNameRes(mark))
    val sound = QaidaCopy.markSoundRes(mark)?.let { stringResource(it) }
    val description = if (sound != null) stringResource(R.string.qaida_colour_key_item, name, sound) else name
    val (sample, group) = QaidaCopy.markSample(mark)
    Surface(
        shape = RoundedCornerShape(percent = 50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clearAndSetSemantics { contentDescription = description },
    ) {
        Row(
            modifier = Modifier.padding(start = NimazSpacing.Medium, end = NimazSpacing.Large),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(NimazSpacing.Small),
        ) {
            HarakatArabicText(text = sample, highlightGroup = group, size = ArabicTextSize.LARGE)
            Text(
                text = sound ?: name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun QaidaColourKeyPreview() {
    NimazTheme {
        QaidaColourKey(listOf(QaidaMark.FATHA, QaidaMark.KASRA, QaidaMark.DAMMA, QaidaMark.SUKOON))
    }
}
