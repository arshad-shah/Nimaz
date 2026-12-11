package com.arshadshah.nimaz.presentation.screens.zakat

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import com.arshadshah.nimaz.presentation.viewmodel.tools.ZakatCalculatorUiState
import com.arshadshah.nimaz.presentation.viewmodel.tools.ZakatViewModel
import com.arshadshah.nimaz.testing.compose.edgeToEdge
import com.arshadshah.nimaz.testing.compose.sendInsets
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
 * The zakat calculator with the keyboard open — the khatam form's bug (3.0.160), checked here.
 *
 * The window no longer pans for the keyboard (`MainActivity` is `adjustResize`), so the amount
 * being typed must be lifted above the keyboard by the screen itself. The lowest amount field on
 * screen is the one a keyboard covers first.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
class ZakatCalculatorKeyboardTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val viewModel: ZakatViewModel = mockk(relaxed = true) {
        every { calculatorState } returns MutableStateFlow(ZakatCalculatorUiState())
    }

    private fun SemanticsNode.bottom() = positionInRoot.y + size.height

    @Test
    fun `the amount being typed is above the keyboard`() {
        composeRule.edgeToEdge()
        composeRule.setContent {
            MaterialTheme {
                ZakatCalculatorScreen(
                    onNavigateBack = {},
                    onNavigateToHistory = {},
                    onNavigateToSettings = {},
                    viewModel = viewModel,
                )
            }
        }
        val bars = composeRule.sendInsets()

        val fields = composeRule.onAllNodes(hasSetTextAction())
        val lowestOnScreen = fields.fetchSemanticsNodes()
            .withIndex()
            .filter { (_, node) -> node.boundsInRoot.height > 0f && node.bottom() < bars.rootHeight - bars.navigationBar }
            .maxBy { (_, node) -> node.bottom() }
            .index
        // Low enough that a 320dp keyboard would cover it if nothing made room.
        assertThat(fields[lowestOnScreen].fetchSemanticsNode().bottom())
            .isGreaterThan((bars.rootHeight - 320 * composeRule.activity.resources.displayMetrics.density))
        fields[lowestOnScreen].performClick()

        val insets = composeRule.sendInsets(imeDp = 320)

        assertThat(fields[lowestOnScreen].fetchSemanticsNode().bottom()).isAtMost(insets.imeTop.toFloat())
    }
}
