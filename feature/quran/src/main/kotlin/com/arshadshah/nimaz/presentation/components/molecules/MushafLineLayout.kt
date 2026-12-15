package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.toSize
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arshadshah.nimaz.domain.model.MushafLine
import com.arshadshah.nimaz.domain.model.MushafLineType
import com.arshadshah.nimaz.domain.model.MushafPageLayout
import com.arshadshah.nimaz.domain.model.MushafWord
import com.arshadshah.nimaz.domain.model.Surah
import com.arshadshah.nimaz.presentation.components.atoms.ArabicText
import com.arshadshah.nimaz.presentation.components.atoms.ArabicTextSize
import com.arshadshah.nimaz.presentation.foundation.text.BISMILLAH_TEXT
import com.arshadshah.nimaz.presentation.theme.IndoPakFontFamily
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.QuranSurfaceColors
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import kotlin.math.ceil

/**
 * The line-accurate renderer for the 16-line IndoPak Mushaf (sub-task 5/7 of #263) — the
 * heart of the feature.
 *
 * Unlike [MushafContinuousText], which concatenates a page's ayahs into one justified
 * [BasicText] and draws ruled lines behind **whatever lines the text engine happens to wrap
 * to**, this component draws **exactly the lines** carried by a [MushafPageLayout]: one row
 * per printed line, in `line_number` order, so the page matches a printed 16-line Mushaf
 * line-for-line regardless of screen width — the property that makes the view usable for hifz.
 *
 * Per-line rules (classic printed-Mushaf look):
 * - [MushafLineType.AYAH] → words rendered right-to-left and **justified to full width**
 *   ([Arrangement.SpaceBetween]), except the last ayah line of the page and the last line of a
 *   surah (the line before a [MushafLineType.SURAH_HEADER]), which sit at natural width.
 * - [MushafLineType.SURAH_HEADER] → a centred [SurahHeading] (bismillah suppressed;
 *   the basmalah is its own line in the layout).
 * - [MushafLineType.BASMALAH] → the basmalah centred on its own line.
 *
 * ## Sizing
 * Every line on a page is drawn at **one** size, and the reader's Arabic-font-size preference
 * genuinely moves it.
 *
 * Each line used to auto-fit its own font *down* from [arabicFontSize] until it fit the width.
 * On a real page that meant two things: lines on the same page rendered at different sizes
 * (a printed Mushaf has one), and — because the densest line never fits at 18sp, let alone at
 * 42sp — every value of the preference collapsed onto the same width-determined size, so the
 * slider did nothing at all on the IndoPak editions while working normally on Madani.
 *
 * Instead: [pageFitFontSize] measures the page's lines once — each as its row lays it out, word
 * by word with their padding and any ۩/ع signs — and derives the size at which the line hardest
 * to fit exactly fills the width. That is the page's size at the *default* preference
 * ([REFERENCE_FONT_SIZE]), so the default rendering is unchanged; the preference then scales
 * it proportionally. Below the default the page simply gets smaller. Above it the lines are
 * wider than the viewport, and the page pans horizontally rather than silently shrinking back
 * — line accuracy is the one thing this renderer exists to preserve, so it is never traded for
 * fit. A single printed line can span more than one ayah, so highlight and tap are resolved
 * **per word** via [MushafWord.ayahId].
 *
 * Tajweed colouring is intentionally not applied here: the layout carries only the IndoPak
 * glyph text (`text_indopak`), which has no per-letter tajweed spans — the tajweed path stays
 * on the ayah-keyed [MushafContinuousText] renderer.
 *
 * The highlight is **one continuous band per line**, from the verse's first word on that line to
 * its last, drawn behind the row. It used to be a rounded box behind each word, so a justified
 * line showed the verse as a row of separate tiles with the inter-word gaps between them.
 *
 * @param onAyahClick invoked with the tapped word's global `ayahId` and an [AyahTap] in
 *   **window** coordinates: the touch, and the verse's bounds across every line of this page it
 *   runs over. The host converts it to its own box to place the verse popup.
 */
@Composable
fun MushafLineLayout(
    lines: List<MushafLine>,
    surahMap: Map<Int, Surah>,
    onAyahClick: (ayahId: Int, tap: AyahTap) -> Unit,
    modifier: Modifier = Modifier,
    arabicFontSize: Float = 24f,
    arabicFontFamily: FontFamily = IndoPakFontFamily,
    highlightedAyahId: Int? = null,
    /** Scroll the host so the recited verse's first line on this page is in view. */
    followHighlight: Boolean = false,
    selectedAyahId: Int? = null,
    textColor: Color = QuranSurfaceColors.ayahInk,
    highlightColor: Color = QuranSurfaceColors.ayahHighlightFill,
    selectedColor: Color = QuranSurfaceColors.ayahSelectedFill,
    basmalahColor: Color = QuranSurfaceColors.frameGold,
    divisionMarkerColor: Color = QuranSurfaceColors.frameGold,
    // Resolved by the host, which already holds the page's ayahs — this renderer has no
    // database of its own, and must not acquire one to draw three signs.
    divisionMarks: (ayahId: Int) -> MushafDivisionMarks = { MushafDivisionMarks.NONE },
    /**
     * The reader's own marks — bookmark, favourite, note — by ayah id, drawn as small glyphs
     * after the verse's end glyph (#718). A verse absent from the map carries none.
     */
    ayahMarkers: Map<Int, AyahMarkers> = emptyMap(),
) {
    // Last physical AYAH line on the page — never justified (it may be short).
    val lastAyahIndex = remember(lines) { lines.indexOfLast { it.type == MushafLineType.AYAH } }
    // The line follow-along brings into view: where the recited verse starts on this page.
    val followLineIndex = remember(lines, highlightedAyahId) {
        if (highlightedAyahId == null) -1 else lines.indexOfFirst { line ->
            line.type == MushafLineType.AYAH && line.words.any { it.ayahId == highlightedAyahId }
        }
    }
    val measurer = rememberTextMeasurer()
    // Each ayah line's words as laid out, so a tap can report the verse's bounds across every
    // line it runs over — the popup is kept off all of them, not just the line touched.
    val lineGeometry = remember(lines) { List(lines.size) { MushafLineGeometry() } }
    fun ayahBoundsInWindow(ayahId: Int): Rect? {
        var bounds: Rect? = null
        lines.forEachIndexed { index, line ->
            val geometry = lineGeometry[index]
            val coords = geometry.coordinates ?: return@forEachIndexed
            if (!coords.isAttached) return@forEachIndexed
            line.words.forEachIndexed { wordIndex, word ->
                if (word.ayahId != ayahId) return@forEachIndexed
                val rect = geometry.words[wordIndex] ?: return@forEachIndexed
                // Both corners through the transform: the page may be drawn scaled
                // (scaleDownToFitHeight), and `topLeft + size` keeps the unscaled size.
                val inWindow = Rect(coords.localToWindow(rect.topLeft), coords.localToWindow(rect.bottomRight))
                bounds = bounds?.unionWith(inWindow) ?: inWindow
            }
        }
        return bounds
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        // A page is always measured against a bounded width (its host scrolls vertically, not
        // horizontally). Treat an unbounded one as "unknown" so nothing below tries to turn
        // Constraints.Infinity into a Dp.
        val viewportPx = if (constraints.hasBoundedWidth) constraints.maxWidth else 0

        // Which signs each ayah line sets beside its verses: they take row width too.
        val lineSigns = lines.map { line ->
            if (line.type != MushafLineType.AYAH) emptyList() else line.words
                .filter { it.text.endsOfVerse() }
                .flatMap { word ->
                    val marks = divisionMarks(word.ayahId)
                    listOfNotNull(
                        SAJDA_SIGN.takeIf { marks.hasSajda },
                        RUKU_SIGN.takeIf { marks.closesRuku },
                    )
                }
        }
        val density = LocalDensity.current
        // Each ayah line as its row actually lays it out, at the reference size: every word and
        // sign measured on its own, as the row draws them, with a space's width between words
        // (all of which scale with the font), plus each one's padding and a pixel of rounding
        // (which do not). Measured once per page — text width scales linearly with font size, so
        // every size below is arithmetic on these numbers rather than a measure-and-shrink loop.
        //
        // The budget used to be the line measured as one space-separated string. That left out
        // the padding and the ۩/ع signs, and a whole line is shaped differently from its words
        // one by one, so a dense line could overflow the row it had been sized to fill — and the
        // row squeezed its last word until it wrapped (#813).
        val lineWidths = remember(lines, lineSigns, ayahMarkers, arabicFontFamily, measurer, density) {
            val measured = HashMap<Pair<String, Float>, Int>()
            fun widthOf(text: String, size: Float) = measured.getOrPut(text to size) {
                measurer.measure(
                    AnnotatedString(text),
                    style = TextStyle(fontFamily = arabicFontFamily, fontSize = size.sp),
                ).size.width
            }
            val spacePx = widthOf(" ", REFERENCE_FONT_SIZE)
            val wordPaddingPx = with(density) { (WORD_PADDING * 2).roundToPx() }
            val signPaddingPx = with(density) { (SIGN_PADDING * 2).roundToPx() }
            // The reader's marks (#718) sit in the row after a verse's end glyph, so they take
            // room too: each icon is half the line's font size (scales), with the group's
            // padding and the gaps between icons in dp (fixed). Left out, a marked verse on the
            // binding line overflows its row and squeezes a word — the #813 failure again.
            val markIconPx = with(density) { (REFERENCE_FONT_SIZE * MARK_ICON_SCALE).sp.toPx() }
            val markGroupPaddingPx = with(density) { (MARK_GROUP_PADDING * 2).roundToPx() }
            val markGapPx = with(density) { MARK_GAP.roundToPx() }
            lines.mapIndexedNotNull { index, line ->
                if (line.type != MushafLineType.AYAH || line.words.isEmpty()) return@mapIndexedNotNull null
                val signs = lineSigns[index]
                val markGroups = line.words
                    .filter { it.text.endsOfVerse() }
                    .mapNotNull { ayahMarkers[it.ayahId]?.takeUnless { m -> m.isEmpty } }
                MushafLineWidth(
                    scalablePx = line.words.sumOf { widthOf(it.text, REFERENCE_FONT_SIZE) } +
                        (line.words.size - 1) * spacePx +
                        signs.sumOf { widthOf(it, REFERENCE_FONT_SIZE * SIGN_SCALE) } +
                        (markGroups.sumOf { it.count } * markIconPx).toInt(),
                    // Each word and sign is a whole number of pixels wide at whatever size it is
                    // drawn: up to one more than its share of the scaled width.
                    fixedPx = line.words.size * (wordPaddingPx + 1) + signs.size * (signPaddingPx + 1) +
                        markGroups.sumOf { markGroupPaddingPx + (it.count - 1) * markGapPx + it.count },
                )
            }
        }

        val lineFontSize = pageFitFontSize(
            requestedFontSize = arabicFontSize,
            lines = lineWidths,
            viewportPx = viewportPx,
        )
        // What the page needs to be wide enough for at that size. Equal to the viewport
        // whenever the preference is at or below the default, so nothing pans until the
        // reader actually asks for text larger than the page can hold.
        val contentWidthPx = if (lineWidths.isEmpty() || viewportPx <= 0) {
            viewportPx
        } else {
            maxOf(viewportPx, lineWidths.maxOf { it.widthAt(lineFontSize) })
        }
        val panState = rememberScrollState()
        val needsPan = contentWidthPx > viewportPx

        Column(
            modifier = Modifier
                .then(if (needsPan) Modifier.horizontalScroll(panState) else Modifier)
                .then(
                    if (contentWidthPx > 0) {
                        Modifier.width(with(LocalDensity.current) { contentWidthPx.toDp() })
                    } else {
                        Modifier.fillMaxWidth()
                    }
                ),
            // No gap between rows: each ayah row already pads its words 2dp and itself 2dp above
            // and below. A 2dp gap on top of that cost a 16-line page 30dp, which on a 411×891dp
            // phone was the difference between the page fitting its frame at full width and
            // being drawn at 96%.
        ) {
            lines.forEachIndexed { index, line ->
                when (line.type) {
                    MushafLineType.SURAH_HEADER -> {
                        val surah = surahMap[line.surahId]
                        if (surah != null) {
                            // The one heading both modes share, at the height the ruled heading
                            // had, so the page keeps its line rhythm. See `SurahHeading`.
                            SurahHeading(
                                surah = surah,
                                // Basmalah is a separate line in the 16-line layout.
                                basmalah = SurahHeadingBasmalah.NONE,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            )
                        }
                    }

                    MushafLineType.BASMALAH -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            ArabicText(
                                text = BISMILLAH_TEXT,
                                size = ArabicTextSize.MEDIUM,
                                color = basmalahColor,
                                // Scales with the rest of the page rather than staying at the
                                // atom's fixed size while the ayah lines around it move.
                                style = TextStyle(
                                    fontFamily = arabicFontFamily,
                                    fontSize = lineFontSize.sp,
                                    lineHeight = (lineFontSize * 1.8f).sp,
                                    textAlign = TextAlign.Center,
                                    textDirection = TextDirection.Rtl,
                                ),
                            )
                        }
                    }

                    MushafLineType.AYAH -> {
                        // Justify every ayah line except the page's last ayah line and a
                        // surah's last line (the one immediately before a header cartouche).
                        val nextIsHeader =
                            lines.getOrNull(index + 1)?.type == MushafLineType.SURAH_HEADER
                        val justify = index != lastAyahIndex && !nextIsHeader
                        MushafAyahLine(
                            words = line.words,
                            justify = justify,
                            arabicFontSize = lineFontSize,
                            arabicFontFamily = arabicFontFamily,
                            textColor = textColor,
                            highlightColor = highlightColor,
                            selectedColor = selectedColor,
                            highlightedAyahId = highlightedAyahId,
                            selectedAyahId = selectedAyahId,
                            bringIntoView = followHighlight && index == followLineIndex,
                            divisionMarks = divisionMarks,
                            divisionMarkerColor = divisionMarkerColor,
                            ayahMarkers = ayahMarkers,
                            geometry = lineGeometry[index],
                            onAyahClick = { ayahId, tapWindowX, lineCentreWindowY ->
                                val bounds = ayahBoundsInWindow(ayahId)
                                    ?: Rect(tapWindowX, lineCentreWindowY, tapWindowX, lineCentreWindowY)
                                onAyahClick(ayahId, AyahTap(tapWindowX, lineCentreWindowY, bounds))
                            },
                        )
                    }
                }
            }
        }
    }
}

/**
 * One ayah line's width as its row lays it out, at [REFERENCE_FONT_SIZE]: [scalablePx] grows with
 * the font (the words and their signs), [fixedPx] does not (the padding around each of them).
 */
internal data class MushafLineWidth(val scalablePx: Int, val fixedPx: Int = 0) {
    /**
     * The row's width at [fontSize], in px. Less a hair before rounding up: at the fitted size
     * the product is a whole number of pixels in exact arithmetic, and float error must not tip a
     * page that fits into one that pans.
     */
    fun widthAt(fontSize: Float): Int =
        ceil(scalablePx * fontSize / REFERENCE_FONT_SIZE - 0.01f).toInt() + fixedPx
}

/**
 * The font size every line of a page is drawn at, in sp: the size at which the line that is
 * hardest to fit exactly fills [viewportPx] at the default preference, scaled by the preference.
 *
 * A line with more padding is not always the widest at the reference size, so the binding line
 * is the one leaving the least room per unit of scalable width, not simply the widest.
 */
internal fun pageFitFontSize(
    requestedFontSize: Float,
    lines: List<MushafLineWidth>,
    viewportPx: Int,
): Float {
    val binding = lines.filter { it.scalablePx > 0 }
        .minByOrNull { (viewportPx - it.fixedPx).toFloat() / it.scalablePx }
        ?: return requestedFontSize
    return pageFitFontSize(
        requestedFontSize = requestedFontSize,
        widestLinePx = binding.scalablePx,
        viewportPx = viewportPx - binding.fixedPx,
    )
}

/**
 * The font size every line of a page is drawn at, in sp.
 *
 * [widestLinePx] is the page's densest line measured at [REFERENCE_FONT_SIZE], so
 * `REFERENCE_FONT_SIZE * viewportPx / widestLinePx` is the size at which that line exactly
 * fills the width — the largest size that keeps the whole page inside the viewport. That is
 * what the page renders at when the reader leaves the Arabic font size at its default, and
 * [requestedFontSize] scales it from there. A page whose densest line already fits at the
 * reference size is not enlarged to fill the width: it is drawn at the requested size.
 *
 * Pure and Android-free so the relationship between preference and rendered size is testable.
 */
internal fun pageFitFontSize(
    requestedFontSize: Float,
    widestLinePx: Int,
    viewportPx: Int,
): Float {
    if (widestLinePx <= 0 || viewportPx <= 0) return requestedFontSize
    val fitAtReference =
        (REFERENCE_FONT_SIZE * viewportPx / widestLinePx).coerceAtMost(REFERENCE_FONT_SIZE)
    val scale = requestedFontSize / REFERENCE_FONT_SIZE
    return (fitAtReference * scale).coerceAtLeast(MIN_FONT_SIZE)
}

/**
 * The Arabic font size the page's fit is expressed relative to — the default of
 * `QuranSettingsUiState.arabicFontSize`. Leaving the preference alone therefore reproduces the
 * fit-to-width rendering exactly; moving it scales the page around that.
 */
internal const val REFERENCE_FONT_SIZE = 28f

/** Floor for [pageFitFontSize], so a very dense page stays legible on a narrow screen. */
private const val MIN_FONT_SIZE = 10f

// The structural signs (SAJDA_SIGN, RUKU_SIGN) are shared with the verse list and the
// continuous page: see AyahEndApparatus.kt.

/** A sign's size relative to the verse's. */
private const val SIGN_SCALE = 0.8f

/** Horizontal padding either side of a word, and of a sign. Part of the page's width budget. */
private val WORD_PADDING = 1.dp
private val SIGN_PADDING = 2.dp

/** The reader's marks (#718): icon size as a fraction of the line's font, and their dp spacing. */
private const val MARK_ICON_SCALE = 0.5f
private val MARK_GAP = 1.dp
private val MARK_GROUP_PADDING = 2.dp

/**
 * One ayah line's words as last laid out: the row's coordinates and each word's box within it,
 * by index. Held outside state — it changes on every scroll and is only read when a verse is
 * tapped.
 */
internal class MushafLineGeometry {
    var coordinates: LayoutCoordinates? = null
    val words = HashMap<Int, Rect>()
}

/** The smallest rectangle holding both. */
private fun Rect.unionWith(other: Rect) = Rect(
    left = minOf(left, other.left),
    top = minOf(top, other.top),
    right = maxOf(right, other.right),
    bottom = maxOf(bottom, other.bottom),
)

/**
 * The end-of-verse glyphs the IndoPak text closes every ayah with — the small rounded zero,
 * alone or with the ornament that follows a surah's final verse.
 */
internal val VERSE_END_GLYPHS = charArrayOf('۟', '۠')

/** Whether this word carries the verse's end glyph, i.e. whether the ayah stops here. */
internal fun String.endsOfVerse(): Boolean = any { it in VERSE_END_GLYPHS }

/**
 * Which structural signs the renderer sets beside a verse. Not the hizb quarter's ۞: that is the
 * text's own glyph where the edition has one, and drawing a second one printed two stars side by
 * side (14:10 on page 256). The IndoPak text carries none, so the 16-line pages show no ۞.
 * Resolved once per page by the host rather than per
 * word: a page is ~15 lines of ~8 words, and the lookup behind this reads the database.
 */
data class MushafDivisionMarks(
    val closesRuku: Boolean = false,
    val hasSajda: Boolean = false,
) {
    companion object {
        val NONE = MushafDivisionMarks()
    }
}

/**
 * One structural sign set beside the text.
 *
 * Slightly smaller than the verse and in the ornament gold, because it is apparatus: it has
 * to be findable at a glance without ever being mistaken for a word of the Qur'an.
 */
@Composable
private fun MushafDivisionSign(
    sign: String,
    arabicFontSize: Float,
    arabicFontFamily: FontFamily,
    color: Color,
) {
    BasicText(
        text = sign,
        style = TextStyle(
            fontFamily = arabicFontFamily,
            fontSize = (arabicFontSize * SIGN_SCALE).sp,
            color = color,
            textDirection = TextDirection.Rtl,
            textAlign = TextAlign.Center,
        ),
        modifier = Modifier.padding(horizontal = SIGN_PADDING),
    )
}

/**
 * One justified (or naturally-spaced) row of ayah words, right-to-left, at the page's size.
 */
@Composable
private fun MushafAyahLine(
    words: List<MushafWord>,
    justify: Boolean,
    arabicFontSize: Float,
    arabicFontFamily: FontFamily,
    textColor: Color,
    highlightColor: Color,
    selectedColor: Color,
    highlightedAyahId: Int?,
    selectedAyahId: Int?,
    bringIntoView: Boolean,
    divisionMarks: (Int) -> MushafDivisionMarks,
    divisionMarkerColor: Color,
    ayahMarkers: Map<Int, AyahMarkers>,
    geometry: MushafLineGeometry,
    onAyahClick: (ayahId: Int, tapWindowX: Float, lineCentreWindowY: Float) -> Unit,
) {
    if (words.isEmpty()) return
    // Each word's box in the row, read back by the band drawn behind the row. State, so the band
    // redraws once the words have been placed.
    val wordBounds = remember(words) { mutableStateMapOf<Int, Rect>() }
    // The x of the last touch on this row, observed before any word consumes it.
    val lastDownX = remember { floatArrayOf(0f) }
    val bandPadding = with(LocalDensity.current) { 2.dp.toPx() }
    val bandCorner = with(LocalDensity.current) { 4.dp.toPx() }
    // The reader's marks scale with the page's text: half its size, as the ayah list's 14dp
    // glyphs are to its 28sp verse.
    val markIconSize = with(LocalDensity.current) { (arabicFontSize * MARK_ICON_SCALE).sp.toDp() }

    // Window Y of this line's centre, captured on layout, reported on tap for tooltip anchoring.
    var lineCenterWindowY by remember { mutableFloatStateOf(0f) }
    val intoView = remember { BringIntoViewRequester() }
    var lineHeightPx by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(bringIntoView, highlightedAyahId, lineHeightPx) {
        if (bringIntoView && lineHeightPx > 0f) {
            // A line of context above and two below, so the reader sees where the verse is
            // going rather than having it pinned to the very edge of the frame.
            intoView.bringIntoView(Rect(0f, -lineHeightPx, 1f, lineHeightPx * 3))
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewRequester(intoView)
                // Padding first, so the row's coordinates and its words' share one origin.
                .padding(vertical = 2.dp)
                .onGloballyPositioned { coords ->
                    // localToWindow, not positionInWindow + height / 2: the page may be drawn
                    // through a scaled layer, and only the transform knows where the centre lands.
                    lineCenterWindowY = coords.localToWindow(Offset(0f, coords.size.height / 2f)).y
                    lineHeightPx = coords.size.height.toFloat()
                    geometry.coordinates = coords
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        lastDownX[0] = down.position.x
                    }
                }
                // One band per verse on this line, first word to last: highlighted (recitation)
                // first, else selected (popup). Primary wash, no border.
                .drawBehind {
                    val (ayahId, colour) = when {
                        highlightedAyahId != null && words.any { it.ayahId == highlightedAyahId } ->
                            highlightedAyahId to highlightColor
                        selectedAyahId != null && words.any { it.ayahId == selectedAyahId } ->
                            selectedAyahId to selectedColor
                        else -> return@drawBehind
                    }
                    var band: Rect? = null
                    words.forEachIndexed { i, word ->
                        if (word.ayahId != ayahId) return@forEachIndexed
                        val rect = wordBounds[i] ?: return@forEachIndexed
                        band = band?.unionWith(rect) ?: rect
                    }
                    val b = band ?: return@drawBehind
                    drawRoundRect(
                        color = colour,
                        topLeft = Offset(b.left - bandPadding, b.top),
                        size = Size(b.width + bandPadding * 2, b.height),
                        cornerRadius = CornerRadius(bandCorner, bandCorner),
                    )
                },
            horizontalArrangement = if (justify && words.size > 1) {
                Arrangement.SpaceBetween
            } else {
                Arrangement.Center
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            words.forEachIndexed { wordIndex, word ->
                val marks = divisionMarks(word.ayahId)

                BasicText(
                    text = word.text,
                    // A word is one row. On its own this changes nothing — Compose lays the text
                    // out at its intrinsic width either way; `layoutOnOneRow` is what holds it.
                    softWrap = false,
                    style = TextStyle(
                        fontFamily = arabicFontFamily,
                        fontSize = arabicFontSize.sp,
                        color = textColor,
                        textDirection = TextDirection.Rtl,
                        textAlign = TextAlign.Center,
                    ),
                    modifier = Modifier
                        .onPlaced { coords ->
                            val placed = Rect(coords.positionInParent(), coords.size.toSize())
                            wordBounds[wordIndex] = placed
                            geometry.words[wordIndex] = placed
                        }
                        .clickable {
                            // The touch mapped through the row's transform. "Row origin + local x"
                            // ignored the page's scale, which put the popup's beak ~700px off the
                            // word in landscape, where the page is drawn at a third of its size.
                            val tapInWindow = geometry.coordinates?.takeIf { it.isAttached }
                                ?.localToWindow(Offset(lastDownX[0], 0f))?.x ?: lastDownX[0]
                            onAyahClick(word.ayahId, tapInWindow, lineCenterWindowY)
                        }
                        .padding(horizontal = WORD_PADDING, vertical = 2.dp)
                        .layoutOnOneRow(slackPx = with(LocalDensity.current) { arabicFontSize.sp.toPx() }),
                )

                // ۩ and ع follow the verse they belong to. The verse's own end glyph is the
                // reliable anchor: it is the last token of every ayah in the IndoPak text,
                // so this needs no word counts and stays correct when an ayah runs across a
                // page boundary — where "the last word on this page" would be wrong.
                if (word.text.endsOfVerse()) {
                    if (marks.hasSajda) {
                        MushafDivisionSign(
                            sign = SAJDA_SIGN,
                            arabicFontSize = arabicFontSize,
                            arabicFontFamily = arabicFontFamily,
                            color = divisionMarkerColor,
                        )
                    }
                    if (marks.closesRuku) {
                        MushafDivisionSign(
                            sign = RUKU_SIGN,
                            arabicFontSize = arabicFontSize,
                            arabicFontFamily = arabicFontFamily,
                            color = divisionMarkerColor,
                        )
                    }
                    // The reader's own marks come last: after the verse and its structural
                    // signs, so they never sit between scripture and its apparatus.
                    ayahMarkers[word.ayahId]?.let { saved ->
                        AyahSavedMarks(
                            markers = saved,
                            iconSize = markIconSize,
                            spacing = MARK_GAP,
                            modifier = Modifier.padding(horizontal = MARK_GROUP_PADDING),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Lays a word's text out with [slackPx] of spare width and reports only its natural width, so
 * the word can never wrap inside itself (#813) and still takes exactly its own room in the row.
 *
 * Compose lays a text out at exactly `ceil(maxIntrinsicWidth)` however much room it is offered,
 * so a word whose intrinsic width comes out short breaks before its last letter. IndoPak 67:2's
 * first word opens with `U+F61F`, a private-use glyph whose bidi class is L: the word is a
 * left-to-right run inside right-to-left Arabic, and on API 35 the platform measures that mixed
 * word narrower than its line breaker lays it out, at every size. Page 508 drew **الَّذِ** above
 * **ی**. `softWrap = false` does not help — the width the text is laid out at is the same.
 *
 * The text is centred, so the extra width falls equally either side of the glyphs, and it is
 * placed half the slack to the left so they land where the natural-width box would put them.
 * Only the reported box enters the row's arithmetic, hit-testing and the highlight band, so a
 * word neither takes a neighbour's room nor answers a tap meant for it.
 */
private fun Modifier.layoutOnOneRow(slackPx: Float): Modifier = layout { measurable, constraints ->
    val natural = measurable.maxIntrinsicWidth(Constraints.Infinity)
    val laidOut = natural + ceil(slackPx).toInt()
    val placeable = measurable.measure(
        Constraints(minWidth = laidOut, maxWidth = laidOut, minHeight = 0, maxHeight = constraints.maxHeight),
    )
    val width = natural.coerceIn(constraints.minWidth, constraints.maxWidth)
    layout(width, placeable.height.coerceIn(constraints.minHeight, constraints.maxHeight)) {
        placeable.place((width - placeable.width) / 2, 0)
    }
}

// ==================== PREVIEWS ====================

@Preview(showBackground = true, widthDp = 400, name = "Mushaf Line Layout — Al-Fatihah")
@Composable
private fun MushafLineLayoutFatihahPreview() {
    NimazTheme {
        MushafLineLayout(
            lines = sampleMushafPageLayout.lines,
            surahMap = mapOf(1 to sampleSurahFatihah),
            onAyahClick = { _, _ -> },
        )
    }
}

@Preview(
    showBackground = true,
    backgroundColor = 0xFF0A0A08,
    widthDp = 400,
    name = "Mushaf Line Layout — Dark + Highlight",
)
@Composable
private fun MushafLineLayoutDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) {
        MushafLineLayout(
            lines = sampleMushafPageLayout.lines,
            surahMap = mapOf(1 to sampleSurahFatihah),
            highlightedAyahId = 5,
            onAyahClick = { _, _ -> },
        )
    }
}

/** Splits an Arabic string into per-word [MushafWord]s for previews. */
private fun sampleWords(text: String, ayahId: Int, ayahNumber: Int): List<MushafWord> =
    text.trim().split(" ").filter { it.isNotBlank() }.mapIndexed { i, w ->
        MushafWord(text = w, ayahId = ayahId, ayahNumber = ayahNumber, position = i + 1)
    }

/**
 * A sampled Al-Fatihah page laid out the way the 16-line data would deliver it: a header
 * cartouche, a basmalah line, then the ayahs broken across physical lines.
 */
internal val sampleMushafPageLayout: MushafPageLayout = MushafPageLayout(
    page = 1,
    lines = listOf(
        MushafLine(page = 1, lineNumber = 1, type = MushafLineType.SURAH_HEADER, surahId = 1),
        MushafLine(page = 1, lineNumber = 2, type = MushafLineType.BASMALAH, surahId = 1),
        MushafLine(
            page = 1, lineNumber = 3, type = MushafLineType.AYAH, surahId = 1,
            words = sampleWords(
                "ٱلْحَمْدُ لِلَّهِ رَبِّ ٱلْعَٰلَمِينَ",
                ayahId = 2,
                ayahNumber = 2
            ),
        ),
        MushafLine(
            page = 1, lineNumber = 4, type = MushafLineType.AYAH, surahId = 1,
            words = sampleWords("ٱلرَّحْمَٰنِ ٱلرَّحِيمِ", ayahId = 3, ayahNumber = 3) +
                    sampleWords("مَٰلِكِ يَوْمِ ٱلدِّينِ", ayahId = 4, ayahNumber = 4),
        ),
        MushafLine(
            page = 1, lineNumber = 5, type = MushafLineType.AYAH, surahId = 1,
            words = sampleWords(
                "إِيَّاكَ نَعْبُدُ وَإِيَّاكَ نَسْتَعِينُ",
                ayahId = 5,
                ayahNumber = 5
            ),
        ),
        MushafLine(
            page = 1, lineNumber = 6, type = MushafLineType.AYAH, surahId = 1,
            words = sampleWords("ٱهْدِنَا ٱلصِّرَٰطَ ٱلْمُسْتَقِيمَ", ayahId = 6, ayahNumber = 6),
        ),
        MushafLine(
            page = 1, lineNumber = 7, type = MushafLineType.AYAH, surahId = 1,
            words = sampleWords(
                "صِرَٰطَ ٱلَّذِينَ أَنْعَمْتَ عَلَيْهِمْ غَيْرِ ٱلْمَغْضُوبِ عَلَيْهِمْ وَلَا ٱلضَّآلِّينَ",
                ayahId = 7, ayahNumber = 7,
            ),
        ),
    ),
)
