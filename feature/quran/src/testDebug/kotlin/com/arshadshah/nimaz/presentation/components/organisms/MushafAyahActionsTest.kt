package com.arshadshah.nimaz.presentation.components.organisms

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.Ayah
import com.arshadshah.nimaz.presentation.components.molecules.AYAH_POPUP_TAG
import com.arshadshah.nimaz.presentation.components.molecules.AyahTap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onRoot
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
 * The verse popup over a Mushaf page, and the state around it.
 *
 * There is no room on a printed page for a row of buttons, so the actions arrive as a popup
 * beside the verse that was tapped: Play from here, Tafseer, Bookmark, Share, More. Bookmark has
 * to flip **on tap**, before the database answers — the real value comes back through a Flow a
 * frame or two later, and a button that waits for it feels broken. More hands the verse to the
 * host, which opens the same `AyahActionSheet` the verse list uses; Favourite, Copy, Mark read
 * and Translation live there now.
 *
 * `AyahtooltipTest` covers the popup's own layout and placement; this is the state around it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h900dp")
class MushafAyahActionsTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val played = mutableListOf<Int>()
    private val bookmarked = mutableListOf<Int>()
    private val shared = mutableListOf<Int>()
    private val tafseered = mutableListOf<Int>()
    private val more = mutableListOf<Int>()

    private fun ayah(id: Int = 18_010, isBookmarked: Boolean = false) = Ayah(
        id = id,
        surahNumber = 18,
        ayahNumber = 10,
        textArabic = "نص الآية",
        textSimple = "nass",
        juzNumber = 15,
        hizbNumber = 29,
        rubNumber = 0,
        pageNumber = 293,
        sajdaType = null,
        sajdaNumber = null,
        translation = "a translation",
        isBookmarked = isBookmarked,
    )

    private lateinit var state: MushafAyahActionsState

    private fun render() {
        composeRule.setThemedContent {
            state = rememberMushafAyahActionsState()
            Box(Modifier.fillMaxSize().dismissAyahPopupOnTouch(state)) {
                MushafAyahActions(
                    state = state,
                    onPlayClick = { played += it.id },
                    onBookmarkClick = { bookmarked += it.id },
                    onShareClick = { shared += it.id },
                    onTafseerClick = { tafseered += it.id },
                    onMoreClick = { more += it.id },
                )
            }
        }
    }

    private val tap = AyahTap(x = 200f, y = 420f, highlightBounds = Rect(20f, 400f, 390f, 440f))

    private fun show(ayah: Ayah = ayah()) {
        composeRule.runOnIdle { state.show(ayah, tap) }
    }

    @Test
    fun `with no verse selected nothing is drawn`() {
        // It sits unconditionally at the end of the renderer's Box, so it has to be inert.
        render()

        composeRule.onNodeWithContentDescription(str(R.string.ayah_action_play_from_here))
            .assertDoesNotExist()
    }

    @Test
    fun `playing from the popup plays that verse and closes it`() {
        render()
        show()

        composeRule.onNodeWithContentDescription(str(R.string.ayah_action_play_from_here)).performClick()

        assertThat(played).containsExactly(18_010)
        composeRule.onNodeWithContentDescription(str(R.string.ayah_action_play_from_here))
            .assertDoesNotExist()
    }

    @Test
    fun `bookmarking flips the button before the database answers`() {
        render()
        show(ayah(isBookmarked = false))

        composeRule.onNodeWithContentDescription(str(R.string.cd_bookmark)).assertIsOff().performClick()

        assertThat(bookmarked).containsExactly(18_010)
        composeRule.onNodeWithContentDescription(str(R.string.cd_bookmark)).assertIsOn()
    }

    @Test
    fun `reopening the popup forgets the optimistic flip`() {
        render()
        show(ayah(isBookmarked = false))
        composeRule.onNodeWithContentDescription(str(R.string.cd_bookmark)).performClick()

        show(ayah(isBookmarked = false))

        composeRule.onNodeWithContentDescription(str(R.string.cd_bookmark)).assertIsOff()
    }

    @Test
    fun `tafseer and share carry the verse that was tapped`() {
        render()
        show(ayah(id = 18_042))
        composeRule.onNodeWithContentDescription(str(R.string.cd_tafseer)).performClick()

        show(ayah(id = 18_042))
        composeRule.onNodeWithContentDescription(str(R.string.cd_share)).performClick()

        assertThat(tafseered).containsExactly(18_042)
        assertThat(shared).containsExactly(18_042)
    }

    @Test
    fun `More closes the popup and hands the verse to the host's sheet`() {
        render()
        show(ayah(id = 18_077))

        composeRule.onNodeWithContentDescription(str(R.string.more)).performClick()

        assertThat(more).containsExactly(18_077)
        composeRule.onNodeWithContentDescription(str(R.string.more)).assertDoesNotExist()
    }

    @Test
    fun `scrolling the page closes the popup`() {
        composeRule.setThemedContent {
            state = rememberMushafAyahActionsState()
            val scroll = rememberScrollState()
            DismissOnScroll(scroll, state)
            Box(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize().verticalScroll(scroll).testTag("page")) {
                    Box(Modifier.height(3000.dp))
                }
                MushafAyahActions(state, {}, {}, {}, {})
            }
        }
        show()
        composeRule.onNodeWithContentDescription(str(R.string.more)).assertExists()

        composeRule.onNodeWithTag("page").performTouchInput { swipeUp() }
        composeRule.waitForIdle()

        assertThat(state.tooltipAyah).isNull()
    }

    @Test
    fun `a touch outside the popup closes it, a touch on it does not`() {
        render()
        show()

        // Inside the pill but between buttons: its 6dp padding.
        val pill = composeRule.onNodeWithTag(AYAH_POPUP_TAG).getUnclippedBoundsInRoot()
        composeRule.onRoot().performTouchInput {
            click(Offset((pill.left + 3.dp).toPx(), (pill.top + 3.dp).toPx()))
        }
        assertThat(state.tooltipAyah).isNotNull()

        composeRule.onRoot().performTouchInput { click(Offset(5f, 5f)) }
        assertThat(state.tooltipAyah).isNull()
    }
}
