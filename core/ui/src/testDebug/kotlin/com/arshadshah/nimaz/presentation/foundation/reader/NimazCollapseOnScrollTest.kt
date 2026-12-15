package com.arshadshah.nimaz.presentation.foundation.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The state that folds a bar while the content under it scrolls on, and unfolds it on the way
 * back — with a threshold, so a resting finger's jitter does not flicker it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
class NimazCollapseOnScrollTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private fun state(collapsed: Boolean = false) = NimazCollapseOnScrollState(collapsed, thresholdPx = 30f)

    @Test
    fun `reading on past the threshold folds, scrolling back unfolds`() {
        val state = state()

        state.onScrolled(-10f)
        assertThat(state.collapsed).isFalse()
        state.onScrolled(-25f)
        assertThat(state.collapsed).isTrue()

        state.onScrolled(40f)
        assertThat(state.collapsed).isFalse()
    }

    @Test
    fun `a change of direction starts the count again`() {
        val state = state()

        state.onScrolled(-20f)
        state.onScrolled(15f)
        state.onScrolled(-20f)

        assertThat(state.collapsed).isFalse()
        state.onScrolled(0f)
        assertThat(state.collapsed).isFalse()
    }

    @Test
    fun `expand, collapse and toggle set it directly`() {
        val state = state(collapsed = true)

        state.toggle()
        assertThat(state.collapsed).isFalse()
        state.toggle()
        assertThat(state.collapsed).isTrue()
        state.expand()
        assertThat(state.collapsed).isFalse()
        state.collapse()
        assertThat(state.collapsed).isTrue()
    }

    @Test
    fun `the connection reports what the content consumed`() {
        val state = state()

        state.nestedScrollConnection.onPostScroll(Offset(0f, -50f), Offset.Zero, NestedScrollSource.UserInput)

        assertThat(state.collapsed).isTrue()
    }

    @Test
    fun `a real list scrolling folds and unfolds the bar`() {
        lateinit var state: NimazCollapseOnScrollState
        composeRule.setThemedContent {
            state = rememberNimazCollapseOnScroll()
            LazyColumn(
                Modifier
                    .fillMaxSize()
                    .nestedScroll(state.nestedScrollConnection)
                    .testTag("list"),
            ) {
                items(100) { Text("Row $it", Modifier.height(48.dp)) }
            }
        }

        composeRule.onNodeWithTag("list").performTouchInput { swipeUp() }
        composeRule.waitForIdle()
        assertThat(state.collapsed).isTrue()

        composeRule.onNodeWithTag("list").performTouchInput { swipeDown() }
        composeRule.waitForIdle()
        assertThat(state.collapsed).isFalse()
    }

    @Test
    fun `an unused tap is reported, a tap something else took is not`() {
        var taps = 0
        var buttonTaps = 0
        composeRule.setThemedContent {
            Box(
                Modifier
                    .fillMaxSize()
                    .testTag("page")
                    .onUnconsumedTap { taps++ },
            ) {
                Column {
                    Text("Verse", Modifier.clickable { buttonTaps++ })
                }
            }
        }

        composeRule.onNodeWithTag("page").performTouchInput {
            down(Offset(width / 2f, height - 10f))
            up()
        }
        composeRule.waitForIdle()
        assertThat(taps).isEqualTo(1)

        composeRule.onNodeWithText("Verse").performClick()
        composeRule.waitForIdle()
        assertThat(buttonTaps).isEqualTo(1)
        assertThat(taps).isEqualTo(1)

        composeRule.onNodeWithTag("page").performTouchInput { swipeUp() }
        assertThat(taps).isEqualTo(1)
    }
}
