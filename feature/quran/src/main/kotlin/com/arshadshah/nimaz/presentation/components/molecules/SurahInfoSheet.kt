package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.RevelationType
import com.arshadshah.nimaz.domain.model.Surah
import com.arshadshah.nimaz.presentation.components.atoms.ArabicText
import com.arshadshah.nimaz.presentation.components.atoms.ArabicTextSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazButtonSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazButtonVariant

/**
 * The summary paragraph, clamped to a few lines with a way to open it.
 *
 * Al-Baqarah's runs to a dozen lines, which pushed the onward rows and both buttons off a phone
 * screen entirely — a reader opening the sheet to decide whether to read the surah had to scroll
 * past an essay to reach "Read surah". Four lines is enough to tell whether the rest is worth
 * asking for.
 *
 * The toggle only appears when the text actually overflows, which is known after the first
 * layout pass — a "See more" under three lines of prose is a control that does nothing.
 */
@Composable
private fun CollapsibleSummary(text: String, modifier: Modifier = Modifier) {
    var expanded by remember(text) { mutableStateOf(false) }
    var overflows by remember(text) { mutableStateOf(false) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (expanded) Int.MAX_VALUE else COLLAPSED_SUMMARY_LINES,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { result ->
                // Only ever set true: once collapsed layout reports overflow, the expanded pass
                // must not report false and take the control away mid-read.
                if (result.hasVisualOverflow) overflows = true
            },
        )
        if (overflows) {
            NimazButton(
                text = stringResource(
                    if (expanded) R.string.see_less else R.string.see_more
                ),
                onClick = { expanded = !expanded },
                variant = NimazButtonVariant.TEXT,
                size = NimazButtonSize.SMALL,
            )
        }
    }
}

/** Enough to judge the paragraph by, without it becoming the sheet. */
private const val COLLAPSED_SUMMARY_LINES = 4

/**
 * What a surah is, raised where you are rather than pushed as a screen.
 *
 * The screen this replaces was one you backed out of immediately: you opened it from a list to
 * decide whether to read the surah, and the decision put you two taps from where you started.
 *
 * It keeps everything the screen did better than a sheet normally would. The **summary
 * paragraph** in the source's own words. **Counted** onward rows — "Passages · 3 across 7
 * verses" tells a reader whether to tap, where a bare "Passages" does not. And a fourth fact
 * tile the screen never had: **where it was revealed**, which is the first thing anyone asks
 * about a surah and was previously only a chip on a list row.
 *
 * One primary action, not two: "Read surah" carries the section accent and Listen is a text
 * button beside it. The screen put a teal button next to a yellow one, which is two accents in
 * one row and — since yellow stopped meaning "act" (spec §6.5) — one of them lying.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SurahInfoSheet(
    surah: Surah,
    summary: String?,
    sectionCount: Int,
    passageCount: Int,
    subjectCount: Int,
    /** The pages the surah is printed on in the active edition, first to last. */
    pages: IntRange,
    /** The juz it runs through. */
    juz: IntRange,
    /** How many rukūʿ it is divided into; null where the structure data has not loaded. */
    rukuCount: Int?,
    /** Whether one of its verses is a verse of prostration. */
    hasSajdah: Boolean,
    onDismiss: () -> Unit,
    onReadSurah: () -> Unit,
    onListen: () -> Unit,
    onOpenBackground: () -> Unit,
    onOpenPassages: () -> Unit,
    onOpenSubjects: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NimazBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        title = surah.nameEnglish,
        // Only when it is a second name. The `surahs` table carries no translated meaning —
        // `name_english` and `name_transliteration` are both romanisations and are equal for
        // most surahs — so printing both put "At-Tawbah" over "At-Tawbah". Where they do
        // differ the second one is worth showing; where they do not, saying it twice is not
        // extra information, and inventing an English meaning the data does not hold would be
        // worse than saying nothing.
        subtitle = listOfNotNull(
            surah.nameTransliteration
                .takeIf { it.isNotBlank() && !it.equals(surah.nameEnglish, ignoreCase = true) },
            stringResource(R.string.surah_number_format, surah.number),
        ).joinToString(" · "),
        icon = Icons.AutoMirrored.Filled.MenuBook,
        // The Arabic name is not a badge. A chip sets it in the UI's Latin face at label size,
        // where the diacritics collide and the ligatures break; it belongs in the Arabic face,
        // at Arabic size, and it gets that at the top of the body.
        onClose = onDismiss,
        footer = {
            NimazSheetFooterButtons(
                primaryText = stringResource(R.string.surah_info_read_surah),
                onPrimary = onReadSurah,
                secondaryText = stringResource(R.string.listen),
                onSecondary = onListen,
            )
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            surah.nameArabic.takeIf { it.isNotBlank() }?.let {
                ArabicText(
                    text = it,
                    size = ArabicTextSize.LARGE,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Option B: where it was revealed (and Sajdah, for the fourteen surahs with a verse
            // of prostration) as chips, then the surah's whole span as one row of tiles. These
            // used to say only where the surah starts — "Juz 1 · Page 2" for a surah that runs
            // across juz 1–3 and pages 2–49.
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SurahFactChips(
                    isMeccan = surah.revelationType == RevelationType.MECCAN,
                    hasSajdah = hasSajdah,
                )
                SurahStatTiles(tiles = surahStatTiles(surah.ayahCount, pages, juz, rukuCount))
            }

            summary?.takeIf { it.isNotBlank() }?.let { CollapsibleSummary(text = it) }

            // Each row is drawn only where there is something behind it. An install whose
            // artifact predates the thematic layer simply has fewer rows — that gap is normal,
            // and an inert row would only advertise something the reader cannot open.
            if (sectionCount > 0 || passageCount > 0 || subjectCount > 0) {
                NimazMenuGroup {
                    if (sectionCount > 0) {
                        NimazMenuItem(
                            title = stringResource(R.string.surah_info_background),
                            subtitle = stringResource(
                                R.string.surah_info_background_subtitle,
                                sectionCount
                            ),
                            icon = Icons.AutoMirrored.Filled.Article,
                            onClick = onOpenBackground
                        )
                    }
                    if (passageCount > 0) {
                        // Guarded by what precedes it rather than drawn unconditionally: a row
                        // that is the first one present has nothing above it to divide from.
                        if (sectionCount > 0) NimazMenuDivider()
                        NimazMenuItem(
                            title = stringResource(R.string.surah_info_passages),
                            subtitle = pluralStringResource(
                                R.plurals.surah_info_passages_row_subtitle,
                                passageCount,
                                passageCount,
                                surah.ayahCount
                            ),
                            icon = Icons.AutoMirrored.Filled.List,
                            onClick = onOpenPassages
                        )
                    }
                    if (subjectCount > 0) {
                        if (sectionCount > 0 || passageCount > 0) NimazMenuDivider()
                        NimazMenuItem(
                            title = stringResource(R.string.surah_info_subjects),
                            subtitle = stringResource(
                                R.string.surah_info_subjects_subtitle,
                                subjectCount
                            ),
                            icon = Icons.Default.AccountTree,
                            onClick = onOpenSubjects
                        )
                    }
                }
            }
        }
    }
}

/** The four Option B tiles: verses, juz, pages and rukūʿ (the last only where it is known). */
@Composable
private fun surahStatTiles(
    verses: Int,
    pages: IntRange,
    juz: IntRange,
    rukuCount: Int?,
): List<SurahStatTile> = listOfNotNull(
    SurahStatTile(
        icon = Icons.Default.FormatListNumbered,
        value = verses.toString(),
        label = stringResource(R.string.quran_verses_label),
    ),
    // One juz reads "Juz 30", never "30–30".
    if (juz.first == juz.last) {
        SurahStatTile(
            icon = Icons.Default.Layers,
            value = stringResource(R.string.quran_home_juz_indicator, juz.first),
            label = null,
        )
    } else {
        SurahStatTile(
            icon = Icons.Default.Layers,
            value = stringResource(R.string.surah_info_number_range, juz.first, juz.last),
            label = stringResource(R.string.quran_juz_label),
        )
    },
    if (pages.first == pages.last) {
        SurahStatTile(
            icon = Icons.Default.Description,
            value = pages.first.toString(),
            label = stringResource(R.string.quran_page_label),
        )
    } else {
        SurahStatTile(
            icon = Icons.Default.Description,
            value = stringResource(R.string.surah_info_number_range, pages.first, pages.last),
            label = stringResource(R.string.surah_info_pages_label),
        )
    },
    rukuCount?.takeIf { it > 0 }?.let {
        SurahStatTile(
            icon = Icons.AutoMirrored.Filled.MenuBook,
            value = it.toString(),
            label = stringResource(R.string.surah_info_rukus_label),
        )
    },
)
