package com.arshadshah.nimaz.presentation.components.atoms

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.testing.drawToBitmap
import com.arshadshah.nimaz.testing.region
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A coloured Qaida mark has to sit exactly where the same mark sits uncoloured.
 *
 * Android draws each colour span as its own text run. A combining mark cut off from its letter
 * that way loses its attachment: the fatha drew at the letter's left edge, above where it
 * belongs, and the kasra hung below-left — on every Qaida cell and on the colour key's chips.
 *
 * Each case draws the same cell twice, coloured and uncoloured, in identical boxes, and compares
 * where ink landed. Colour is ignored: a pixel is ink if any channel is lit. The two masks must
 * agree to within anti-aliasing, and the coloured one must still carry its colour. Before the fix
 * every family failed (fatha 112 of 507 pixels moved, tanween_kasr 247 of 289, muqattaat 1298).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h2400dp-mdpi")
class HarakatMarkPlacementTest {

    @Suppress("DEPRECATION")
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    /** One cell per mark family the Qaida colours, from the shipped content (data-v11). */
    private val cells = listOf(
        "بَ" to "fatha",
        "بِ" to "kasra",
        "بُ" to "damma",
        "اً" to "tanween_fath",
        "اٍ" to "tanween_kasr",
        "اٌ" to "tanween_damm",
        "بٰ" to "standing_fatha",
        "بٖ" to "standing_kasra",
        "بٗ" to "inverted_damma",
        "اَبْ" to "sukoon",
        "نَزَّلَ" to "shadda",
        "بَا" to "madd",
        "بَوْ" to "leen",
        "الٓمٓ" to "muqattaat",
        "◌َ" to "fatha", // the colour key's chip
    )

    private val box = 200
    private val rowHeight = 150

    @Test
    fun `a coloured mark lands on the same pixels as the uncoloured mark, in every family`() {
        val bitmap = composeRule.drawToBitmap {
            Column {
                cells.forEach { (text, group) ->
                    Row {
                        Box(Modifier.size(box.dp, rowHeight.dp)) {
                            HarakatArabicText(
                                text = text, highlightGroup = group, baseColor = Color.White,
                                size = ArabicTextSize.DISPLAY, modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Box(Modifier.size(box.dp, rowHeight.dp)) {
                            HarakatArabicText(
                                text = text, highlightGroup = null, baseColor = Color.White,
                                size = ArabicTextSize.DISPLAY, modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
        val misplaced = mutableListOf<String>()
        val uncoloured = mutableListOf<String>()
        cells.forEachIndexed { row, (text, group) ->
            val coloured = bitmap.region(0, row * rowHeight, box, rowHeight)
            val plain = bitmap.region(box, row * rowHeight, box, rowHeight)
            val inkColoured = coloured.map { it.isInk() }
            val inkPlain = plain.map { it.isInk() }
            val differing = inkColoured.indices.count { inkColoured[it] != inkPlain[it] }
            val total = inkPlain.count { it }
            // A coloured edge pixel is dimmer than a white one, so anti-aliasing tips some edge
            // pixels either way (at most ~5% here); a mark pulled off its letter moved 22-100%.
            if (differing > total / 10) misplaced += "$group '$text': $differing of $total pixels moved"
            if (coloured.none { it.isTinted() }) uncoloured += "$group '$text'"
        }
        assertWithMessage("cells whose coloured mark moved off its letter").that(misplaced).isEmpty()
        assertWithMessage("cells that lost their colour").that(uncoloured).isEmpty()
    }

    private fun Int.isInk(): Boolean =
        maxOf(android.graphics.Color.red(this), android.graphics.Color.green(this), android.graphics.Color.blue(this)) > 32

    private fun Int.isTinted(): Boolean {
        val r = android.graphics.Color.red(this)
        val g = android.graphics.Color.green(this)
        val b = android.graphics.Color.blue(this)
        return maxOf(r, g, b) - minOf(r, g, b) > 60
    }
}
