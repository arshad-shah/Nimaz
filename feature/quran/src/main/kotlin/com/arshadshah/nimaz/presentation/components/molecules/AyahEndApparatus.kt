package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.arshadshah.nimaz.domain.model.Ayah

/*
 * What a verse carries after its end-of-ayah ornament, in the order a printed Mushaf sets it:
 * ۩ for a verse of prostration, ع closing a rukūʿ, then the reader's own bookmark / favourite /
 * note (#718). The Mushaf page (`MushafContinuousText`) and the verse list (`AyahItem`) both
 * build their Arabic line through here, so a marked verse reads the same in both modes and the
 * two cannot drift apart.
 */

/**
 * The structural signs. They are the actual Unicode signs rather than drawn substitutes, so they
 * inherit the Quran font and scale with it. The hizb quarter's ۞ is not among them: it is the
 * text's own.
 */
internal const val SAJDA_SIGN = "۩"   // ۩ — a verse of prostration
internal const val RUKU_SIGN = "ع"    // ع — closes a rukūʿ

/** Each mark's share of a line, in em: a glyph of [MARK_EM_ICON] and the space beside it. */
private const val MARK_EM_WIDTH = 0.6f
private const val MARK_EM_ICON = 0.5f

/**
 * What the placeholder stands for in the text itself. Not the default U+FFFD, which a screen
 * reader would announce: the glyphs inside carry their own descriptions.
 */
private const val MARK_ALTERNATE_TEXT = "​"

/** The inline-content id for one combination of marks — a page needs at most seven. */
internal fun AyahMarkers.inlineId(): String =
    "ayah-marks-" + listOf(isBookmarked, isFavourite, hasNote).joinToString("") { if (it) "1" else "0" }

/**
 * Appends, after a verse's end-of-ayah ornament, its ۩ and ع signs (tinted [signColor], so they
 * read as apparatus rather than text) and an inline placeholder for its [markers].
 *
 * [separator] goes before each piece. The Mushaf page uses a plain space, so its justified text
 * can break there; the verse list uses a no-break space, so the ornament, the signs and the
 * marks travel as one unit and none of them can wrap onto a line by itself.
 *
 * Pair with [ayahMarksInlineContent], which supplies the placeholder's glyphs.
 */
internal fun AnnotatedString.Builder.appendAyahEndApparatus(
    ayah: Ayah,
    markers: AyahMarkers?,
    signColor: Color,
    separator: String = " ",
) {
    if (ayah.sajdaType != null) {
        append(separator)
        withStyle(SpanStyle(color = signColor)) { append(SAJDA_SIGN) }
    }
    if (ayah.isRukuEnd) {
        append(separator)
        withStyle(SpanStyle(color = signColor)) { append(RUKU_SIGN) }
    }
    // The reader's own marks come last, after scripture and its apparatus (#718).
    markers?.takeUnless(AyahMarkers::isEmpty)?.let { saved ->
        append(separator)
        appendInlineContent(saved.inlineId(), MARK_ALTERNATE_TEXT)
    }
}

/**
 * The glyphs for every distinct combination in [markers], keyed as [appendAyahEndApparatus]
 * keys its placeholders. Sized in em, so the marks scale with the reader's Arabic font size
 * ([arabicFontSize], in sp) — real icons from [AyahSavedMarks], never text glyphs.
 */
internal fun ayahMarksInlineContent(
    markers: Collection<AyahMarkers>,
    arabicFontSize: Float,
): Map<String, InlineTextContent> =
    markers.filterNot(AyahMarkers::isEmpty)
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
