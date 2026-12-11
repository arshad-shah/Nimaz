package com.arshadshah.nimaz.presentation.components.atoms

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.testing.brightness
import com.arshadshah.nimaz.testing.drawToBitmap
import com.arshadshah.nimaz.testing.region
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Qaida's harakat highlighting — the component that colours a vowel mark differently from the
 * letter it sits on.
 *
 * That is the entire teaching device of the Qaida: a learner is shown the *same* letter with a
 * fatha, a kasra and a damma, and the mark is what changes. The group name arrives as free text
 * from the shipped content; `QaidaMarks` maps it to the mark taught and only that mark is
 * coloured. A group that stopped matching leaves the mark drawn in the letter's own colour — the
 * lesson still renders, and the thing it is teaching becomes invisible.
 *
 * `playing` outranks all of it, because a cell being recited is inverted onto the accent and the
 * mark has to stay legible against it.
 *
 * The colouring is a `SpanStyle` inside an `AnnotatedString`, which the semantics tree flattens to
 * plain text — so the assertions are on pixels.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-mdpi")
class HarakatColouringTest {

    @Suppress("DEPRECATION")
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    /** A bāʾ carrying a fatha — one letter, one mark. */
    private val syllable = "بَ"

    @Test
    fun `a kasra group and a fatha group colour the mark differently`() {
        // Two arms of the `when`, drawn side by side so the difference is the group name and
        // nothing else. Collapsing them into one colour removes the distinction the lesson makes.
        val bitmap = composeRule.drawToBitmap {
            Row {
                Box(Modifier.size(120.dp)) {
                    HarakatArabicText(
                        text = "بِ",
                        highlightGroup = "Kasra",
                        baseColor = Color.White,
                    )
                }
                Box(Modifier.size(120.dp)) {
                    HarakatArabicText(
                        text = syllable,
                        highlightGroup = "fatha",
                        baseColor = Color.White,
                    )
                }
            }
        }

        val kasra = bitmap.region(0, 0, 120, 120).brightness()
        val fatha = bitmap.region(120, 0, 120, 120).brightness()

        assertThat(kasra).isNotEqualTo(fatha)
    }

    @Test
    fun `fatha is red, kasra is blue and damma is green - three marks, three colours`() {
        // The owner's rule for children: one colour, one meaning. Fatha (a) red, kasra (i) blue,
        // damma (u) green. Damma used to share fatha's colour, so the two vowels a lesson exists
        // to tell apart looked the same.
        val bitmap = composeRule.drawToBitmap {
            Row {
                listOf("بَ" to "fatha", "بِ" to "kasra", "بُ" to "damma").forEach { (text, group) ->
                    Box(Modifier.size(120.dp)) {
                        HarakatArabicText(text = text, highlightGroup = group, baseColor = Color.White)
                    }
                }
            }
        }

        val fatha = bitmap.region(0, 0, 120, 120)
        val kasra = bitmap.region(120, 0, 120, 120)
        val damma = bitmap.region(240, 0, 120, 120)

        assertThat(fatha.tinted(Channel.RED)).isGreaterThan(0)
        assertThat(kasra.tinted(Channel.BLUE)).isGreaterThan(0)
        assertThat(damma.tinted(Channel.GREEN)).isGreaterThan(0)
        // ...and none of them borrows another's colour.
        assertThat(fatha.tinted(Channel.GREEN) + fatha.tinted(Channel.BLUE)).isEqualTo(0)
        assertThat(damma.tinted(Channel.RED) + damma.tinted(Channel.BLUE)).isEqualTo(0)
    }

    @Test
    fun `lesson 5 tanween groups colour their marks in the vowel's colour`() {
        // Lesson 5 ships `tanween_fath`, `tanween_kasr` and `tanween_damm`. None of them contains
        // "fatha", "kasra" or "damma", so every tanween in the lesson used to draw uncoloured.
        val bitmap = composeRule.drawToBitmap {
            Row {
                listOf("بً" to "tanween_fath", "بٍ" to "tanween_kasr", "بٌ" to "tanween_damm").forEach { (text, group) ->
                    Box(Modifier.size(120.dp)) {
                        HarakatArabicText(text = text, highlightGroup = group, baseColor = Color.White)
                    }
                }
            }
        }

        assertThat(bitmap.region(0, 0, 120, 120).tinted(Channel.RED)).isGreaterThan(0)
        assertThat(bitmap.region(120, 0, 120, 120).tinted(Channel.BLUE)).isGreaterThan(0)
        assertThat(bitmap.region(240, 0, 120, 120).tinted(Channel.GREEN)).isGreaterThan(0)
    }

    @Test
    fun `a group the lessons do not teach leaves every mark in the letter's colour`() {
        // Lesson 17 ships `word`; lessons 1, 2, 6 and 9 ship no group. Nothing is being taught
        // there, so nothing is coloured.
        val bitmap = composeRule.drawToBitmap {
            Row {
                Box(Modifier.size(120.dp)) {
                    HarakatArabicText(text = syllable, highlightGroup = "word", baseColor = Color.White)
                }
                Box(Modifier.size(120.dp)) {
                    HarakatArabicText(text = syllable, highlightGroup = null, baseColor = Color.White)
                }
            }
        }

        Channel.entries.forEach { channel ->
            assertThat(bitmap.region(0, 0, 120, 120).tinted(channel)).isEqualTo(0)
            assertThat(bitmap.region(120, 0, 120, 120).tinted(channel)).isEqualTo(0)
        }
    }

    @Test
    fun `matching a group ignores case and matches inside a longer name`() {
        // `contains(..., ignoreCase = true)` — the group names come from the shipped content, not
        // from an enum, so "Lesson 4 — Kasrah" has to match as readily as "kasra". The cell is a kasra, because
        // only the mark the group names is coloured.
        val bitmap = composeRule.drawToBitmap {
            Row {
                Box(Modifier.size(120.dp)) {
                    HarakatArabicText(
                        text = "بِ",
                        highlightGroup = "Lesson 4 - KASRA marks",
                        baseColor = Color.White,
                    )
                }
                Box(Modifier.size(120.dp)) {
                    HarakatArabicText(
                        text = "بِ",
                        highlightGroup = null,
                        baseColor = Color.White,
                    )
                }
            }
        }

        val matched = bitmap.region(0, 0, 120, 120).brightness()
        val unmatched = bitmap.region(120, 0, 120, 120).brightness()

        assertThat(matched).isNotEqualTo(unmatched)
    }

    @Test
    fun `a cell being recited paints both the letter and the mark in the playing ink`() {
        // `playing` outranks the group entirely — a cell inverted onto the accent must not keep a
        // mark coloured for the white background it is no longer on.
        val bitmap = composeRule.drawToBitmap {
            Row {
                Box(Modifier.size(120.dp)) {
                    HarakatArabicText(
                        text = syllable,
                        highlightGroup = "kasra",
                        baseColor = Color.White,
                        playing = true,
                        playingColor = Color.Red,
                        size = ArabicTextSize.LARGE,
                    )
                }
                Box(Modifier.size(120.dp)) {
                    HarakatArabicText(
                        text = syllable,
                        highlightGroup = "kasra",
                        baseColor = Color.White,
                        playing = false,
                        playingColor = Color.Red,
                        size = ArabicTextSize.LARGE,
                    )
                }
            }
        }

        val playing = bitmap.region(0, 0, 120, 120).brightness()
        val idle = bitmap.region(120, 0, 120, 120).brightness()

        assertThat(playing).isNotEqualTo(idle)
    }

    private enum class Channel { RED, GREEN, BLUE }

    /** Pixels where [channel] clearly outweighs the other two: ink of that colour, not grey. */
    private fun IntArray.tinted(channel: Channel): Int = count { pixel ->
        val r = android.graphics.Color.red(pixel)
        val g = android.graphics.Color.green(pixel)
        val b = android.graphics.Color.blue(pixel)
        when (channel) {
            Channel.RED -> r > 90 && r > g + 50 && r > b + 50
            Channel.GREEN -> g > 90 && g > r + 50 && g > b + 30
            Channel.BLUE -> b > 90 && b > r + 50 && b > g + 30
        }
    }
}
