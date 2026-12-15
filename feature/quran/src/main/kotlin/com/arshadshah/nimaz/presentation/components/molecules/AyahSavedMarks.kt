package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.theme.NimazPalette

/**
 * What the reader has done to one verse: bookmarked it, favourited it, written a note on it.
 *
 * The verse list and both Mushaf renderers draw the same three glyphs from this (#718). The
 * Mushaf pages used to take no such input at all, so a verse marked in list view showed nothing
 * once the reader switched to the page.
 */
@Immutable
data class AyahMarkers(
    val isBookmarked: Boolean = false,
    val isFavourite: Boolean = false,
    val hasNote: Boolean = false,
) {
    /** Whether there is anything to draw. */
    val isEmpty: Boolean get() = !isBookmarked && !isFavourite && !hasNote

    /** How many glyphs [AyahSavedMarks] draws for this verse. */
    val count: Int get() = listOf(isBookmarked, isFavourite, hasNote).count { it }

    companion object {
        val NONE = AyahMarkers()
    }
}

/**
 * Every marked verse, by ayah id, from the reader's three live sources. A verse with no mark is
 * absent rather than mapped to [AyahMarkers.NONE], so a page's lookup stays a handful of entries.
 */
fun ayahMarkersOf(
    bookmarkedAyahIds: Set<Int>,
    favouriteAyahIds: Set<Int>,
    ayahNotes: Map<Int, String>,
): Map<Int, AyahMarkers> =
    (bookmarkedAyahIds + favouriteAyahIds + ayahNotes.keys).associateWith { id ->
        AyahMarkers(
            isBookmarked = id in bookmarkedAyahIds,
            isFavourite = id in favouriteAyahIds,
            hasNote = id in ayahNotes,
        )
    }

/**
 * Bookmark, heart, note — whichever of them apply, in the colours the ayah sheet uses.
 *
 * Glyphs rather than the filled circles the sheet draws: this sits beside a verse number in a
 * reading column, or beside a verse's end marker on a Mushaf page, and three more tinted circles
 * per verse is the permanent action pill coming back by another route. Draws nothing when
 * [markers] is empty.
 */
@Composable
internal fun AyahSavedMarks(
    markers: AyahMarkers,
    modifier: Modifier = Modifier,
    iconSize: Dp = 14.dp,
    spacing: Dp = 3.dp,
) {
    if (markers.isEmpty) return
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (markers.isBookmarked) {
            NimazIcon(
                imageVector = Icons.Filled.Bookmark,
                contentDescription = stringResource(R.string.ayah_action_bookmark),
                tint = NimazColors.QuranColors.BookmarkPrimary,
                iconSize = iconSize,
            )
        }
        if (markers.isFavourite) {
            NimazIcon(
                imageVector = Icons.Filled.Favorite,
                contentDescription = stringResource(R.string.ayah_action_favourite),
                tint = NimazPalette.Red500,
                iconSize = iconSize,
            )
        }
        if (markers.hasNote) {
            NimazIcon(
                imageVector = Icons.Filled.EditNote,
                contentDescription = stringResource(R.string.ayah_action_note),
                tint = NimazPalette.Violet500,
                iconSize = iconSize,
            )
        }
    }
}
