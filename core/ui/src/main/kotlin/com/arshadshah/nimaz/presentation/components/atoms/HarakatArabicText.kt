package com.arshadshah.nimaz.presentation.components.atoms

import android.content.res.Configuration
import android.graphics.BlendMode
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.fonts.Font
import android.graphics.text.TextRunShaper
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.domain.model.QaidaMarks
import com.arshadshah.nimaz.presentation.theme.AmiriFontFamily
import com.arshadshah.nimaz.presentation.theme.QaidaMarkColors
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode

/**
 * Renders a Qaida cell with **only the mark its lesson teaches** coloured, so a child sees the
 * one thing the lesson is about (owner-approved Qaida rebuild):
 *  - fatha, fathatayn, standing fatha → red ("a")
 *  - kasra, kasratayn, standing kasra → blue ("i")
 *  - damma, dammatayn, inverted damma → green ("u")
 *  - madd / leen letters → orange, sukoon → purple, shadda → amber
 *
 * [highlightGroup] is the cell's `highlight_group` from the content; `QaidaMarks` decides which
 * characters carry the taught mark and [QaidaMarkColors] which colour it is. Everything else —
 * the letter and any mark the lesson is not teaching — keeps [baseColor].
 *
 * This used to tint *every* mark by a substring match on the group: damma shared fatha's colour,
 * lesson 5's `tanween_*` groups matched nothing (no colour at all), and the standing kasra and
 * inverted damma fell outside the tinted range.
 *
 * The colour is painted glyph by glyph over a one-colour drawing of the cell, never as a colour
 * span: a span splits the text into runs and pulls a mark off its letter (see [drawTaughtGlyphs]).
 *
 * When [playing], the whole glyph is drawn in [playingColor] (the tile supplies the accent
 * background behind it).
 */
@Composable
fun HarakatArabicText(
    text: String,
    highlightGroup: String?,
    modifier: Modifier = Modifier,
    size: ArabicTextSize = ArabicTextSize.EXTRA_LARGE,
    baseColor: Color = MaterialTheme.colorScheme.onSurface,
    playing: Boolean = false,
    playingColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
    val mark = QaidaMarks.forGroup(highlightGroup)
    val taughtColor = mark?.let { QaidaMarkColors.of(it.family) } ?: baseColor
    val ink = if (playing) playingColor else baseColor
    val markColor = if (playing) playingColor else taughtColor
    val highlighted = remember(text, mark) { QaidaMarks.highlights(text, mark) }
    val style = TextStyle(
        fontFamily = AmiriFontFamily,
        fontSize = size.fontSize,
        lineHeight = size.lineHeight,
        textAlign = TextAlign.Center,
        textDirection = TextDirection.Rtl,
    )
    val coloured = highlighted.isNotEmpty() && markColor != ink

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        when {
            !coloured -> Text(text = text, modifier = modifier, color = ink, style = style)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                val typeface = LocalFontFamilyResolver.current.resolve(AmiriFontFamily).value as? Typeface
                val fontPx = with(LocalDensity.current) { size.fontSize.toPx() }
                var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
                Text(
                    text = text,
                    color = ink,
                    style = style,
                    onTextLayout = { layout = it },
                    modifier = modifier
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            val result = layout ?: return@drawWithContent
                            if (typeface != null && result.layoutInput.text.text == text) {
                                drawTaughtGlyphs(text, highlighted, result, typeface, fontPx, markColor)
                            }
                        },
                )
            }
            else -> Text(
                text = qaidaClusterText(text, highlighted, baseColor = ink, markColor = markColor),
                modifier = modifier,
                style = style,
            )
        }
    }
}

/**
 * Paints the taught glyphs in [markColor] exactly where the one-colour [layout] put them.
 *
 * The cell itself is drawn as **one** text run in the letter's colour, because Android lays out
 * every colour span as a separate run: a combining mark split from its letter that way is drawn
 * unattached — the fatha at the letter's left edge, the kasra hanging below-left. So no span is
 * used. Instead the line is shaped again with the same font and size, the glyphs that carry the
 * taught mark are picked out, and each is erased from the base drawing and repainted in its colour
 * at its own shaped position, so it lands on the very pixels the uncoloured mark covers.
 *
 * Which glyphs are taught: for a mark, the glyphs that disappear when the taught marks are taken
 * out of the text (marks never change the letters' joining, and a contextual mark variant is
 * still the one that disappears); for a madd or leen letter, its own glyph shaped in context, the
 * instance nearest that character's box.
 */
@RequiresApi(Build.VERSION_CODES.S)
private fun DrawScope.drawTaughtGlyphs(
    text: String,
    highlighted: Set<Int>,
    layout: TextLayoutResult,
    typeface: Typeface,
    fontPx: Float,
    markColor: Color,
) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = typeface
        textSize = fontPx
    }
    val glyphs = taughtGlyphs(text, highlighted, layout, paint)
    if (glyphs.isEmpty()) return
    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas
        val eraser = Paint(paint).apply { blendMode = BlendMode.DST_OUT }
        val brush = Paint(paint).apply { color = markColor.toArgb() }
        listOf(eraser, brush).forEach { pass ->
            glyphs.forEach { g ->
                native.drawGlyphs(intArrayOf(g.id), 0, floatArrayOf(g.x, g.y), 0, 1, g.font, pass)
            }
        }
    }
}

/** One shaped glyph: its id in [font], drawn with its pen at ([x], [y]). */
internal class ShapedGlyph(val id: Int, val x: Float, val y: Float, val font: Font)

/** The glyphs of [text], laid out as [layout] lays it out, that show the characters at [highlighted]. */
@RequiresApi(Build.VERSION_CODES.S)
internal fun taughtGlyphs(
    text: String,
    highlighted: Set<Int>,
    layout: TextLayoutResult,
    paint: Paint,
): List<ShapedGlyph> {
    val markIndices = highlighted.filter { text[it].isCombiningMark() }.toSet()
    val letterIndices = highlighted - markIndices
    val all = glyphIdCounts(text, paint)
    val taughtMarkIds = surplus(all, glyphIdCounts(text.filterIndexed { i, _ -> i !in markIndices }, paint))
    val anyMarkIds = surplus(all, glyphIdCounts(text.filterNot { it.isCombiningMark() }, paint))
    val out = mutableListOf<ShapedGlyph>()
    for (line in 0 until layout.lineCount) {
        val start = layout.getLineStart(line)
        val end = layout.getLineEnd(line, visibleEnd = true)
        if (end <= start) continue
        val shaped = TextRunShaper.shapeTextRun(
            text, start, end - start, 0, text.length,
            layout.getLineLeft(line), layout.getLineBaseline(line), true, paint,
        )
        val glyphs = (0 until shaped.glyphCount()).map {
            ShapedGlyph(shaped.getGlyphId(it), shaped.getGlyphX(it), shaped.getGlyphY(it), shaped.getFont(it))
        }
        glyphs.filterTo(out) { it.id in taughtMarkIds }
        // A taught letter: its own glyph (shaped in context, so in its joined form), and of the
        // letter glyphs with that id on this line, the one nearest the character's box.
        letterIndices.filter { it in start until end }.forEach { index ->
            val ids = glyphIdCounts(text, paint, index).keys
            val centre = layout.getBoundingBox(index).center.x
            glyphs.filter { it.id in ids && it.id !in anyMarkIds }
                .minByOrNull { kotlin.math.abs(it.x - centre) }
                ?.let { out += it }
        }
    }
    return out
}

@RequiresApi(Build.VERSION_CODES.S)
private fun glyphIdCounts(text: String, paint: Paint, only: Int? = null): Map<Int, Int> {
    if (text.isEmpty()) return emptyMap()
    val start = only ?: 0
    val count = if (only == null) text.length else 1
    val shaped = TextRunShaper.shapeTextRun(text, start, count, 0, text.length, 0f, 0f, true, paint)
    return (0 until shaped.glyphCount()).groupingBy { shaped.getGlyphId(it) }.eachCount()
}

/** The glyph ids [with] has more of than [without]. */
private fun surplus(with: Map<Int, Int>, without: Map<Int, Int>): Set<Int> =
    with.filter { (id, n) -> n > (without[id] ?: 0) }.keys

/** Arabic combining marks: harakat, tanween, shadda, sukoon, maddah, the small marks, dagger alif. */
private fun Char.isCombiningMark(): Boolean = code in 0x064B..0x065F || code == 0x0670

/**
 * Before Android 12 there is no shaping API to find a glyph by, so the colour goes on the whole
 * cluster — the letter together with every mark on it. A span boundary then never falls between
 * a letter and its marks, which is what pulled the marks off their letters; the price is that
 * the letter takes the colour too.
 */
internal fun qaidaClusterText(
    text: String,
    highlighted: Set<Int>,
    baseColor: Color,
    markColor: Color,
): AnnotatedString {
    val inColour = BooleanArray(text.length)
    highlighted.forEach { index ->
        var start = index
        while (start > 0 && text[start].isCombiningMark()) start--
        var end = start + 1
        while (end < text.length && text[end].isCombiningMark()) end++
        for (i in start until end) inColour[i] = true
    }
    return buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            var j = i
            while (j < text.length && inColour[j] == inColour[i]) j++
            withStyle(SpanStyle(color = if (inColour[i]) markColor else baseColor)) { append(text, i, j) }
            i = j
        }
    }
}

// ==================== PREVIEWS ====================

/**
 * Shows the same letter with each [highlightGroup] so the red/blue/green vowel colours are
 * visible, plus the [playing] state.
 */
@Composable
private fun HarakatArabicTextShowcase() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        HarakatArabicText(text = "بَ", highlightGroup = "fatha")
        HarakatArabicText(text = "بُ", highlightGroup = "damma")
        HarakatArabicText(text = "بِ", highlightGroup = "kasra")
        HarakatArabicText(text = "بَا", highlightGroup = null)
        HarakatArabicText(text = "بَ", highlightGroup = "fatha", playing = true)
    }
}

@Preview(showBackground = true, name = "Harakat Arabic Text — Light")
@Composable
private fun HarakatArabicTextLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) {
        HarakatArabicTextShowcase()
    }
}

@Preview(
    showBackground = true, name = "Harakat Arabic Text — Dark",
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
@Composable
private fun HarakatArabicTextDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) {
        HarakatArabicTextShowcase()
    }
}
