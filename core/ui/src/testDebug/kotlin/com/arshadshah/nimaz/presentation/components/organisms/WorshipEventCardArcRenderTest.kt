package com.arshadshah.nimaz.presentation.components.organisms

import android.graphics.Bitmap
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.domain.model.WorshipReminderType
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours

/**
 * #806: the worship card's progress arc, asserted on pixels.
 *
 * The arc was a `drawBehind` on the modifier handed to the card, at a hard-coded offset from the
 * card's top-left. That draws *beneath* the card's own opaque container, and in RTL — where the
 * icon well sits at the other end — it would have ringed nothing.
 *
 * Two identical cards are drawn one above the other, the second with a `windowStart` (so an arc)
 * and the first without. mdpi, so one dp is one pixel. The arc is whatever differs between them;
 * it must differ around the icon well, at the start edge in either direction, and nowhere at the
 * opposite end.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-mdpi")
class WorshipEventCardArcRenderTest {

    @Suppress("DEPRECATION")
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val width = 360
    private val slot = 200
    private val region = 64

    private fun draw(direction: LayoutDirection): Bitmap {
        val now = Clock.System.now()
        val base = WorshipCardUi(
            type = WorshipReminderType.WITR,
            name = "Witr",
            arabic = "وِتْر",
            body = "Close the night with Witr.",
            eventAt = now + 1.hours,
        )
        composeRule.setContent {
            NimazTheme(themeMode = ThemeMode.LIGHT) {
                CompositionLocalProvider(LocalLayoutDirection provides direction) {
                    Column(Modifier.width(width.dp)) {
                        Box(Modifier.fillMaxWidth().height(slot.dp)) {
                            WorshipEventCard(card = base)
                        }
                        Box(Modifier.fillMaxWidth().height(slot.dp)) {
                            WorshipEventCard(card = base.copy(windowStart = now - 1.hours))
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val root = composeRule.activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
        return Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888).also {
            root.draw(android.graphics.Canvas(it))
        }
    }

    /** Pixels in the [x0, x0 + region) × [0, region) square that differ between the two cards. */
    private fun Bitmap.arcPixels(x0: Int): Int {
        var n = 0
        for (x in x0 until x0 + region) for (y in 0 until region) {
            if (getPixel(x, y) != getPixel(x, y + slot)) n++
        }
        return n
    }

    private fun assertArcAtStart(direction: LayoutDirection) {
        val bitmap = draw(direction)
        val left = bitmap.arcPixels(0)
        val right = bitmap.arcPixels(width - region)
        val (start, end) = if (direction == LayoutDirection.Ltr) left to right else right to left
        assertWithMessage("arc pixels around the icon well ($direction)").that(start).isGreaterThan(40)
        assertWithMessage("arc pixels at the far end ($direction)").that(end).isEqualTo(0)
    }

    @Test
    fun `the arc rings the icon well left to right`() = assertArcAtStart(LayoutDirection.Ltr)

    @Test
    fun `the arc rings the icon well right to left`() = assertArcAtStart(LayoutDirection.Rtl)
}
