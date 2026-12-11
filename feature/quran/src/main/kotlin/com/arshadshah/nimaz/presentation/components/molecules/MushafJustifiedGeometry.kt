package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.ResolvedTextDirection
import kotlin.math.abs

/*
 * Where the words of a justified Mushaf page are actually drawn.
 *
 * The Uthmani page is one justified paragraph. Android stretches each line to the full width by
 * widening its spaces when it *draws* the text, but its position queries — getHorizontal, and so
 * Compose's `getPathForRange`, `getBoundingBox`, `getHorizontalPosition` and
 * `getOffsetForPosition` — measure the line as if it were not justified (checked on API 34's
 * `android.text.Layout`: only `drawText` and `getLineExtent` call `TextLine.justify`). On a
 * right-to-left line those answers start at the right edge and fall short on the left, by the
 * width all the stretched spaces add. A highlight drawn from them misses the line's left-most
 * word and lies over the next verse's words instead; a tap there selects the wrong verse.
 *
 * This file puts the stretch back: per line, the extra width per space is the line's spare width
 * over its space count, and each word moves by that much for every space before it on the line.
 * When a platform does report justified positions, the spare width comes out as zero and nothing
 * moves.
 */

/** One space-separated word on a laid-out line: its characters and where it is drawn. */
internal class MushafToken(
    val range: IntRange,
    /** Where the platform's (unjustified) positions put the word. */
    val measuredLeft: Float,
    val measuredRight: Float,
    /** What justification adds to those positions on this line. */
    val shift: Float,
) {
    val left: Float get() = measuredLeft + shift
    val right: Float get() = measuredRight + shift
}

/**
 * Every word on [line], at the x the justified text is drawn at, in reading order. Only the
 * U+0020 space separates words, and only it is stretched (`TextLine.isStretchableWhitespace`).
 */
internal fun TextLayoutResult.justifiedTokens(line: Int): List<MushafToken> {
    val text = layoutInput.text.text
    val start = getLineStart(line)
    val end = getLineEnd(line, visibleEnd = true)
    if (end <= start) return emptyList()

    val ranges = ArrayList<IntRange>()
    var tokenStart = -1
    for (i in start..end) {
        val space = i == end || text[i] == ' '
        if (!space && tokenStart < 0) tokenStart = i
        if (space && tokenStart >= 0) {
            ranges += tokenStart until i
            tokenStart = -1
        }
    }
    if (ranges.isEmpty()) return emptyList()

    // A word's two edges are the positions of its first character and of the character after
    // its last: the boundaries with the spaces either side, which share its direction.
    // At the very end of a line with no trailing space that boundary is the next line's start,
    // so there the last character's own box stands in for it.
    val lineEnd = getLineEnd(line)
    val edges = ranges.map { range ->
        val a = getHorizontalPosition(range.first, usePrimaryDirection = true)
        if (range.last + 1 < lineEnd || line == lineCount - 1) {
            val b = getHorizontalPosition(range.last + 1, usePrimaryDirection = true)
            minOf(a, b) to maxOf(a, b)
        } else {
            val box = getBoundingBox(range.last)
            minOf(a, box.left) to maxOf(a, box.right)
        }
    }

    val spaces = (ranges.first().first until ranges.last().last).count { text[it] == ' ' }
    val lastLineOfParagraph = line == lineCount - 1 || text.getOrNull(lineEnd - 1) == '\n'
    val measuredWidth = edges.maxOf { it.second } - edges.minOf { it.first }
    val perSpace = if (lastLineOfParagraph || spaces == 0) {
        0f
    } else {
        ((size.width - measuredWidth) / spaces).takeIf { it >= HALF_PIXEL } ?: 0f
    }
    val rtl = getParagraphDirection(start) == ResolvedTextDirection.Rtl

    var spacesBefore = 0
    return ranges.mapIndexed { index, range ->
        if (index > 0) {
            spacesBefore += (ranges[index - 1].last + 1 until range.first).count { text[it] == ' ' }
        }
        val shift = perSpace * spacesBefore * if (rtl) -1 else 1
        MushafToken(range, edges[index].first, edges[index].second, shift)
    }
}

/**
 * The band to paint behind each line [words] run over: from the left-most of those words to the
 * right-most, line top to line bottom. A verse is contiguous in the text, so nothing else lies
 * between its words on a line. Characters of [words] outside any word (the spaces between) are
 * covered by the band, not counted as words.
 */
internal fun TextLayoutResult.verseBands(words: IntRange): List<Rect> {
    if (words.isEmpty() || words.last >= layoutInput.text.length) return emptyList()
    val firstLine = getLineForOffset(words.first)
    val lastLine = getLineForOffset(words.last)
    return (firstLine..lastLine).mapNotNull { line ->
        val mine = justifiedTokens(line).filter { it.range.first >= words.first && it.range.last <= words.last }
        if (mine.isEmpty()) {
            null
        } else {
            Rect(mine.minOf { it.left }, getLineTop(line), mine.maxOf { it.right }, getLineBottom(line))
        }
    }
}

/**
 * The text offset under a touch at ([x], [y]) on the drawn page: the touch is moved back by the
 * justification of the word it lands on (or the nearest one), handed to the platform's
 * unjustified lookup, and kept inside that word.
 */
internal fun TextLayoutResult.offsetForTouch(x: Float, y: Float): Int {
    val line = getLineForVerticalPosition(y)
    val tokens = justifiedTokens(line)
    val token = tokens.firstOrNull { x >= it.left && x <= it.right }
        ?: tokens.minByOrNull { minOf(abs(x - it.left), abs(x - it.right)) }
    val measuredX = x - (token?.shift ?: 0f)
    val offset = getOffsetForPosition(androidx.compose.ui.geometry.Offset(measuredX, y))
    // On a word's outer edge the lookup answers the boundary — the space after it, which belongs
    // to no verse. The touch landed on the word, so it is the word's.
    return token?.let { offset.coerceIn(it.range) } ?: offset
}

/** Below this, the platform's positions already include the stretch. */
private const val HALF_PIXEL = 0.5f
