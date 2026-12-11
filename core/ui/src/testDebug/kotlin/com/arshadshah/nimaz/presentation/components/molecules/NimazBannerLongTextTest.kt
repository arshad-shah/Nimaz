package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A banner says all of what it was given. Diagnostics' battery note was cut to two lines and an
 * "…" on a phone (build 3.0.160) because the banner capped its title and message at two lines
 * each. Measured with real text layout (`GraphicsMode.NATIVE`) on a small phone at 130% text —
 * the legacy shadow lays every string out on one line and would never hit the cap.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp", fontScale = 1.3f)
class NimazBannerLongTextTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val longText =
        "When battery optimization is enabled, Android may delay or skip prayer notifications " +
            "to save battery. Disabling it ensures notifications arrive on time, including the " +
            "reminder before each prayer, the Jumu'ah reminder on Fridays and the adhan itself, " +
            "even when the phone has been idle for a long time overnight."

    private fun layoutOf(text: String): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single()
    }

    private fun assertWhole(text: String) {
        val layout = layoutOf(text)
        val last = layout.lineCount - 1
        assertWithMessage("lines=${layout.lineCount}; ends at ${layout.getLineEnd(last, true)} of ${text.length}")
            .that(layout.isLineEllipsized(last)).isFalse()
        assertWithMessage("didOverflowHeight").that(layout.didOverflowHeight).isFalse()
        assertWithMessage("didOverflowWidth").that(layout.didOverflowWidth).isFalse()
        assertWithMessage("every character laid out")
            .that(layout.getLineEnd(last, visibleEnd = true)).isEqualTo(text.trimEnd().length)
    }

    @Test
    fun `a long message is shown in full`() {
        composeRule.setThemedContent {
            NimazBanner(title = "Battery optimisation", message = longText, variant = NimazBannerVariant.INFO)
        }
        assertWhole(longText)
    }

    @Test
    fun `a long title is shown in full`() {
        composeRule.setThemedContent {
            NimazBanner(title = longText, variant = NimazBannerVariant.INFO)
        }
        assertWhole(longText)
    }

    @Test
    fun `a long message beside an action and a dismiss button is shown in full`() {
        composeRule.setThemedContent {
            NimazBanner(
                title = "Battery optimisation",
                message = longText,
                variant = NimazBannerVariant.WARNING,
                actionLabel = "Fix",
                onAction = {},
                onDismiss = {},
            )
        }
        assertWhole(longText)
    }
}
