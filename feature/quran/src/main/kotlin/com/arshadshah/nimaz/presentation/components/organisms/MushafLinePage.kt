package com.arshadshah.nimaz.presentation.components.organisms

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Constraints
import com.arshadshah.nimaz.presentation.components.molecules.REFERENCE_FONT_SIZE
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.domain.model.Ayah
import com.arshadshah.nimaz.domain.model.MushafLineType
import com.arshadshah.nimaz.domain.model.MushafPageLayout
import com.arshadshah.nimaz.domain.model.Surah
import com.arshadshah.nimaz.presentation.components.molecules.AyahMarkers
import com.arshadshah.nimaz.presentation.components.molecules.AyahTooltip
import com.arshadshah.nimaz.presentation.components.molecules.MushafDivisionMarks
import com.arshadshah.nimaz.presentation.components.molecules.MushafLineLayout
import com.arshadshah.nimaz.presentation.components.molecules.QuranFrame
import com.arshadshah.nimaz.presentation.components.molecules.QuranFrameVariant
import com.arshadshah.nimaz.presentation.components.molecules.sampleMushafPageLayout
import com.arshadshah.nimaz.presentation.components.molecules.sampleSurahFatihah
import com.arshadshah.nimaz.presentation.theme.IndoPakFontFamily
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.QuranSurfaceColors
import com.arshadshah.nimaz.presentation.theme.ThemeMode

/**
 * The 16-line IndoPak Mushaf page organism (sub-task 5/7 of #263) — the line-accurate
 * counterpart to [MushafPage]. It hosts the line renderer [MushafLineLayout] inside the shared
 * [QuranFrame] and layers on the exact same interactions as the ayah-keyed page:
 *
 *   Ayah tap → inline highlight + the verse popup ([AyahTooltip]: Play from here, Tafseer,
 *              Bookmark, Share, More) → More → the host's `AyahActionSheet`.
 *
 * Unlike [MushafPage] it is driven by a [MushafPageLayout] (grouped by printed line) rather
 * than a `List<Ayah>`. Ayah *content* needed for the sheet's translation / copy / share is
 * resolved through [ayahLookup]; when the host can't supply a full [Ayah] the page
 * still works for every id-only action (play, bookmark, favourite, tafseer, khatam) by
 * reconstructing a minimal [Ayah] from the layout itself, so no interaction is lost.
 *
 * @param ayahLookup resolves a full [Ayah] (with translation/transliteration) by global ayah
 *   id; return `null` when unavailable and the page falls back to layout-derived data.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MushafLinePage(
    pageNumber: Int,
    layout: MushafPageLayout,
    surahMap: Map<Int, Surah>,
    modifier: Modifier = Modifier,
    arabicFontSize: Float = 24f,
    arabicFontFamily: FontFamily = IndoPakFontFamily,
    highlightedAyahId: Int? = null,
    /** Scroll the page so [highlightedAyahId] stays in view — the reader's follow-along. */
    followHighlight: Boolean = false,
    ayahLookup: (Int) -> Ayah? = { null },
    onBookmarkClick: (Ayah) -> Unit = {},
    onPlayClick: (Ayah) -> Unit = {},
    onShareClick: (Ayah) -> Unit = {},
    onTafseerClick: (Ayah) -> Unit = {},
    /** The popup's More: open the full verse sheet for this verse. */
    onMoreClick: (Ayah) -> Unit = {},
    /**
     * The reader's marks by ayah id, drawn beside each verse's end marker (#718), and the
     * popup's bookmark state. `null` when the host tracks none: no marks, and the popup falls
     * back to the [Ayah]'s own flag — which is stamped when the page is fetched, so a host that
     * can toggle bookmarks should pass this.
     */
    ayahMarkers: Map<Int, AyahMarkers>? = null,
) {
    // The popup and its actions — shared with MushafPage, which draws a different page and means
    // the same thing by a tap.
    val actions = rememberMushafAyahActionsState()
    val page = rememberMushafPopupHost(actions)
    val scrollState = rememberScrollState()
    DismissOnScroll(scrollState, actions)

    // Per-ayah metadata reconstructed from the layout — lets id-only taps produce a usable
    // Ayah for the tooltip even when the host supplies no full-content lookup.
    val ayahMeta = remember(layout) { buildAyahMeta(layout) }

    // The page's structural signs, resolved once per page rather than per word. A page is
    // ~15 lines of ~8 words, and ayahLookup reads the database; doing this inline in the
    // renderer would turn one map build into a hundred lookups on every recomposition.
    val divisionMarks: Map<Int, MushafDivisionMarks> = remember(layout, ayahLookup) {
        layout.lines
            .asSequence()
            .flatMap { it.words.asSequence() }
            .map { it.ayahId }
            .distinct()
            .mapNotNull { id ->
                val ayah = ayahLookup(id) ?: return@mapNotNull null
                val marks = MushafDivisionMarks(
                    closesRuku = ayah.isRukuEnd,
                    hasSajda = ayah.sajdaType != null,
                )
                // Only verses that actually carry a sign are worth keeping.
                if (marks == MushafDivisionMarks.NONE) null else id to marks
            }
            .toMap()
    }

    fun resolveAyah(ayahId: Int): Ayah? {
        ayahLookup(ayahId)?.let { return it }
        val meta = ayahMeta[ayahId] ?: return null
        return Ayah(
            id = ayahId,
            surahNumber = meta.surahId,
            ayahNumber = meta.ayahNumber,
            textArabic = meta.text,
            textSimple = meta.text,
            juzNumber = 0,
            hizbNumber = 0,
            rubNumber = 0,
            pageNumber = layout.page,
            sajdaType = null,
            sajdaNumber = null,
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned(page::onPlaced)
            .dismissAyahPopupOnTouch(actions)
    ) {
        QuranFrame(
            variant = QuranFrameVariant.READER,
            number = pageNumber,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            // A printed page is read whole. At the default size or smaller the page is scaled
            // down to the frame's height when its lines would not fit — page 3's sixteenth line
            // sat under the frame's foot on a 411×891dp phone — and it scrolls only when the
            // reader has asked for larger text than the page can hold.
            val fitToFrame = arabicFontSize <= REFERENCE_FONT_SIZE
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (fitToFrame) Modifier.scaleDownToFitHeight() else Modifier.verticalScroll(scrollState))
                    // 4dp, not 8: the frame's own 14dp inset already keeps the text off the
                    // keyline, and the page needs the height (see scaleDownToFitHeight).
                    .padding(vertical = 4.dp, horizontal = 4.dp)
            ) {
                MushafLineLayout(
                    lines = layout.lines,
                    surahMap = surahMap,
                    arabicFontSize = arabicFontSize,
                    // Ink on paper — see MushafPage. The line-accurate renderer draws the same
                    // page in the same register.
                    textColor = QuranSurfaceColors.paperInk,
                    arabicFontFamily = arabicFontFamily,
                    highlightedAyahId = highlightedAyahId,
                    followHighlight = followHighlight,
                    selectedAyahId = actions.tooltipAyah?.id,
                    divisionMarks = { divisionMarks[it] ?: MushafDivisionMarks.NONE },
                    ayahMarkers = ayahMarkers.orEmpty(),
                    onAyahClick = { ayahId, tap ->
                        resolveAyah(ayahId)?.let { ayah -> page.show(ayah, tap) }
                    },
                )
            }
        }

        MushafAyahActions(
            state = actions,
            onPlayClick = onPlayClick,
            onBookmarkClick = onBookmarkClick,
            onShareClick = onShareClick,
            onTafseerClick = onTafseerClick,
            onMoreClick = onMoreClick,
            isBookmarked = { ayah -> ayahMarkers.isBookmarked(ayah) },
        )
    }
}

/** Ayah metadata (surah, number, on-page glyph text) reconstructed from a page's lines. */
private data class LayoutAyahMeta(val surahId: Int, val ayahNumber: Int, val text: String)

private fun buildAyahMeta(layout: MushafPageLayout): Map<Int, LayoutAyahMeta> =
    buildMap {
        layout.lines.filter { it.type == MushafLineType.AYAH }.forEach { line ->
            line.words.forEach { word ->
                val existing = this[word.ayahId]
                val text = if (existing == null) word.text else "${existing.text} ${word.text}"
                put(
                    word.ayahId,
                    LayoutAyahMeta(
                        surahId = line.surahId,
                        ayahNumber = word.ayahNumber,
                        text = text
                    )
                )
            }
        }
    }

// ==================== PREVIEWS ====================

@Preview(showBackground = true, name = "Mushaf Line Page — Al-Fatihah (Light)")
@Composable
private fun MushafLinePageLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) {
        MushafLinePage(
            pageNumber = 1,
            layout = sampleMushafPageLayout,
            surahMap = mapOf(1 to sampleSurahFatihah),
        )
    }
}

@Preview(
    showBackground = true,
    backgroundColor = 0xFF0A0A08,
    name = "Mushaf Line Page — Al-Fatihah (Dark)"
)
@Composable
private fun MushafLinePageDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) {
        MushafLinePage(
            pageNumber = 1,
            layout = sampleMushafPageLayout,
            surahMap = mapOf(1 to sampleSurahFatihah),
            highlightedAyahId = 5,
        )
    }
}

/**
 * Lays the content out at its full width and natural height, and when that is taller than the
 * space it is given, draws it scaled down — evenly, about its top centre — to exactly that
 * height. Text, highlight bands and touches all go through the same transform, so a tap still
 * lands on the word under the finger. Unbounded height (inside a scroll) passes through.
 */
internal fun Modifier.scaleDownToFitHeight(): Modifier = layout { measurable, constraints ->
    if (!constraints.hasBoundedHeight) {
        val placeable = measurable.measure(constraints)
        return@layout layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
    val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    val height = minOf(placeable.height, constraints.maxHeight).coerceAtLeast(constraints.minHeight)
    layout(placeable.width, height) {
        if (placeable.height <= constraints.maxHeight) {
            placeable.place(0, 0)
        } else {
            val scale = constraints.maxHeight.toFloat() / placeable.height
            placeable.placeWithLayer(0, 0) {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0.5f, 0f)
            }
        }
    }
}
