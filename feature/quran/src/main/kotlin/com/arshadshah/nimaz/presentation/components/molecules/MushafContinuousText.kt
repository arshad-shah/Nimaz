package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.gestures.detectTapGestures
import com.arshadshah.nimaz.presentation.theme.LocalIsDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.arshadshah.nimaz.core.util.TajweedParser
import com.arshadshah.nimaz.domain.model.Ayah
import com.arshadshah.nimaz.presentation.foundation.text.BISMILLAH_TEXT
import com.arshadshah.nimaz.presentation.foundation.text.appendAyahEndMarker
import com.arshadshah.nimaz.presentation.foundation.text.getDisplayArabicText
import com.arshadshah.nimaz.presentation.foundation.text.hasLeadingBismillah
import com.arshadshah.nimaz.presentation.theme.AmiriFontFamily
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.QuranSurfaceColors

private val MushafLineColor = NimazColors.Primary700.copy(alpha = 0.5f)

/**
 * Core component that renders continuous Arabic text with clickable ayah spans.
 * Reports where the verse was touched and where its highlight is, in **window** coordinates, so
 * the host can place the verse popup beside the verse rather than over it.
 *
 * Two highlight modes, each one band per line behind the verse's words (its text and end marker,
 * not the division signs beside it), placed by [verseBands] where the justified text is really
 * drawn:
 * - [highlightedAyahId]: Audio playback highlight ([QuranSurfaceColors.ayahHighlightFill])
 * - [selectedAyahId]: Tooltip selection highlight ([QuranSurfaceColors.ayahSelectedFill])
 *
 * @param ayahs List of ayahs to render
 * @param onAyahClick Callback with the tapped ayah and an [AyahTap]: the touch position and the
 *   verse's highlighted bounds, in window coordinates
 * @param highlightedAyahId Audio-highlighted ayah ID
 * @param selectedAyahId Tooltip-selected ayah ID
 * @param arabicFontSize Font size in sp
 * @param showRuledLines Show ruled lines behind text
 * @param showTajweed Show tajweed colors
 */
@Composable
fun MushafContinuousText(
    ayahs: List<Ayah>,
    onAyahClick: (Ayah, AyahTap) -> Unit,
    modifier: Modifier = Modifier,
    highlightedAyahId: Int? = null,
    /** Scroll the host so the recited verse is in view — the reader's follow-along. */
    followHighlight: Boolean = false,
    selectedAyahId: Int? = null,
    arabicFontSize: Float = 28f,
    arabicFontFamily: FontFamily = AmiriFontFamily,
    showRuledLines: Boolean = true,
    lineColor: Color = MushafLineColor,
    highlightColor: Color = QuranSurfaceColors.ayahHighlightFill,
    selectedColor: Color = QuranSurfaceColors.ayahSelectedFill,
    textColor: Color = MaterialTheme.colorScheme.onBackground,
    showTajweed: Boolean = false,
    tajweedUnderline: Boolean = false,
    onRuleTap: (String) -> Unit = {},
    /** Called each time the page's text is laid out (measured) again. */
    onTextLayout: (TextLayoutResult) -> Unit = {},
    /**
     * The reader's own marks — bookmark, favourite, note — by ayah id, drawn as small glyphs
     * after the verse's end marker (#718). A verse absent from the map carries none.
     */
    ayahMarkers: Map<Int, AyahMarkers> = emptyMap(),
) {
    val isDarkTheme = LocalIsDarkTheme.current

    // Ayah end-marker: gold brackets + teal number, matching the ornament language.
    val markerBracketColor = NimazColors.Gold500
    val markerNumberColor = MaterialTheme.colorScheme.primary
    // The structural signs are apparatus, not scripture: gold like the verse brackets so
    // they read as one system, but they must never compete with the text itself.
    val divisionMarkerColor = NimazColors.Gold500

    // Parse tajweed once per ayah, keyed only on what the parse depends on
    // (text, theme, default colour) — NOT on highlight/selection. Highlight and
    // selection changes then rebuild only the cheap assembly below, without
    // re-parsing the whole page's JSON (#293).
    val tajweedByAyahId: Map<Int, AnnotatedString> = remember(
        ayahs, showTajweed, isDarkTheme, textColor, tajweedUnderline
    ) {
        if (!showTajweed) {
            emptyMap()
        } else {
            ayahs.mapNotNull { ayah ->
                ayah.textTajweed?.let { tajweed ->
                    ayah.id to TajweedParser.parse(
                        tajweedText = tajweed,
                        isDarkTheme = isDarkTheme,
                        defaultColor = textColor,
                        stripPrefix = if (ayah.hasLeadingBismillah) BISMILLAH_TEXT else null,
                        annotateRules = true,  // enable tap-to-explain (#294)
                        underlineRules = tajweedUnderline  // colour-blind mode (#294)
                    )
                }
            }.toMap()
        }
    }

    // The text does not depend on which verse is highlighted or selected. Those are painted
    // behind it (below), so a new recited verse is a redraw, not a fresh layout of the page —
    // a background span inside the text re-measured every line of Arabic once per verse.
    val annotatedText = remember(
        ayahs, tajweedByAyahId, markerBracketColor, markerNumberColor, divisionMarkerColor,
        ayahMarkers,
    ) {
        buildMushafAnnotatedString(
            ayahs = ayahs,
            tajweedByAyahId = tajweedByAyahId,
            markerBracketColor = markerBracketColor,
            markerNumberColor = markerNumberColor,
            divisionMarkerColor = divisionMarkerColor,
            ayahMarkers = ayahMarkers,
        )
    }
    // One placeholder per combination of marks on this page, drawn by the same glyphs the ayah
    // list uses. Sized in em, so the marks scale with the reader's Arabic font size.
    val markersInlineContent = remember(ayahs, ayahMarkers, arabicFontSize) {
        ayahs.mapNotNull { ayahMarkers[it.id]?.takeUnless(AyahMarkers::isEmpty) }
            .distinct()
            .associate { saved ->
                saved.inlineId() to InlineTextContent(
                    Placeholder(
                        width = (saved.count * MARK_EM_WIDTH).em,
                        height = MARK_EM_WIDTH.em,
                        placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter,
                    )
                ) {
                    AyahSavedMarks(
                        markers = saved,
                        iconSize = with(LocalDensity.current) { (arabicFontSize * MARK_EM_ICON).sp.toDp() },
                        spacing = 0.dp,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
    }
    // Each verse's words — its text and end marker, not the division signs set beside it.
    val wordsByAyahId = remember(annotatedText) {
        annotatedText.getStringAnnotations(WORDS_TAG, 0, annotatedText.length)
            .associate { it.item.toIntOrNull() to (it.start until it.end) }
    }

    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    // Where the text sits in the window, read at tap time. A holder rather than state: it changes
    // on every scroll, and nothing should recompose for it.
    val textCoordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    // Read through a state so a caller passing a fresh lambda does not swap BasicText's callback.
    val currentOnTextLayout by rememberUpdatedState(onTextLayout)

    // The verse's band on each line it runs over, where the justified text is really drawn
    // (see MushafJustifiedGeometry). Audio highlight takes priority over the popup's selection.
    // Worked out once per verse and layout; drawing it is a redraw, never a relayout.
    val activeAyahId = highlightedAyahId ?: selectedAyahId
    val activeBands = remember(textLayoutResult, activeAyahId, wordsByAyahId) {
        val layout = textLayoutResult
        val words = activeAyahId?.let { wordsByAyahId[it] }
        if (layout == null || words == null) emptyList() else layout.verseBands(words)
    }
    val activeColour = if (highlightedAyahId != null) highlightColor else selectedColor
    val bandPadding = with(LocalDensity.current) { 2.dp.toPx() }
    val bandCorner = with(LocalDensity.current) { 4.dp.toPx() }

    val intoView = remember { BringIntoViewRequester() }
    LaunchedEffect(followHighlight, highlightedAyahId, textLayoutResult) {
        val layout = textLayoutResult ?: return@LaunchedEffect
        if (!followHighlight || highlightedAyahId == null) return@LaunchedEffect
        val range = ayahRange(annotatedText, highlightedAyahId) ?: return@LaunchedEffect
        if (range.isEmpty()) return@LaunchedEffect
        // The verse's first line with a line's height of context either side. A long verse
        // may not fit; its opening is what the reciter is on, so that is what is kept.
        val line = layout.getLineForOffset(range.first)
        val top = layout.getLineTop(line)
        val bottom = layout.getLineBottom(line)
        val lineHeight = bottom - top
        intoView.bringIntoView(Rect(0f, top - lineHeight, 1f, bottom + lineHeight * 2))
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(modifier = modifier.fillMaxWidth()) {
            BasicText(
                text = annotatedText,
                inlineContent = markersInlineContent,
                style = TextStyle(
                    fontFamily = arabicFontFamily,
                    fontSize = arabicFontSize.sp,
                    lineHeight = (arabicFontSize * 2.5).sp,
                    textDirection = TextDirection.Rtl,
                    textAlign = TextAlign.Justify,
                    color = textColor
                ),
                onTextLayout = { result ->
                    textLayoutResult = result
                    currentOnTextLayout(result)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(intoView)
                    .onGloballyPositioned { textCoordinates[0] = it }
                    .drawBehind {
                        // One band per line, first word to last, no border.
                        for (band in activeBands) {
                            drawRoundRect(
                                color = activeColour,
                                topLeft = Offset(band.left - bandPadding, band.top),
                                size = Size(band.width + bandPadding * 2, band.height),
                                cornerRadius = CornerRadius(bandCorner, bandCorner),
                            )
                        }
                    }
                    .pointerInput(annotatedText, ayahs) {
                        detectTapGestures { position ->
                            val layout = textLayoutResult ?: return@detectTapGestures
                            // Not getOffsetForPosition(position): on a justified line that
                            // answers for where the word would be unjustified — the next verse.
                            val offset = layout.offsetForTouch(position.x, position.y)
                            // A tap on a coloured tajweed span explains the rule;
                            // taps elsewhere fall through to ayah selection (#294).
                            val ruleTag = annotatedText.getStringAnnotations(
                                tag = TajweedParser.RULE_TAG, start = offset, end = offset
                            ).firstOrNull()
                            if (ruleTag != null) {
                                onRuleTap(ruleTag.item)
                                return@detectTapGestures
                            }
                            annotatedText.getStringAnnotations(
                                tag = AYAH_TAG, start = offset, end = offset
                            ).firstOrNull()?.let { annotation ->
                                val ayahId = annotation.item.toIntOrNull()
                                ayahs.find { it.id == ayahId }?.let { ayah ->
                                    val line = layout.getLineForOffset(offset)
                                    val tapY =
                                        (layout.getLineTop(line) + layout.getLineBottom(line)) / 2f
                                    // The verse's whole highlight — every line it runs over — so
                                    // the popup can be kept off all of it, not just this line.
                                    val bands = wordsByAyahId[ayahId]?.let(layout::verseBands).orEmpty()
                                    val bounds = bands.reduceOrNull { a, b ->
                                        Rect(
                                            minOf(a.left, b.left), minOf(a.top, b.top),
                                            maxOf(a.right, b.right), maxOf(a.bottom, b.bottom),
                                        )
                                    } ?: Rect(0f, layout.getLineTop(line), size.width.toFloat(), layout.getLineBottom(line))
                                    val local = AyahTap(position.x, tapY, bounds)
                                    onAyahClick(
                                        ayah,
                                        textCoordinates[0]?.takeIf { it.isAttached }
                                            ?.let(local::toWindow) ?: local,
                                    )
                                }
                            }
                        }
                    }
                    .then(
                        if (showRuledLines) {
                            Modifier.drawBehind {
                                textLayoutResult?.let { layout ->
                                    for (i in 0 until layout.lineCount) {
                                        val y = layout.getLineBottom(i)
                                        drawLine(
                                            color = lineColor,
                                            start = Offset(0f, y),
                                            end = Offset(size.width, y),
                                            strokeWidth = 1.5f
                                        )
                                    }
                                }
                            }
                        } else Modifier
                    )
            )
        }
    }
}

/**
 * Backward-compatible overload without tap position.
 */
@Composable
fun MushafContinuousText(
    ayahs: List<Ayah>,
    onAyahClick: (Ayah) -> Unit,
    modifier: Modifier = Modifier,
    highlightedAyahId: Int? = null,
    selectedAyahId: Int? = null,
    arabicFontSize: Float = 28f,
    arabicFontFamily: FontFamily = AmiriFontFamily,
    showRuledLines: Boolean = true,
    lineColor: Color = MushafLineColor,
    highlightColor: Color = QuranSurfaceColors.ayahHighlightFill,
    selectedColor: Color = QuranSurfaceColors.ayahSelectedFill,
    textColor: Color = MaterialTheme.colorScheme.onBackground,
    showTajweed: Boolean = false,
    tajweedUnderline: Boolean = false,
    onRuleTap: (String) -> Unit = {}
) {
    MushafContinuousText(
        ayahs = ayahs,
        onAyahClick = { ayah, _ -> onAyahClick(ayah) },
        modifier = modifier,
        highlightedAyahId = highlightedAyahId,
        selectedAyahId = selectedAyahId,
        arabicFontSize = arabicFontSize,
        arabicFontFamily = arabicFontFamily,
        showRuledLines = showRuledLines,
        lineColor = lineColor,
        highlightColor = highlightColor,
        selectedColor = selectedColor,
        textColor = textColor,
        showTajweed = showTajweed,
        tajweedUnderline = tajweedUnderline,
        onRuleTap = onRuleTap
    )
}

private const val AYAH_TAG = "AYAH"

/** Each mark's share of a line, in em: a glyph of [MARK_EM_ICON] and the space beside it. */
private const val MARK_EM_WIDTH = 0.6f
private const val MARK_EM_ICON = 0.5f

/**
 * What the placeholder stands for in the text itself. Not the default U+FFFD, which a screen
 * reader would announce: the glyphs inside carry their own descriptions.
 */
private const val MARK_ALTERNATE_TEXT = "\u200B"

/** The inline-content id for one combination of marks — a page needs at most seven. */
private fun AyahMarkers.inlineId(): String =
    "ayah-marks-" + listOf(isBookmarked, isFavourite, hasNote).joinToString("") { if (it) "1" else "0" }
private const val WORDS_TAG = "AYAH_WORDS"

/**
 * The structural signs a printed Mushaf carries in and around the text.
 *
 * The page reader showed none of them: a reader following a hizb, looking for the end of a
 * rukūʿ, or checking whether a verse takes a prostration had to leave the page to find out.
 * They are the actual Unicode signs rather than drawn substitutes, so they inherit the
 * Quran font and scale with it. The hizb quarter's ۞ is not among them: it is the text's own.
 */
private const val SAJDA_SIGN = "۩"   // ۩ — a verse of prostration
private const val RUKU_SIGN = "ع"    // ع — closes a rukūʿ

/** Where [ayahId]'s text sits in [text], from its [AYAH_TAG] annotation. */
private fun ayahRange(text: AnnotatedString, ayahId: Int): IntRange? =
    text.getStringAnnotations(AYAH_TAG, 0, text.length)
        .firstOrNull { it.item == ayahId.toString() }
        ?.let { it.start until it.end }

/** Appends one structural sign, tinted so it reads as apparatus rather than as text. */
private fun AnnotatedString.Builder.appendDivisionMarker(sign: String, color: Color) {
    withStyle(SpanStyle(color = color)) { append(sign) }
}

private fun buildMushafAnnotatedString(
    ayahs: List<Ayah>,
    tajweedByAyahId: Map<Int, AnnotatedString>,
    markerBracketColor: Color,
    markerNumberColor: Color,
    divisionMarkerColor: Color,
    ayahMarkers: Map<Int, AyahMarkers>,
): AnnotatedString {
    return buildAnnotatedString {
        ayahs.forEachIndexed { index, ayah ->
            val start = length

            // Pre-parsed tajweed (already bismillah-stripped) if available for
            // this ayah, else the plain bismillah-stripped Arabic text. No ۞ is added for a
            // verse that opens a hizb quarter: the Uthmani text carries its own, and adding one
            // printed two stars side by side (14:10 on page 256).

            val wordsStart = length
            val tajweed = tajweedByAyahId[ayah.id]
            if (tajweed != null) {
                append(tajweed)
            } else {
                append(ayah.getDisplayArabicText())
            }

            append(" ")
            appendAyahEndMarker(ayah.ayahNumber, markerBracketColor, markerNumberColor)
            val wordsEnd = length

            // ۩ marks a verse of prostration, and the ʿayn closes a rukūʿ — both belong
            // after the verse rather than before it.
            if (ayah.sajdaType != null) {
                append(" ")
                appendDivisionMarker(SAJDA_SIGN, divisionMarkerColor)
            }
            if (ayah.isRukuEnd) {
                append(" ")
                appendDivisionMarker(RUKU_SIGN, divisionMarkerColor)
            }
            // The reader's own marks come last, after scripture and its apparatus (#718).
            ayahMarkers[ayah.id]?.takeUnless(AyahMarkers::isEmpty)?.let { saved ->
                append(" ")
                appendInlineContent(saved.inlineId(), MARK_ALTERNATE_TEXT)
            }

            val end = length

            addStringAnnotation(
                tag = AYAH_TAG,
                annotation = ayah.id.toString(),
                start = start,
                end = end
            )
            // What the highlight covers: the verse and its end marker. The ۞, ۩ and ع beside it
            // are apparatus — and ع, closing a rukūʿ, can wrap onto a line of its own.
            addStringAnnotation(
                tag = WORDS_TAG,
                annotation = ayah.id.toString(),
                start = wordsStart,
                end = wordsEnd
            )

            if (index < ayahs.size - 1) {
                append(" ")
            }
        }
    }
}

// ==================== PREVIEWS ====================

@Preview(showBackground = true, name = "Mushaf Continuous Text - Basic")
@Composable
private fun MushafContinuousTextPreview() {
    NimazTheme {
        MushafContinuousText(
            ayahs = sampleFatihahAyahs,
            onAyahClick = { _, _ -> },
            arabicFontSize = 28f
        )
    }
}

@Preview(showBackground = true, name = "Mushaf Continuous Text - With Highlight")
@Composable
private fun MushafContinuousTextWithHighlightPreview() {
    NimazTheme {
        MushafContinuousText(
            ayahs = sampleFatihahAyahs,
            onAyahClick = { _, _ -> },
            highlightedAyahId = 3,
            arabicFontSize = 28f
        )
    }
}

@Preview(showBackground = true, name = "Mushaf Continuous Text - With Selection")
@Composable
private fun MushafContinuousTextWithSelectionPreview() {
    NimazTheme {
        MushafContinuousText(
            ayahs = sampleFatihahAyahs,
            onAyahClick = { _, _ -> },
            selectedAyahId = 5,
            arabicFontSize = 28f
        )
    }
}

internal val sampleFatihahAyahs = listOf(
    Ayah(
        id = 1, surahNumber = 1, ayahNumber = 1,
        textArabic = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ",
        textSimple = "بسم الله الرحمن الرحيم",
        juzNumber = 1, hizbNumber = 1, rubNumber = 0, pageNumber = 1,
        sajdaType = null, sajdaNumber = null,
        translation = "In the name of Allah, the Entirely Merciful, the Especially Merciful.",
        isBookmarked = false
    ),
    Ayah(
        id = 2, surahNumber = 1, ayahNumber = 2,
        textArabic = "ٱلْحَمْدُ لِلَّهِ رَبِّ ٱلْعَٰلَمِينَ",
        textSimple = "الحمد لله رب العالمين",
        juzNumber = 1, hizbNumber = 1, rubNumber = 0, pageNumber = 1,
        sajdaType = null, sajdaNumber = null,
        translation = "All praise is due to Allah, Lord of the worlds.",
        isBookmarked = false
    ),
    Ayah(
        id = 3, surahNumber = 1, ayahNumber = 3,
        textArabic = "ٱلرَّحْمَٰنِ ٱلرَّحِيمِ",
        textSimple = "الرحمن الرحيم",
        juzNumber = 1, hizbNumber = 1, rubNumber = 0, pageNumber = 1,
        sajdaType = null, sajdaNumber = null,
        translation = "The Entirely Merciful, the Especially Merciful.",
        isBookmarked = false
    ),
    Ayah(
        id = 4, surahNumber = 1, ayahNumber = 4,
        textArabic = "مَٰلِكِ يَوْمِ ٱلدِّينِ",
        textSimple = "مالك يوم الدين",
        juzNumber = 1, hizbNumber = 1, rubNumber = 0, pageNumber = 1,
        sajdaType = null, sajdaNumber = null,
        translation = "Sovereign of the Day of Recompense.",
        isBookmarked = false
    ),
    Ayah(
        id = 5, surahNumber = 1, ayahNumber = 5,
        textArabic = "إِيَّاكَ نَعْبُدُ وَإِيَّاكَ نَسْتَعِينُ",
        textSimple = "إياك نعبد وإياك نستعين",
        juzNumber = 1, hizbNumber = 1, rubNumber = 0, pageNumber = 1,
        sajdaType = null, sajdaNumber = null,
        translation = "It is You we worship and You we ask for help.",
        isBookmarked = false
    ),
    Ayah(
        id = 6, surahNumber = 1, ayahNumber = 6,
        textArabic = "ٱهْدِنَا ٱلصِّرَٰطَ ٱلْمُسْتَقِيمَ",
        textSimple = "اهدنا الصراط المستقيم",
        juzNumber = 1, hizbNumber = 1, rubNumber = 0, pageNumber = 1,
        sajdaType = null, sajdaNumber = null,
        translation = "Guide us to the straight path.",
        isBookmarked = false
    ),
    Ayah(
        id = 7, surahNumber = 1, ayahNumber = 7,
        textArabic = "صِرَٰطَ ٱلَّذِينَ أَنْعَمْتَ عَلَيْهِمْ غَيْرِ ٱلْمَغْضُوبِ عَلَيْهِمْ وَلَا ٱلضَّآلِّينَ",
        textSimple = "صراط الذين أنعمت عليهم غير المغضوب عليهم ولا الضالين",
        juzNumber = 1, hizbNumber = 1, rubNumber = 0, pageNumber = 1,
        sajdaType = null, sajdaNumber = null,
        translation = "The path of those upon whom You have bestowed favor, not of those who have earned anger or of those who are astray.",
        isBookmarked = false
    )
)