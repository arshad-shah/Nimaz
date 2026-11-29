package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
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

private val MushafLineColor = NimazColors.Primary700.copy(alpha = 0.5f)

/**
 * Core component that renders continuous Arabic text with clickable ayah spans.
 * Reports the tap Y position for tooltip anchoring.
 *
 * Two highlight modes:
 * - [highlightedAyahId]: Audio playback highlight (primaryContainer, primary outline)
 * - [selectedAyahId]: Tooltip selection highlight (tertiaryContainer, tertiary outline)
 *
 * @param ayahs List of ayahs to render
 * @param onAyahClick Callback with tapped ayah and tap Y coordinate within this component
 * @param highlightedAyahId Audio-highlighted ayah ID
 * @param selectedAyahId Tooltip-selected ayah ID
 * @param arabicFontSize Font size in sp
 * @param showRuledLines Show ruled lines behind text
 * @param showTajweed Show tajweed colors
 */
@Composable
fun MushafContinuousText(
    ayahs: List<Ayah>,
    onAyahClick: (Ayah, Float) -> Unit,
    modifier: Modifier = Modifier,
    highlightedAyahId: Int? = null,
    /** Scroll the host so the recited verse is in view — the reader's follow-along. */
    followHighlight: Boolean = false,
    selectedAyahId: Int? = null,
    arabicFontSize: Float = 28f,
    arabicFontFamily: FontFamily = AmiriFontFamily,
    showRuledLines: Boolean = true,
    lineColor: Color = MushafLineColor,
    highlightColor: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 1f),
    selectedColor: Color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
    highlightBorder: Color = MaterialTheme.colorScheme.primary,
    selectedBorder: Color = MaterialTheme.colorScheme.tertiary,
    textColor: Color = MaterialTheme.colorScheme.onBackground,
    showTajweed: Boolean = false,
    tajweedUnderline: Boolean = false,
    onRuleTap: (String) -> Unit = {}
) {
    val isDarkTheme = isSystemInDarkTheme()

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

    val annotatedText = remember(
        ayahs, tajweedByAyahId, highlightedAyahId, selectedAyahId,
        highlightColor, selectedColor, markerBracketColor, markerNumberColor,
        divisionMarkerColor
    ) {
        buildMushafAnnotatedString(
            ayahs = ayahs,
            tajweedByAyahId = tajweedByAyahId,
            highlightedAyahId = highlightedAyahId,
            selectedAyahId = selectedAyahId,
            highlightColor = highlightColor,
            selectedColor = selectedColor,
            markerBracketColor = markerBracketColor,
            markerNumberColor = markerNumberColor,
            divisionMarkerColor = divisionMarkerColor
        )
    }

    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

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
                style = TextStyle(
                    fontFamily = arabicFontFamily,
                    fontSize = arabicFontSize.sp,
                    lineHeight = (arabicFontSize * 2.5).sp,
                    textDirection = TextDirection.Rtl,
                    textAlign = TextAlign.Justify,
                    color = textColor
                ),
                onTextLayout = { result -> textLayoutResult = result },
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(intoView)
                    .pointerInput(annotatedText, ayahs) {
                        detectTapGestures { position ->
                            val layout = textLayoutResult ?: return@detectTapGestures
                            val offset = layout.getOffsetForPosition(position)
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
                                    onAyahClick(ayah, tapY)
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
                    // An outline round the span background above, traced from the same
                    // range so it sits exactly on the highlight's edge.
                    .drawBehind {
                        val layout = textLayoutResult ?: return@drawBehind
                        // Same precedence as the background: the recited verse wins if it is
                        // also the selected one; otherwise each outlines its own verse.
                        listOfNotNull(
                            selectedAyahId?.takeIf { it != highlightedAyahId }?.let { it to selectedBorder },
                            highlightedAyahId?.let { it to highlightBorder },
                        ).forEach { (ayahId, color) ->
                            val range = ayahRange(annotatedText, ayahId)
                            if (range != null && !range.isEmpty()) {
                                drawPath(
                                    path = layout.getPathForRange(range.first, range.last + 1),
                                    color = color,
                                    style = Stroke(width = 1.dp.toPx()),
                                )
                            }
                        }
                    }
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
    highlightColor: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 1f),
    selectedColor: Color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
    highlightBorder: Color = MaterialTheme.colorScheme.primary,
    selectedBorder: Color = MaterialTheme.colorScheme.tertiary,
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
        highlightBorder = highlightBorder,
        selectedBorder = selectedBorder,
        textColor = textColor,
        showTajweed = showTajweed,
        tajweedUnderline = tajweedUnderline,
        onRuleTap = onRuleTap
    )
}

private const val AYAH_TAG = "AYAH"

/**
 * The structural signs a printed Mushaf carries in and around the text.
 *
 * The page reader showed none of them: a reader following a hizb, looking for the end of a
 * rukūʿ, or checking whether a verse takes a prostration had to leave the page to find out.
 * They are the actual Unicode signs rather than drawn substitutes, so they inherit the
 * Quran font and scale with it.
 */
private const val RUB_EL_HIZB = "۞"  // ۞ — opens a hizb quarter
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
    highlightedAyahId: Int?,
    selectedAyahId: Int?,
    highlightColor: Color,
    selectedColor: Color,
    markerBracketColor: Color,
    markerNumberColor: Color,
    divisionMarkerColor: Color
): AnnotatedString {
    return buildAnnotatedString {
        ayahs.forEachIndexed { index, ayah ->
            val start = length

            // Pre-parsed tajweed (already bismillah-stripped) if available for
            // this ayah, else the plain bismillah-stripped Arabic text.
            // ۞ opens a hizb quarter, so it sits before the verse's first word — the same
            // place a printed Mushaf puts it.
            if (ayah.isRubStart) {
                appendDivisionMarker(RUB_EL_HIZB, divisionMarkerColor)
                append(" ")
            }

            val tajweed = tajweedByAyahId[ayah.id]
            if (tajweed != null) {
                append(tajweed)
            } else {
                append(ayah.getDisplayArabicText())
            }

            append(" ")
            appendAyahEndMarker(ayah.ayahNumber, markerBracketColor, markerNumberColor)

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

            val end = length

            addStringAnnotation(
                tag = AYAH_TAG,
                annotation = ayah.id.toString(),
                start = start,
                end = end
            )

            // Audio highlight takes priority
            if (ayah.id == highlightedAyahId) {
                addStyle(
                    style = SpanStyle(background = highlightColor),
                    start = start,
                    end = end
                )
            } else if (ayah.id == selectedAyahId) {
                // Selection highlight (tooltip active)
                addStyle(
                    style = SpanStyle(background = selectedColor),
                    start = start,
                    end = end
                )
            }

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