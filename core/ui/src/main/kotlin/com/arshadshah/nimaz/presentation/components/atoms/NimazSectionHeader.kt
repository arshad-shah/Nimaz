package com.arshadshah.nimaz.presentation.components.atoms

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.theme.NimazTheme

/**
 * A section's title row.
 *
 * @param trailingText a static note on the right ("12 complete days"). Drawn in
 *   `onSurfaceVariant`, not the primary colour, because it is not tappable — teal is reserved for
 *   the [showSeeAll] link, which is. For a tappable trailing action use [showSeeAll] or
 *   [trailingContent] with a real button.
 */
@Composable
fun NimazSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailingText: String? = null,
    showSeeAll: Boolean = false,
    seeAllText: String = stringResource(R.string.quran_home_see_all),
    onSeeAllClick: () -> Unit = {},
    trailingContent: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            // See NimazSectionTitle: one declaration, 56 call sites.
            modifier = Modifier
                .weight(1f)
                .semantics { heading() }
        )
        when {
            trailingContent != null -> trailingContent()
            showSeeAll -> Text(
                text = seeAllText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable(onClick = onSeeAllClick)
            )

            // Metadata, not a link: no click action, so not the primary teal "See all" uses.
            // Painting a plain count in the link colour invited taps that did nothing.
            trailingText != null -> Text(
                text = trailingText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 400, name = "NimazSectionHeader - Default")
@Composable
private fun NimazSectionHeaderPreview() {
    NimazTheme {
        NimazSectionHeader(
            title = "Daily Practice",
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Preview(showBackground = true, widthDp = 400, name = "NimazSectionHeader - With See All")
@Composable
private fun NimazSectionHeaderSeeAllPreview() {
    NimazTheme {
        NimazSectionHeader(
            title = "Prayer Times",
            showSeeAll = true,
            onSeeAllClick = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}
