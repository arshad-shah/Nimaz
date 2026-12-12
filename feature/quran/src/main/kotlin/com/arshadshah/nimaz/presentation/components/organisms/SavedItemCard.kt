package com.arshadshah.nimaz.presentation.components.organisms

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.components.atoms.ArabicText
import com.arshadshah.nimaz.presentation.components.atoms.ArabicTextSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.theme.NimazPalette
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode

/** One kind a saved item carries — bookmark, favourite, note, highlight. */
@Immutable
data class SavedItemBadge(val icon: ImageVector, val tint: Color, val label: String)

/**
 * A saved item — a bookmark, a favourite, a note, a highlight — as one card in a list.
 *
 * - **What you saved leads.** A tinted kind tile and the title open the card; the corpus, the
 *   source and the age share one quiet meta line instead of a row of their own.
 * - **Kind is said once**, by the tile's icon and colour (a second kind rides as a corner mark),
 *   not by a coloured spine *and* an upper-case label.
 * - **The Arabic reads as an excerpt**: start-aligned to its own script direction, small, two lines.
 * - **The note is the reader's own words**, so it gets a tinted block rather than grey italics.
 * - **No `⋮`.** The actions live in a [NimazSwipeActions] tray under the card, and are TalkBack
 *   custom actions too. A long swipe runs the destructive one, so the caller backs it with Undo.
 *
 * @param meta quiet context — the corpus, the surah's name, the collection — joined with the age.
 * @param allowFullSwipe off where a stray long swipe would cost something that cannot be undone.
 * @param now a fixed "now", so previews and tests render a stable age.
 */
@Composable
fun SavedItemCard(
    title: String,
    timestamp: Long,
    actions: List<NimazMenuAction>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badges: List<SavedItemBadge> = emptyList(),
    meta: List<String> = emptyList(),
    arabicText: String? = null,
    quote: String? = null,
    note: String? = null,
    allowFullSwipe: Boolean = true,
    state: NimazSwipeActionsState = rememberNimazSwipeActionsState(),
    now: Long = System.currentTimeMillis(),
) {
    NimazSwipeActions(
        actions = actions,
        modifier = modifier,
        allowFullSwipe = allowFullSwipe,
        shape = NimazSwipeActionsDefaults.Shape,
        state = state,
    ) {
        NimazCard(
            modifier = Modifier.fillMaxWidth(),
            onClick = closeOr(onClick),
            tone = NimazTone.NEUTRAL,
            elevation = 0.dp,
            shape = NimazSwipeActionsDefaults.Shape,
        ) {
            CardBody(title, timestamp, now, badges, meta, arabicText, quote, note)
        }
    }
}

@Composable
private fun CardBody(
    title: String,
    timestamp: Long,
    now: Long,
    badges: List<SavedItemBadge>,
    meta: List<String>,
    arabicText: String?,
    quote: String?,
    note: String?,
) {
    Column(Modifier.padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            badges.firstOrNull()?.let { KindTile(it, badges.getOrNull(1)) }
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = if (badges.isEmpty()) 0.dp else 12.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val age = DateUtils.getRelativeTimeSpanString(
                    timestamp, now, DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE,
                ).toString()
                Text(
                    text = (meta.filter { it.isNotBlank() } + age).joinToString("  ·  "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (!arabicText.isNullOrBlank()) {
            ArabicText(
                text = arabicText,
                size = ArabicTextSize.SMALL,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Start,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            )
        }

        if (!quote.isNullOrBlank()) {
            Text(
                text = quote,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 12.dp),
            )
        }

        if (!note.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .padding(top = 12.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                NimazIcon(
                    imageVector = Icons.AutoMirrored.Filled.Notes,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp).padding(top = 1.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun KindTile(primary: SavedItemBadge, secondary: SavedItemBadge?) {
    Box(Modifier.size(44.dp)) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(primary.tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            NimazIcon(primary.icon, contentDescription = primary.label, tint = primary.tint, modifier = Modifier.size(20.dp))
        }
        secondary?.let {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(it.tint),
                contentAlignment = Alignment.Center,
            ) {
                NimazIcon(it.icon, contentDescription = it.label, tint = Color.White, modifier = Modifier.size(10.dp))
            }
        }
    }
}

// ── Previews ──────────────────────────────────────────────────────────────────
// Swipe the first card in Android Studio's interactive preview mode to try the tray and the
// long-swipe delete. Labels come from string resources, as the real screens pass them.

private const val PreviewNow = 1_765_550_000_000L
private const val PreviewDay = 86_400_000L

@Composable
private fun previewActions() = listOf(
    NimazMenuAction(stringResource(R.string.edit_note), Icons.Default.Edit, {}),
    NimazMenuAction(stringResource(R.string.share), Icons.Default.Share, {}),
    NimazMenuAction(stringResource(R.string.delete), Icons.Default.Delete, {}, destructive = true),
)

@Composable
private fun SavedItemCardPreviewList(firstCard: NimazSwipeValue = NimazSwipeValue.Closed) {
    val bookmark = SavedItemBadge(
        Icons.Default.Bookmark, NimazColors.QuranColors.BookmarkPrimary, stringResource(R.string.saved_kind_bookmark),
    )
    val favourite = SavedItemBadge(Icons.Default.Favorite, NimazPalette.Red500, stringResource(R.string.saved_kind_favourite))
    val note = SavedItemBadge(Icons.Default.EditNote, NimazPalette.Violet500, stringResource(R.string.saved_kind_note))
    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SavedItemCard(
            title = "Al-Kahf · 10",
            timestamp = PreviewNow - 3 * PreviewDay,
            now = PreviewNow,
            actions = previewActions(),
            onClick = {},
            badges = listOf(bookmark, note),
            meta = listOf("Quran", "The Cave"),
            arabicText = "إِذْ أَوَى الْفِتْيَةُ إِلَى الْكَهْفِ فَقَالُوا رَبَّنَا آتِنَا مِن لَّدُنكَ رَحْمَةً",
            note = "Read before Jumu'ah — the dua of the youths in the cave.",
            state = rememberNimazSwipeActionsState(firstCard),
        )
        SavedItemCard(
            title = "Sahih al-Bukhari · 1",
            timestamp = PreviewNow - 40 * PreviewDay,
            now = PreviewNow,
            actions = previewActions(),
            onClick = {},
            badges = listOf(favourite),
            meta = listOf("Hadith", "Revelation"),
            quote = "Actions are judged by intentions, and every person will get what they intended.",
        )
        SavedItemCard(
            title = "Al-Baqarah · 255",
            timestamp = PreviewNow - 2 * 3_600_000L,
            now = PreviewNow,
            actions = previewActions(),
            onClick = {},
            badges = listOf(note),
            meta = listOf("Ibn Kathir"),
            quote = "This is Ayat al-Kursi, the greatest ayah in the Book of Allah.",
            note = "Memorise with the kids this week.",
        )
    }
}

@Preview(name = "Saved card — light", widthDp = 400, showBackground = true)
@Composable
private fun SavedItemCardLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) { SavedItemCardPreviewList() }
}

@Preview(name = "Saved card — dark", widthDp = 400, showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun SavedItemCardDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) { SavedItemCardPreviewList() }
}

@Preview(name = "Saved card — actions open", widthDp = 400, showBackground = true)
@Composable
private fun SavedItemCardOpenPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) { SavedItemCardPreviewList(firstCard = NimazSwipeValue.Open) }
}

@Preview(name = "Saved card — actions open, dark", widthDp = 400, showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun SavedItemCardOpenDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) { SavedItemCardPreviewList(firstCard = NimazSwipeValue.Open) }
}

@Preview(name = "Saved card — Arabic (RTL)", widthDp = 400, showBackground = true, locale = "ar")
@Composable
private fun SavedItemCardRtlPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT, localeCode = "ar") {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            SavedItemCardPreviewList(firstCard = NimazSwipeValue.Open)
        }
    }
}
