package com.arshadshah.nimaz.presentation.components.molecules

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.domain.model.Ayah
import com.arshadshah.nimaz.presentation.theme.AmiriFontFamily
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/**
 * The Uthmani page's verse highlight covers exactly the verse's words, on the real page text.
 *
 * Owner's report on 3.0.159: on page 1 with verse 7 selected, "غَيْرِ" — the last word of the
 * verse's first line, at the line's left end — was left out of the band, and a strip was painted
 * below the last line where the rukūʿ sign had wrapped.
 *
 * The oracle is dev's highlight: a background span on each of the verse's words, which the
 * platform paints while it draws the text, so it lands wherever the justified text really is.
 * The page under test paints its highlight behind the text instead (no relayout per verse), and
 * must cover every pixel column the oracle covers on each line, and nothing outside the oracle's
 * first-to-last word on that line.
 *
 * Real text measurement (native graphics); the text and line breaks are the shipped page's.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w840dp-h2400dp-xhdpi")
class MushafContinuousHighlightTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val mark = Color(0xFFFF0000)

    /** A few px either side: the band's own padding and the oracle's antialiased edges. */
    private val tolerancePx = 8

    private class Rendered(val page: Bitmap, val oracle: Bitmap, val layout: TextLayoutResult)

    private fun render(ayahs: List<Ayah>, ayahId: Int, playing: Boolean): Rendered =
        render(ayahs, playing) { ayahId }

    /**
     * Draws the page and, beside it, the oracle: the same laid-out text with a background on each
     * of the verse's words. [choose] picks the verse once the page has been laid out.
     */
    private fun render(
        ayahs: List<Ayah>,
        playing: Boolean,
        onAyahClick: (Ayah, AyahTap) -> Unit = { _, _ -> },
        choose: (TextLayoutResult) -> Int,
    ): Rendered {
        var layout by mutableStateOf<TextLayoutResult?>(null)
        var chosen by mutableStateOf<Int?>(null)
        var view: android.view.View? = null
        composeRule.setThemedContent {
            view = LocalView.current
            Row(Modifier.background(Color.White)) {
                MushafContinuousText(
                    ayahs = ayahs,
                    onAyahClick = onAyahClick,
                    modifier = Modifier.testTag("page").width(PAGE_WIDTH).background(Color.White),
                    highlightedAyahId = if (playing) chosen else null,
                    selectedAyahId = if (playing) null else chosen,
                    arabicFontSize = 28f,
                    arabicFontFamily = AmiriFontFamily,
                    showRuledLines = false,
                    highlightColor = mark,
                    selectedColor = mark,
                    textColor = Color.Transparent,
                    onTextLayout = { layout = it },
                )
                val measured = layout
                val ayahId = chosen
                if (measured != null && ayahId != null) {
                    val input = measured.layoutInput
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        BasicText(
                            text = withWordBackgrounds(input.text, ayahId),
                            style = input.style.copy(color = Color.Transparent),
                            modifier = Modifier
                                .testTag("oracle")
                                .background(Color.White)
                                .width(with(LocalDensity.current) { measured.size.width.toDp() }),
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { chosen = choose(layout!!) }
        composeRule.waitForIdle()
        val root = view!!
        val whole = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(android.graphics.Canvas(whole))
        fun crop(tag: String): Bitmap {
            val b = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
            check(b.bottom <= whole.height) { "$tag is taller than the window: $b" }
            return Bitmap.createBitmap(whole, b.left.toInt(), b.top.toInt(), b.width.toInt(), b.height.toInt())
        }
        return Rendered(page = crop("page"), oracle = crop("oracle"), layout = layout!!)
    }

    /** Dev's mapping: a background on every word of the verse (its end marker included). */
    private fun withWordBackgrounds(text: AnnotatedString, ayahId: Int): AnnotatedString {
        val builder = AnnotatedString.Builder(text)
        for (word in verseWords(text, ayahId)) {
            builder.addStyle(SpanStyle(background = mark), word.first, word.last + 1)
        }
        return builder.toAnnotatedString()
    }

    /** The verse's space-separated tokens, without the division signs set beside it. */
    private fun verseWords(text: AnnotatedString, ayahId: Int): List<IntRange> {
        val range = text.getStringAnnotations("AYAH", 0, text.length)
            .single { it.item == ayahId.toString() }
        val words = ArrayList<IntRange>()
        var start = -1
        for (i in range.start..range.end) {
            val isSpace = i == range.end || text[i] == ' '
            if (!isSpace && start < 0) start = i
            if (isSpace && start >= 0) {
                val token = text.substring(start, i)
                if (token !in DIVISION_SIGNS) words += start until i
                start = -1
            }
        }
        return words
    }

    private fun isMark(pixel: Int): Boolean {
        val m = mark.toArgb()
        return abs(android.graphics.Color.red(pixel) - android.graphics.Color.red(m)) <= 40 &&
            android.graphics.Color.green(pixel) <= 60 && android.graphics.Color.blue(pixel) <= 60
    }

    /** The marked pixel columns of each printed line. */
    private fun columnsByLine(bitmap: Bitmap, layout: TextLayoutResult): List<Set<Int>> =
        (0 until layout.lineCount).map { line ->
            val top = layout.getLineTop(line).toInt().coerceAtLeast(0)
            val bottom = layout.getLineBottom(line).toInt().coerceAtMost(bitmap.height)
            buildSet {
                for (x in 0 until bitmap.width) {
                    for (y in top until bottom) if (isMark(bitmap.getPixel(x, y))) { add(x); break }
                }
            }
        }

    private fun assertCoversExactlyTheVerse(rendered: Rendered, what: String) {
        val page = columnsByLine(rendered.page, rendered.layout)
        val oracle = columnsByLine(rendered.oracle, rendered.layout)
        assertWithMessage("$what: the oracle marks something").that(oracle.flatten()).isNotEmpty()
        for (line in oracle.indices) {
            val expected = oracle[line]
            val actual = page[line]
            if (expected.isEmpty()) {
                // (b) No band on a line the verse has no word on — the stray strip.
                assertWithMessage("$what: line $line holds none of the verse's words, but is highlighted at x=${actual.minOrNull()}..${actual.maxOrNull()}")
                    .that(actual).isEmpty()
                continue
            }
            // (a) Every word of the verse on this line lies inside the highlight.
            val uncovered = expected.filter { x -> (x - 1..x + 1).none { it in actual } }
            assertWithMessage("$what: line $line, verse words at x=${expected.min()}..${expected.max()} but the highlight spans x=${actual.minOrNull()}..${actual.maxOrNull()}; ${uncovered.size} word columns uncovered (from x=${uncovered.minOrNull()})")
                .that(uncovered).isEmpty()
            // (b) And nothing outside the verse's first-to-last word on the line.
            val stray = actual.filter { it < expected.min() - tolerancePx || it > expected.max() + tolerancePx }
            assertWithMessage("$what: line $line highlights x=${stray.minOrNull()}..${stray.maxOrNull()}, outside the verse's words at x=${expected.min()}..${expected.max()}")
                .that(stray).isEmpty()
        }
    }

    @Test
    fun `page 1, verse 7 selected - every word is inside the band and nothing else is`() {
        assertCoversExactlyTheVerse(render(uthmaniPage1, ayahId = 7, playing = false), "page 1 verse 7 selected")
    }

    @Test
    fun `page 1, verse 7 playing - every word is inside the band and nothing else is`() {
        assertCoversExactlyTheVerse(render(uthmaniPage1, ayahId = 7, playing = true), "page 1 verse 7 playing")
    }

    @Test
    fun `page 50, a verse over three lines - every word is inside the band and nothing else is`() {
        // 3:7, the longest verse on the page, runs over at least three printed lines.
        val rendered = render(uthmaniPage50, ayahId = LONG_VERSE_PAGE_50, playing = false)
        val lines = columnsByLine(rendered.oracle, rendered.layout).count { it.isNotEmpty() }
        assertThat(lines).isAtLeast(3)
        assertCoversExactlyTheVerse(rendered, "page 50 verse $LONG_VERSE_PAGE_50 selected")
    }

    @Test
    fun `a line holding a single word of the verse - that word is covered and nothing else is`() {
        // Chosen from the real page as laid out: the first verse with exactly one of its words on
        // some line (at 411dp, the opening word a verse leaves at the end of the previous line).
        var picked = -1
        val rendered = render(uthmaniPage50, playing = false) { layout ->
            val text = layout.layoutInput.text
            uthmaniPage50.first { ayah ->
                verseWords(text, ayah.id).groupBy { layout.getLineForOffset(it.first) }.values.any { it.size == 1 }
            }.id.also { picked = it }
        }
        assertCoversExactlyTheVerse(rendered, "page 50 verse $picked (a one-word line) selected")
    }

    @Test
    fun `a tap on a justified line selects the verse drawn under the finger`() {
        // On the line where verse 7 starts, its words are the left part and verse 6's the right.
        // The platform's unjustified lookup puts verse 7 further right than it is drawn, so a
        // tap on verse 6's first word there used to select verse 7.
        val tapped = ArrayList<Int>()
        val rendered = render(uthmaniPage1, playing = false, onAyahClick = { ayah, _ -> tapped += ayah.id }) { 7 }
        val oracle = columnsByLine(rendered.oracle, rendered.layout)
        val line = oracle.indexOfFirst { it.isNotEmpty() }
        val y = (rendered.layout.getLineTop(line) + rendered.layout.getLineBottom(line)) / 2f
        val verse7Right = oracle[line].max()
        assertWithMessage("verse 7 starts mid-line").that(verse7Right).isLessThan(rendered.page.width - 100)

        // Verse 6's end marker ﴿٦﴾ is the first ink right of verse 7 on that line (the text is
        // transparent here, the marker keeps its gold and teal): tap just inside its left edge.
        val top = rendered.layout.getLineTop(line).toInt()
        val bottom = rendered.layout.getLineBottom(line).toInt()
        val markerLeft = (verse7Right + 1 until rendered.oracle.width).first { x ->
            (top until bottom).any { yy ->
                val p = rendered.oracle.getPixel(x, yy)
                // Gold or teal: green and blue well apart, which white, grey and the red
                // band's pink antialiasing never are.
                abs(android.graphics.Color.green(p) - android.graphics.Color.blue(p)) > 40
            }
        }
        val inVerse6 = markerLeft + 6f
        composeRule.onNodeWithTag("page").performTouchInput { click(Offset(inVerse6, y)) }
        composeRule.onNodeWithTag("page").performTouchInput { click(Offset(oracle[line].min() + 10f, y)) }
        composeRule.waitForIdle()

        assertThat(tapped).containsExactly(6, 7).inOrder()
    }

    private companion object {
        val DIVISION_SIGNS = setOf("۞", "۩", "ع")
        /** A 411dp phone's page. */
        val PAGE_WIDTH = 411.dp
        const val LONG_VERSE_PAGE_50 = 300
    }
}
