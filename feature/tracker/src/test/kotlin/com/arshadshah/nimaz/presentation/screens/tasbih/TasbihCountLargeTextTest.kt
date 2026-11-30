package com.arshadshah.nimaz.presentation.screens.tasbih

import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import com.arshadshah.nimaz.core.navigation.ScreenTags
import com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihCounterUiState
import com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihStatsUiState
import com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihViewModel
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * U27. The count was a fixed 72sp, scaled by the system font: at 2× a four-digit count was
 * wider than the circle it sits in and spilled out of it. It is auto-sized now.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp", fontScale = 2f)
class TasbihCountLargeTextTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `a four-digit count at twice the text size stays inside the circle`() {
        val viewModel: TasbihViewModel = mockk(relaxed = true) {
            every { counterState } returns MutableStateFlow(TasbihCounterUiState(isActive = true, count = 1000))
            every { statsState } returns MutableStateFlow(TasbihStatsUiState(isLoading = false))
            every { presetsState } returns MutableStateFlow(
                com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihPresetsUiState()
            )
        }
        composeRule.setThemedContent {
            TasbihScreen(onNavigateToHistory = {}, viewModel = viewModel)
        }

        val circle = composeRule.onNodeWithTag(ScreenTags.TasbihCounter).getUnclippedBoundsInRoot()
        val countNode = composeRule.onNodeWithTag(ScreenTags.TasbihCount, useUnmergedTree = true)
        val count = countNode.getUnclippedBoundsInRoot()
        val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        countNode.fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult]
            .action?.invoke(layouts)
        val layout = layouts.single()

        // All four digits on one line, none of them cut off by the width they were given...
        assertThat(layout.lineCount).isEqualTo(1)
        assertThat(layout.didOverflowWidth).isFalse()
        // ...and that width is inside the circle.
        assertThat(count.left.value).isAtLeast(circle.left.value)
        assertThat(count.right.value).isAtMost(circle.right.value)
    }
}
