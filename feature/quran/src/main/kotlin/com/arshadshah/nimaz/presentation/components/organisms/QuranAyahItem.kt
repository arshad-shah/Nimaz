package com.arshadshah.nimaz.presentation.components.organisms

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.core.util.TajweedParser
import com.arshadshah.nimaz.domain.model.Ayah
import com.arshadshah.nimaz.domain.model.SajdaType
import com.arshadshah.nimaz.domain.model.TranslationLanguage
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadge
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeDefaults
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeEmphasis
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeShape
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazDivider
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.components.molecules.AyahMarkers
import com.arshadshah.nimaz.presentation.components.molecules.AyahTap
import com.arshadshah.nimaz.presentation.components.molecules.appendAyahEndApparatus
import com.arshadshah.nimaz.presentation.components.molecules.ayahMarksInlineContent
import com.arshadshah.nimaz.presentation.foundation.text.BISMILLAH_TEXT
import com.arshadshah.nimaz.presentation.foundation.text.appendAyahEndMarker
import com.arshadshah.nimaz.presentation.foundation.text.getDisplayArabicText
import com.arshadshah.nimaz.presentation.foundation.text.hasLeadingBismillah
import com.arshadshah.nimaz.presentation.theme.AmiriFontFamily
import com.arshadshah.nimaz.presentation.theme.ArabicTextStyles
import com.arshadshah.nimaz.presentation.theme.LocalIsDarkTheme
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.theme.NimazPalette
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.QuranSurfaceColors
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import com.arshadshah.nimaz.presentation.theme.asTranslationText

/** The verse's side margins. 20dp (the prototype's) made long verses wrap to an extra line. */
private val AyahSideMargin = 15.dp

/**
 * One verse of the list reader, **flowing** (the owner's Alt A): borderless, closed by a hairline.
 *
 * - The verse number lives only in the gold end-of-ayah ornament, as Arabic-Indic numerals, the
 *   way a printed Mushaf numbers its verses. There is no Latin number — the owner chose that even
 *   with the translation hidden. A screen reader hears "Verse N" on every verse, from semantics.
 * - After the ornament, on the same line and glued to it with no-break spaces: ۩ for a verse of
 *   prostration, ع closing a rukūʿ, then the reader's bookmark / favourite / note as real icons —
 *   exactly what the Mushaf page sets there, through the same helper
 *   ([appendAyahEndApparatus]), so a marked verse looks the same in both modes.
 * - The words for those signs (sajdah, hizb quarter, rukūʿ) and the khatam tick sit in one small
 *   row under the verse, drawn only when there is something in it: an ordinary verse reserves no
 *   space for it.
 */
@Composable
internal fun AyahItem(
    ayah: Ayah,
    showTranslation: Boolean,
    showTransliteration: Boolean = false,
    arabicFontSize: Float,
    arabicFontFamily: FontFamily = AmiriFontFamily,
    /** Language of the translation prose, which decides the face, direction and leading it
     *  is drawn with — see [com.arshadshah.nimaz.presentation.theme.asTranslationText]. */
    translationLanguage: TranslationLanguage = TranslationLanguage.ENGLISH,
    fontSize: Float,
    isHighlighted: Boolean = false,
    /**
     * The verse whose quick popup is open: washed like the selected verse on a Mushaf page, so
     * the popup visibly belongs to it. The recitation highlight wins when both apply.
     */
    isSelected: Boolean = false,
    isAudioPlaying: Boolean = false,
    isFavorite: Boolean = false,
    /** Whether a note has been written on this verse — drawn as a third marker. */
    hasNote: Boolean = false,
    isKhatamRead: Boolean = false,
    isKhatamMode: Boolean = false,
    showTajweed: Boolean = false,
    tajweedUnderline: Boolean = false,
    /**
     * Opens the ayah sheet, which carries every per-verse action — on a long press when
     * [onQuickActions] is set, on a tap when it is not.
     */
    onOpenActions: () -> Unit = {},
    /**
     * A tap: open the verse popup at the touch. Gets the touch and this verse's bounds in window
     * coordinates, so the host can place the popup beside the verse rather than over it.
     */
    onQuickActions: ((AyahTap) -> Unit)? = null,
    onKhatamToggle: () -> Unit = {},
    /**
     * Draws the rule that closes this verse. The reader turns it off for the last verse in the
     * list, where there is no next verse to divide from and the line would hang over whitespace.
     */
    showDivider: Boolean = true,
    modifier: Modifier = Modifier
) {
    val isDarkTheme = LocalIsDarkTheme.current

    val bgColor by animateColorAsState(
        targetValue = when {
            isHighlighted -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
            isSelected -> QuranSurfaceColors.ayahSelectedFill
            else -> Color.Transparent
        },
        animationSpec = tween(300),
        label = "ayah_highlight"
    )

    // Where the row is and where it was last touched, read when the tap lands. Holders, not
    // state: they change on every scroll and nothing should recompose for them.
    val rowCoordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val lastDown = remember { arrayOf(Offset.Zero) }
    val sheetLabel = stringResource(R.string.more)
    // The ornament's numerals are Arabic-Indic and there is no other number on the row, so the
    // number is said in words: every verse, whatever is shown.
    val verseLabel = stringResource(R.string.reader_verse_cd, ayah.numberInSurah)

    // The words under the verse, worked out first: the row is drawn only when one applies.
    val sajdaLabel = ayah.sajdaType?.let {
        stringResource(if (it == SajdaType.OBLIGATORY) R.string.sajdah_wajib else R.string.sajdah)
    }
    // Hizb quarter — marked on the verse that *opens* the quarter, the way a printed Mushaf
    // marks it. `rubNumber` counts all 240 quarters in the book; `quarterInHizb` is the 1..4
    // position within the hizb.
    val quarterLabel = if (ayah.isRubStart) {
        when (ayah.quarterInHizb) {
            1 -> stringResource(R.string.hizb_format, ayah.hizbOfQuarter)
            2 -> stringResource(R.string.hizb_quarter_format, ayah.hizbOfQuarter)
            3 -> stringResource(R.string.hizb_half_format, ayah.hizbOfQuarter)
            4 -> stringResource(R.string.hizb_three_quarter_format, ayah.hizbOfQuarter)
            else -> null
        }
    } else {
        null
    }
    // Rukūʿ — on the verse that *closes* the section, as the ع after it does in print.
    val rukuLabel = ayah.rukuNumber?.takeIf { ayah.isRukuEnd }
        ?.let { stringResource(R.string.ruku_format, it) }
    val hasFooter = sajdaLabel != null || quarterLabel != null || rukuLabel != null || isKhatamMode

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(bgColor)
            .semantics { contentDescription = verseLabel }
            // Said only of the one verse it is true of: "not selected" on every other verse
            // would be noise on a screen of a hundred rows.
            .then(if (isSelected) Modifier.semantics { selected = true } else Modifier)
            .onGloballyPositioned { rowCoordinates[0] = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    lastDown[0] = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial,
                    ).position
                }
            }
            // The whole verse is the target. Rule 8's card guidance does not apply — this is a
            // list row inside a reader, not a card, and wrapping it in a NimazCard would put a
            // border around every verse of the Qur'an.
            .then(
                if (onQuickActions == null) {
                    Modifier.clickable(onClick = onOpenActions)
                } else {
                    Modifier.combinedClickable(
                        onClick = {
                            val coords = rowCoordinates[0]
                            val origin = coords?.takeIf { it.isAttached }
                                ?.localToWindow(Offset.Zero) ?: Offset.Zero
                            val size = coords?.size?.toSize() ?: Size.Zero
                            onQuickActions(
                                AyahTap(
                                    x = origin.x + lastDown[0].x,
                                    y = origin.y + lastDown[0].y,
                                    highlightBounds = Rect(origin, size),
                                )
                            )
                        },
                        onLongClick = onOpenActions,
                        onLongClickLabel = sheetLabel,
                    )
                }
            )
    ) {
        Column(
            modifier = Modifier.padding(
                start = AyahSideMargin,
                end = AyahSideMargin,
                top = 10.dp,
                // The row under the verse brings its own height; without it the verse needs
                // the room before the rule itself.
                bottom = if (hasFooter) 4.dp else 12.dp,
            )
        ) {
            AyahArabicLine(
                ayah = ayah,
                markers = AyahMarkers(
                    isBookmarked = ayah.isBookmarked,
                    isFavourite = isFavorite,
                    hasNote = hasNote,
                ),
                arabicFontSize = arabicFontSize,
                arabicFontFamily = arabicFontFamily,
                showTajweed = showTajweed,
                tajweedUnderline = tajweedUnderline,
                isDarkTheme = isDarkTheme,
            )

            // Transliteration: how the Arabic above it sounds, so it follows the Arabic. A plain
            // italic line — the outlined box it used to sit in went for the reason the
            // translation's did: a box per verse is a border per verse.
            val transliteration = ayah.transliteration
            if (showTransliteration && transliteration != null) {
                Text(
                    text = transliteration,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = fontSize.sp,
                        lineHeight = (fontSize * 1.5f).sp,
                        fontStyle = FontStyle.Italic,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp, bottom = 4.dp),
                )
            }

            val translation = ayah.translation
            if (showTranslation && translation != null) {
                // Plain text, not an outlined box. The catalogue ships right-to-left
                // translations (Urdu), so the paragraph direction comes from the text itself
                // rather than from the app's locale — see `asTranslationText`.
                Text(
                    text = translation,
                    style = MaterialTheme.typography.bodyMedium
                        .asTranslationText(translationLanguage, fontSize.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }

            if (hasFooter) {
                Row(
                    modifier = Modifier
                        .testTag(AYAH_FOOTER_TAG)
                        .fillMaxWidth()
                        .heightIn(min = 32.dp)
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    sajdaLabel?.let {
                        NimazBadge(
                            text = it,
                            shape = NimazBadgeShape.ROUNDED,
                            size = NimazBadgeSize.SMALL,
                            colors = NimazBadgeDefaults.feature(
                                color = NimazPalette.Red600,
                                emphasis = NimazBadgeEmphasis.SOFT
                            )
                        )
                    }
                    quarterLabel?.let {
                        NimazBadge(
                            text = it,
                            tone = NimazTone.SUCCESS,
                            emphasis = NimazBadgeEmphasis.SOFT,
                            shape = NimazBadgeShape.ROUNDED,
                            size = NimazBadgeSize.SMALL
                        )
                    }
                    rukuLabel?.let {
                        NimazBadge(
                            text = it,
                            tone = NimazTone.ACCENT,
                            emphasis = NimazBadgeEmphasis.SOFT,
                            shape = NimazBadgeShape.ROUNDED,
                            size = NimazBadgeSize.SMALL
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    if (isKhatamMode) {
                        NimazIconButton(
                            icon = if (isKhatamRead) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                            onClick = onKhatamToggle,
                            contentDescription = stringResource(
                                if (isKhatamRead) R.string.cd_mark_as_unread else R.string.cd_mark_as_read
                            ),
                            colors = IconButtonDefaults.iconButtonColors(
                                contentColor = if (isKhatamRead) NimazColors.Success
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        }

        // A hairline inset to the verse's own margins, held back to 70%: the boundary between
        // two verses, not a rule across the screen.
        if (showDivider) {
            NimazDivider(
                modifier = Modifier.padding(horizontal = AyahSideMargin),
                alpha = 0.7f,
            )
        }
    }
}

/**
 * The verse's Arabic, its gold end-of-ayah ornament, and what follows the ornament — one
 * right-to-left paragraph, aligned to the right edge as a printed page sets it.
 *
 * With tajweed on (and the verse carrying it) the text is coloured by rule, and a tap on a
 * coloured word explains the rule (#294); otherwise it is plain ink and a tap falls through to
 * the row.
 */
@Composable
private fun AyahArabicLine(
    ayah: Ayah,
    markers: AyahMarkers,
    arabicFontSize: Float,
    arabicFontFamily: FontFamily,
    showTajweed: Boolean,
    tajweedUnderline: Boolean,
    isDarkTheme: Boolean,
) {
    val textColor = MaterialTheme.colorScheme.onBackground
    // Ayah end-marker: gold brackets + teal number, matching the ornament language.
    val markerBracketColor = NimazColors.Gold500
    val markerNumberColor = MaterialTheme.colorScheme.primary
    val signColor = NimazColors.Gold500
    val textTajweed = ayah.textTajweed?.takeIf { showTajweed }

    val annotated = remember(
        ayah, textTajweed, isDarkTheme, textColor, markerBracketColor, markerNumberColor,
        signColor, tajweedUnderline, markers,
    ) {
        buildAnnotatedString {
            if (textTajweed != null) {
                append(
                    TajweedParser.parse(
                        tajweedText = textTajweed,
                        isDarkTheme = isDarkTheme,
                        defaultColor = textColor,
                        stripPrefix = if (ayah.hasLeadingBismillah) BISMILLAH_TEXT else null,
                        annotateRules = true,  // enable tap-to-explain (#294)
                        underlineRules = tajweedUnderline
                    )
                )
            } else {
                withStyle(SpanStyle(color = textColor)) { append(ayah.getDisplayArabicText()) }
            }
            // No-break spaces from here on: the ornament, the signs and the marks travel as
            // one unit, so none of them can wrap onto a line of its own.
            append(NO_BREAK_SPACE)
            appendAyahEndMarker(ayah.numberInSurah, markerBracketColor, markerNumberColor)
            appendAyahEndApparatus(ayah, markers, signColor, separator = NO_BREAK_SPACE)
        }
    }
    val inlineContent = remember(markers, arabicFontSize) {
        ayahMarksInlineContent(listOf(markers), arabicFontSize)
    }

    var tappedRuleCode by remember { mutableStateOf<String?>(null) }
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        BasicText(
            text = annotated,
            inlineContent = inlineContent,
            onTextLayout = { result -> textLayoutResult = result },
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (textTajweed == null) {
                        Modifier
                    } else {
                        Modifier.pointerInput(annotated) {
                            detectTapGestures { position ->
                                val layout = textLayoutResult ?: return@detectTapGestures
                                val offset = layout.getOffsetForPosition(position)
                                annotated.getStringAnnotations(
                                    tag = TajweedParser.RULE_TAG, start = offset, end = offset
                                ).firstOrNull()?.let { tappedRuleCode = it.item }
                            }
                        }
                    }
                ),
            style = ArabicTextStyles.quranLarge.copy(
                fontFamily = arabicFontFamily,
                fontSize = arabicFontSize.sp,
                lineHeight = (arabicFontSize * 2).sp,
                textAlign = TextAlign.Start,
                textDirection = TextDirection.Rtl,
                color = textColor,
            ),
        )
    }
    tappedRuleCode?.let { code ->
        TajweedRuleSheet(ruleCode = code, onDismiss = { tappedRuleCode = null })
    }
}

private const val NO_BREAK_SPACE = "\u00A0"

/** The row of labels under a verse, for tests: it exists only when it has something to say. */
internal const val AYAH_FOOTER_TAG = "ayah_footer"

/**
 * Showcase of every [AyahItem] state: plain, active bookmark/favourite, audio
 * playing + highlighted, transliteration shown, a sajdah verse, a verse opening a
 * hizb quarter, a verse opening a rukūʿ, and khatam (read-tracking) mode. Rendered
 * for both themes below.
 */
@Composable
private fun AyahItemShowcase() {
    val baseArabic =
        "\u0628\u0650\u0633\u0652\u0645\u0650 \u0671\u0644\u0644\u0651\u064E\u0647\u0650 \u0671\u0644\u0631\u0651\u064E\u062D\u0652\u0645\u064E\u0670\u0646\u0650 \u0671\u0644\u0631\u0651\u064E\u062D\u0650\u064A\u0645\u0650"

    fun ayah(
        n: Int,
        bookmarked: Boolean = false,
        hizb: Int = 1,
        rub: Int = 0,
        sajda: SajdaType? = null,
        transliteration: String? = null,
        ruku: Int? = null,
    ) = Ayah(
        id = n,
        surahNumber = 1,
        ayahNumber = n,
        textArabic = baseArabic,
        textSimple = "bismillah al-rahman al-raheem",
        juzNumber = 1,
        hizbNumber = hizb,
        rubNumber = rub,
        pageNumber = 1,
        sajdaType = sajda,
        sajdaNumber = if (sajda != null) 1 else null,
        translation = "In the name of Allah, the Most Gracious, the Most Merciful.",
        isBookmarked = bookmarked,
        transliteration = transliteration,
        rukuNumber = ruku,
        isRukuEnd = ruku != null,
        isRubStart = rub > 0,
    )

    Column(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
        // 1. Plain verse, translation only
        AyahItem(
            ayah = ayah(1),
            showTranslation = true,
            arabicFontSize = 28f,
            fontSize = 16f,
        )
        // 2. Active states: bookmarked + favourited
        AyahItem(
            ayah = ayah(2, bookmarked = true),
            showTranslation = true,
            isFavorite = true,
            arabicFontSize = 28f,
            fontSize = 16f,
        )
        // 3. Audio playing + highlighted row
        AyahItem(
            ayah = ayah(3),
            showTranslation = true,
            isAudioPlaying = true,
            isHighlighted = true,
            arabicFontSize = 28f,
            fontSize = 16f,
        )
        // 4. Transliteration shown
        AyahItem(
            ayah = ayah(
                4,
                transliteration = "Bismi ll\u0101hi r-ra\u1E25m\u0101ni r-ra\u1E25\u012Bm"
            ),
            showTranslation = true,
            showTransliteration = true,
            arabicFontSize = 28f,
            fontSize = 16f,
        )
        // 5. Sajdah verse marker
        AyahItem(
            ayah = ayah(5, sajda = SajdaType.OBLIGATORY),
            showTranslation = true,
            arabicFontSize = 28f,
            fontSize = 16f,
        )
        // 6. Hizb / quarter marker
        AyahItem(
            ayah = ayah(6, hizb = 2, rub = 6),
            showTranslation = true,
            arabicFontSize = 28f,
            fontSize = 16f,
        )
        // 6b. Rukūʿ marker, alongside a quarter marker on the same verse
        AyahItem(
            ayah = ayah(8, hizb = 2, rub = 5, ruku = 3),
            showTranslation = true,
            arabicFontSize = 28f,
            fontSize = 16f,
        )
        // 7. Khatam mode (read-tracking), marked read — and, being last, with no closing rule
        AyahItem(
            ayah = ayah(7),
            showTranslation = true,
            isKhatamMode = true,
            isKhatamRead = true,
            arabicFontSize = 28f,
            fontSize = 16f,
            showDivider = false,
        )
    }
}

@Preview(name = "Ayah Item \u00B7 Light", showBackground = true, heightDp = 1600)
@Composable
private fun AyahItemShowcaseLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) {
        AyahItemShowcase()
    }
}

@Preview(name = "Ayah Item \u00B7 Dark", showBackground = true, heightDp = 1600)
@Composable
private fun AyahItemShowcaseDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) {
        AyahItemShowcase()
    }
}
