package com.arshadshah.nimaz.presentation.screens.catalog

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.VerseReference
import com.arshadshah.nimaz.presentation.components.atoms.NimazAssistChip

/**
 * A cited verse — "2:255", or a passage "2:30-39" — that opens the reader there (U19). The
 * chips on the Names and Prophets pages looked and announced as buttons and did nothing. A
 * reference that is not a surah and verse is shown disabled rather than opening the wrong place.
 */
@Composable
internal fun VerseReferenceChip(
    reference: String,
    onOpenVerse: (surah: Int, ayah: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val target = VerseReference.parse(reference)
    val label = stringResource(R.string.catalog_open_verse_format, reference)
    NimazAssistChip(
        onClick = { target?.let { onOpenVerse(it.surah, it.ayah) } },
        label = reference,
        enabled = target != null,
        leadingIcon = Icons.AutoMirrored.Filled.MenuBook,
        modifier = modifier.semantics { contentDescription = label },
    )
}
