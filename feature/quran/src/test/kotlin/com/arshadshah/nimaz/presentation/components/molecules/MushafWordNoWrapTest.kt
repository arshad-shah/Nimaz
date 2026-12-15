package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.domain.model.MushafLine
import com.arshadshah.nimaz.domain.model.MushafLineType
import com.arshadshah.nimaz.domain.model.MushafWord
import com.arshadshah.nimaz.presentation.theme.IndoPakFontFamily
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.ceil

/**
 * A word of a line-accurate page never wraps inside itself (#813).
 *
 * On IndoPak 16-line page 508 the first word of 67:2, **الَّذِی**, drew as **الَّذِ** above **ی**.
 * Two separate faults could do that, and each case below pins one:
 *
 * - **The word's own measure.** Compose lays a text out at exactly `ceil(maxIntrinsicWidth)`,
 *   however much room the row offers. 67:2's word opens with `U+F61F`, a private-use glyph whose
 *   bidi class is L, so the word is a left-to-right run inside right-to-left Arabic — and on API 35
 *   the platform measures that mixed word narrower than its line breaker lays it out, at every
 *   size. The word broke before its last letter even with the whole row to itself.
 * - **The page's width budget.** The page is sized so its densest line exactly fills the width,
 *   but that measure left out each word's padding and the ۩/ع signs set beside a verse. A line
 *   carrying signs overflowed its row, and the row squeezed its last word — to nothing here, and
 *   on a line with less to spare, until it wrapped.
 *
 * What is asserted is the *drawn* height: a wrapped word is two rows tall. The text-layout
 * semantics action cannot be used — it re-lays the text out at the row's full width, where it
 * fits, and reports one line for a word drawn on two.
 *
 * API 35 with native graphics and the real IndoPak font: the defect lives in real text shaping,
 * and the reported device was API 35. Below 35 the measure and the line breaker agree.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w800dp-h1600dp-mdpi")
class MushafWordNoWrapTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    /** IndoPak 16-line page 508, line 4: 67:2's first eight words. */
    private val line67v2 = listOf(
        "\uF61Fلَّذِیْ", "خَلَقَ", "الْمَوْتَ", "وَالْحَیٰوةَ", "لِیَبْلُوَكُمْ", "اَیُّكُمْ",
        "اَحْسَنُ", "عَمَلًاؕ",
    )

    private fun ayahLine(n: Int, words: List<String>, ayahId: (Int) -> Int = { 2 }) = MushafLine(
        page = 508, lineNumber = n, type = MushafLineType.AYAH, surahId = 67,
        words = words.mapIndexed { i, text -> MushafWord(text, ayahId(i), ayahId(i), i + 1) },
    )

    /** Every text on the page — words and signs — with where it was drawn. */
    private fun drawnTexts(): List<Pair<String, Rect>> =
        composeRule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text))
            .fetchSemanticsNodes()
            .mapNotNull { node ->
                val text = node.config.getOrNull(SemanticsProperties.Text)?.joinToString("")
                text?.let { it to node.boundsInRoot }
            }

    /**
     * Every word is one row tall, and none was squeezed to nothing. Each page below closes with a
     * one-word line, [REFERENCE_WORD], which has its row to itself: the height of one row. A word
     * drawn more than half again as tall as that has wrapped onto a second row.
     */
    private fun assertEveryWordIsOneRow(texts: List<Pair<String, Rect>>) {
        val oneRow = texts.single { it.first == REFERENCE_WORD }.second.height
        assertWithMessage("one row's height").that(oneRow).isGreaterThan(0f)
        val wrapped = texts.filter { it.second.height > oneRow * 1.5f }
            .map { "${it.first} (${it.second.height}px tall, one row is ${oneRow}px)" }
        assertWithMessage("words drawn on more than one row").that(wrapped).isEmpty()
        // ۩ has no advance of its own in the IndoPak font; only a word can be squeezed.
        val squeezed = texts.filter { it.first.length > 1 && it.second.width < 1f }.map { it.first }
        assertWithMessage("words squeezed to no width").that(squeezed).isEmpty()
    }

    @Test
    fun `the first word of 67-2 lays out on one row`() {
        composeRule.setThemedContent {
            MushafLineLayout(
                lines = listOf(ayahLine(4, line67v2), ayahLine(5, listOf(REFERENCE_WORD))),
                surahMap = emptyMap(),
                arabicFontSize = 28f,
                arabicFontFamily = IndoPakFontFamily,
                onAyahClick = { _, _ -> },
            )
        }
        assertEveryWordIsOneRow(drawnTexts())
    }

    @Test
    fun `a densest line carrying both signs fits the row it was sized for`() {
        assertDenseLineFits()
    }

    @Test
    fun `a densest line carrying the reader's marks as well still fits its row`() {
        // #718 puts bookmark, favourite and note glyphs after a marked verse's end glyph, in the
        // same row, so they are part of what the page is sized to fit. An ordinary line: the end
        // glyph rides on its verse's last word and there are no ۩/ع signs, whose budgeted width
        // would otherwise give the row slack that hides the marks.
        val words = listOf(
            "تَبٰرَكَ", "الَّذِیْ", "بِیَدِهِ", "الْمُلْكُ۟", "فَهُوَ", "عَلٰی", "كُلِّ", "شَیْءٍ",
            "قَدِیْرُ۟", "الَّذِیْ", "خَلَقَ", "الْمَوْتَ۟", "وَالْحَیٰوةَ",
        )
        val verseOf = { i: Int -> if (i <= 3) 1 else if (i <= 8) 2 else 3 }
        val everyMark = AyahMarkers(isBookmarked = true, isFavourite = true, hasNote = true)
        composeRule.setThemedContent {
            Box(Modifier.width(400.dp)) {
                MushafLineLayout(
                    lines = listOf(
                        ayahLine(3, words, verseOf),
                        ayahLine(4, listOf(REFERENCE_WORD)) { 8 },
                    ),
                    surahMap = emptyMap(),
                    arabicFontSize = 28f,
                    arabicFontFamily = IndoPakFontFamily,
                    ayahMarkers = mapOf(1 to everyMark, 2 to everyMark, 3 to everyMark),
                    onAyahClick = { _, _ -> },
                )
            }
        }
        assertEveryWordIsOneRow(drawnTexts())
        assertNoWordGivenLessThanItsWidth()
        val marks = composeRule.onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription),
        ).fetchSemanticsNodes()
        assertWithMessage("marks drawn").that(marks).hasSize(9)
        assertWithMessage("marks squeezed").that(marks.map { it.boundsInRoot.width }.distinct())
            .hasSize(1)
    }

    /**
     * No word got less room than its own glyphs need. An overflowing row does not squeeze its
     * last words to nothing: it hands them a little less than their natural width, which neither
     * the no-width nor the overlap check can see.
     */
    private fun assertNoWordGivenLessThanItsWidth() {
        val squeezed = composeRule
            .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult))
            .fetchSemanticsNodes()
            .mapNotNull { node ->
                val results = mutableListOf<TextLayoutResult>()
                node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
                val natural = results.firstOrNull()?.multiParagraph?.intrinsics?.maxIntrinsicWidth
                    ?: return@mapNotNull null
                val text = node.config.getOrNull(SemanticsProperties.Text)?.joinToString("")
                "$text (${node.boundsInRoot.width}px drawn, needs ${ceil(natural)}px)"
                    .takeIf { node.boundsInRoot.width < ceil(natural) - 0.5f }
            }
        assertWithMessage("words given less than their natural width").that(squeezed).isEmpty()
    }

    private fun assertDenseLineFits() {
        val rowWidth = 400f
        // Six short verses, each closing with ۩ and ع, sized so this line exactly fills the
        // width: the signs, and each word's padding, are part of what has to fit.
        val words = listOf(
            "الرَّحْمٰنِ", "۟", "السَّعِیْرِ", "۟", "الْمَصِیْرُ", "۟", "بِالْغَیْبِ", "۟",
            "یَخْشَوْنَ", "۟", "وَاَعْتَدْنَا", "۟", "فَكَذَّبْنَا",
        )
        composeRule.setThemedContent {
            Box(Modifier.width(rowWidth.dp)) {
                MushafLineLayout(
                    lines = listOf(
                        ayahLine(3, words) { it / 2 + 1 },
                        ayahLine(4, listOf(REFERENCE_WORD)) { 8 },
                    ),
                    surahMap = emptyMap(),
                    arabicFontSize = 28f,
                    arabicFontFamily = IndoPakFontFamily,
                    divisionMarks = { MushafDivisionMarks(closesRuku = true, hasSajda = true) },
                    onAyahClick = { _, _ -> },
                )
            }
        }
        val texts = drawnTexts()
        assertEveryWordIsOneRow(texts)
        assertNoWordGivenLessThanItsWidth()
        // Nothing was pushed past the row's edge to make room.
        val placed = texts.map { it.second }
        assertWithMessage("leftmost text's left edge").that(placed.minOf { it.left }).isAtLeast(-0.5f)
        assertWithMessage("rightmost text's right edge").that(placed.maxOf { it.right })
            .isAtMost(rowWidth + 0.5f)
        // And no word was drawn over its neighbour.
        val row = placed.filter { it.top < placed.minOf { p -> p.bottom } }.sortedBy { it.left }
        row.zipWithNext().forEach { (left, right) ->
            assertWithMessage("gap between neighbouring texts").that(right.left - left.right)
                .isAtLeast(-0.5f)
        }
    }

    private companion object {
        const val REFERENCE_WORD = "وَهُوَ"
    }
}
