package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.screens.str
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The verse popup: five 48dp actions in the improved pill, no title, and placed beside the verse
 * rather than over it.
 *
 * It was eight 40dp buttons — under the 48dp target, and too wide at 48dp for a 360dp phone — on
 * a white card in a dark reader, anchored to the tapped *line* so it covered the rest of a long
 * verse. The placement arithmetic is `AyahPopupPlacementTest`; this asserts that the rendered
 * popup actually lands where that arithmetic says, at 411dp and at 360dp.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h800dp-mdpi")
class AyahtooltipTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val names = listOf(
        R.string.ayah_action_play_from_here,
        R.string.cd_tafseer,
        R.string.cd_bookmark,
        R.string.cd_share,
        R.string.more,
    )

    private lateinit var density: Density

    private fun render(
        anchor: AyahTap = AyahTap(200f, 420f, Rect(20f, 400f, 390f, 440f)),
        isBookmarked: Boolean = false,
        onMore: () -> Unit = {},
    ) {
        composeRule.setThemedContent {
            density = LocalDensity.current
            Box(Modifier.fillMaxSize()) {
                AyahTooltip(
                    anchor = anchor,
                    isBookmarked = isBookmarked,
                    onMoreClick = onMore,
                )
            }
        }
    }

    @Test
    fun `five actions in order, each 48dp, and no header text`() {
        render()

        names.forEach { res ->
            composeRule.onNodeWithContentDescription(str(res))
                .assertWidthIsEqualTo(48.dp)
                .assertHeightIsEqualTo(48.dp)
        }
        val lefts = names.map {
            composeRule.onNodeWithContentDescription(str(it)).getUnclippedBoundsInRoot().left
        }
        assertThat(lefts).isInStrictOrder()
        // No title: nothing on screen is text — no surah, no verse number, no page.
        composeRule.onAllNodes(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.Text),
            useUnmergedTree = true,
        ).assertCountEquals(0)
    }

    @Test
    fun `bookmark is a toggle that reads on when the verse is bookmarked`() {
        render(isBookmarked = true)
        composeRule.onNodeWithContentDescription(str(R.string.cd_bookmark)).assertIsOn()
    }

    @Test
    fun `bookmark reads off when the verse is not bookmarked`() {
        render(isBookmarked = false)
        composeRule.onNodeWithContentDescription(str(R.string.cd_bookmark)).assertIsOff()
    }

    @Test
    fun `More asks for the full sheet`() {
        var more = 0
        render(onMore = { more++ })

        composeRule.onNodeWithContentDescription(str(R.string.more)).performClick()

        assertThat(more).isEqualTo(1)
    }

    @Test
    fun `at 411dp the rendered popup sits where popupPlacement says - above the verse`() {
        val anchor = AyahTap(300f, 420f, Rect(20f, 400f, 390f, 440f))
        render(anchor = anchor)

        assertRenderedAt(anchor, container = Size(411f, 800f), expectedSide = PopupSide.ABOVE)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-mdpi")
    fun `at 360dp, against the right edge, with no room above, it goes below and stays on screen`() {
        val anchor = AyahTap(350f, 40f, Rect(10f, 20f, 355f, 70f))
        render(anchor = anchor)

        assertRenderedAt(anchor, container = Size(360f, 640f), expectedSide = PopupSide.BELOW)
        val pill = composeRule.onNodeWithTag(AYAH_POPUP_TAG).getUnclippedBoundsInRoot()
        assertThat(pill.right.value).isAtMost(360f - 8f)
        assertThat(pill.top.value).isAtLeast(70f)
    }

    /** mdpi: one dp is one pixel, so the semantics bounds and the placement share a unit. */
    private fun assertRenderedAt(anchor: AyahTap, container: Size, expectedSide: PopupSide) {
        val pill = composeRule.onNodeWithTag(AYAH_POPUP_TAG).getUnclippedBoundsInRoot()
        val expected = popupPlacement(
            highlightBounds = anchor.highlightBounds,
            tapX = anchor.x,
            popupSize = Size(pill.width.value, pill.height.value),
            containerSize = container,
        )
        assertThat(expected.side).isEqualTo(expectedSide)
        assertThat(pill.left.value).isWithin(1f).of(expected.x)
        assertThat(pill.top.value).isWithin(1f).of(expected.y)
        // Never over the verse.
        val overlaps = pill.bottom.value > anchor.highlightBounds.top &&
            pill.top.value < anchor.highlightBounds.bottom
        assertThat(overlaps).isFalse()
    }
}
