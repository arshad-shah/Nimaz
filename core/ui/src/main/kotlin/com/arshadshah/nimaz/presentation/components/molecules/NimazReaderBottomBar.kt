package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.presentation.components.atoms.NimazActionPill
import com.arshadshah.nimaz.presentation.components.atoms.NimazPillActionStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazPillActionButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcons
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode

/**
 * The shared reader bottom bar used by the Dua, Hadith and Tafseer readers: one floating
 * [NimazActionPill] holding the previous arrow, the caller's [actions], and the next arrow as the
 * pill's filled main action, with the position beneath it as "current / total". When
 * [pageCount] <= 1 the arrows and the position are left out and only the actions show.
 *
 * The position is **always** text, and always **under** the pill. Inside it, among buttons, a
 * number read as one more thing to tap (owner, #830). Short pagers used to get dots and long ones
 * a counter, so the readers said where you were in different ways; "1 / 2" reads the same in
 * every reader and to TalkBack.
 *
 * @param canGoPrevious whether the previous arrow is live; by default "not on the first page".
 *   Tafseer overrides it, because its arrows step through a long commentary's pages before
 *   moving on to the neighbouring verse.
 * @param indicator the position text; by default "[currentPage] + 1 / [pageCount]".
 */
@Composable
fun NimazReaderBottomBar(
    currentPage: Int,
    pageCount: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    prevContentDescription: String,
    nextContentDescription: String,
    modifier: Modifier = Modifier,
    canGoPrevious: Boolean = currentPage > 0,
    canGoNext: Boolean = currentPage < pageCount - 1,
    indicator: String? = null,
    actions: @Composable RowScope.() -> Unit
) {
    val hasPager = pageCount > 1

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Material 3 Expressive (#830): one floating toolbar. The arrows sit inside it with the
        // actions — "next" as the pill's filled main action — rather than as two loose circles
        // either side. The position stays underneath as text: inside, among buttons, a number
        // read as one more thing to tap (owner, #830).
        NimazActionPill {
            if (hasPager) {
                NimazPillActionButton(
                    icon = NimazIcons.Previous,
                    contentDescription = prevContentDescription,
                    onClick = onPrev,
                    enabled = canGoPrevious,
                )
            }
            actions()
            if (hasPager) {
                NimazPillActionButton(
                    icon = NimazIcons.Next,
                    contentDescription = nextContentDescription,
                    onClick = onNext,
                    enabled = canGoNext,
                    style = NimazPillActionStyle.PRIMARY,
                )
            }
        }

        if (hasPager) {
            Text(
                text = indicator ?: "${currentPage + 1} / $pageCount",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}


// ==================== PREVIEWS ====================

@Composable
private fun NimazReaderBottomBarShowcase() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Middle page of a short pager (dots indicator)
        NimazReaderBottomBar(
            currentPage = 1,
            pageCount = 4,
            onPrev = {},
            onNext = {},
            prevContentDescription = "Previous page",
            nextContentDescription = "Next page"
        ) {
            com.arshadshah.nimaz.presentation.components.atoms.NimazPillActionButton(
                icon = androidx.compose.material.icons.Icons.Default.Edit,
                contentDescription = "Highlight",
                onClick = {},
                active = true
            )
            com.arshadshah.nimaz.presentation.components.atoms.NimazPillActionButton(
                icon = androidx.compose.material.icons.Icons.Default.Share,
                contentDescription = "Share",
                onClick = {}
            )
        }

        // Long pager (counter indicator instead of dots)
        NimazReaderBottomBar(
            currentPage = 7,
            pageCount = 30,
            onPrev = {},
            onNext = {},
            prevContentDescription = "Previous page",
            nextContentDescription = "Next page"
        ) {
            com.arshadshah.nimaz.presentation.components.atoms.NimazPillActionButton(
                icon = androidx.compose.material.icons.Icons.Default.Share,
                contentDescription = "Share",
                onClick = {}
            )
        }
    }
}

@Preview(showBackground = true, name = "ReaderBottomBar — Light")
@Composable
private fun NimazReaderBottomBarLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) {
        NimazReaderBottomBarShowcase()
    }
}

@Preview(showBackground = true, name = "ReaderBottomBar — Dark")
@Composable
private fun NimazReaderBottomBarDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) {
        NimazReaderBottomBarShowcase()
    }
}
