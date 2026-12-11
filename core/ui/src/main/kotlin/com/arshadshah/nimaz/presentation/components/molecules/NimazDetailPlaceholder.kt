package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconWell
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconWellSize
import com.arshadshah.nimaz.presentation.theme.NimazTheme

/**
 * What a two-pane screen's detail pane shows before anything is chosen (U12).
 *
 * Duas, Hadith, Names, Quran, Khatam, More and Settings opened on a tablet with a blank right
 * half, which reads as a pane that failed to load. This says what to do instead: a Material icon
 * in a well, "Choose a surah", "It opens here."
 *
 * @param title what to pick, e.g. "Choose a surah".
 * @param message the line under it; defaults to "It opens here."
 */
@Composable
fun NimazDetailPlaceholder(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.AutoMirrored.Filled.MenuBook,
    message: String = stringResource(R.string.detail_placeholder_message),
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag(NimazDetailPlaceholderDefaults.TestTag),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NimazIconWell(
                icon = icon,
                color = MaterialTheme.colorScheme.primary,
                size = NimazIconWellSize.LARGE,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Shared values for [NimazDetailPlaceholder]. */
object NimazDetailPlaceholderDefaults {
    /** Test tag on the placeholder's root, for the two-pane screens' tests. */
    const val TestTag: String = "detail_placeholder"
}

@Preview(showBackground = true, widthDp = 500, heightDp = 400)
@Composable
private fun NimazDetailPlaceholderPreview() {
    NimazTheme { NimazDetailPlaceholder(title = "Choose a surah") }
}
