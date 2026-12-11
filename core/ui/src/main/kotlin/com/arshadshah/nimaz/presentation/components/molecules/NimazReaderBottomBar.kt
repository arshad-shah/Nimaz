package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import com.arshadshah.nimaz.presentation.components.atoms.NavArrowDirection
import com.arshadshah.nimaz.presentation.components.atoms.NimazActionPill
import com.arshadshah.nimaz.presentation.components.atoms.NimazNavArrowButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazPillSize
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode

/**
 * The shared reader bottom bar used by the Dua, Hadith and Tafseer readers: prev/next arrows
 * flanking a [NimazActionPill] (whose contents the caller supplies via [actions]) in a single
 * row, with the position beneath it as "current / total". When [pageCount] <= 1 only the pill
 * shows (no arrows or indicator).
 *
 * The arrows are [ARROW_SIZE] — the pill's own height — and sit on its centre line. They used
 * to be 48dp beside a pill that had grown to 60dp, so the row looked stepped.
 *
 * The position is **always** text. Short pagers used to get dots and long ones a counter, so the
 * Dua reader said where you were in one way and the Hadith reader in another; "1 / 2" reads the
 * same in every reader and to TalkBack.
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
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (hasPager) {
                NimazNavArrowButton(
                    direction = NavArrowDirection.PREVIOUS,
                    enabled = canGoPrevious,
                    onClick = onPrev,
                    contentDescription = prevContentDescription,
                    size = ARROW_SIZE,
                )
            }
            NimazActionPill(content = actions)
            if (hasPager) {
                NimazNavArrowButton(
                    direction = NavArrowDirection.NEXT,
                    enabled = canGoNext,
                    onClick = onNext,
                    contentDescription = nextContentDescription,
                    size = ARROW_SIZE,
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

/** The arrows' size: a regular [NimazActionPill]'s height (48dp buttons inside 6dp). */
private val ARROW_SIZE = NimazPillSize.REGULAR.button + NimazPillSize.REGULAR.padding * 2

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
