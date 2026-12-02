package com.arshadshah.nimaz.presentation.screens.settings

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.testing.FakeSettingsScreenViewModel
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
 * Diagnostics on a small phone at 130% text, with real text measurement.
 *
 * On a phone (build 3.0.160) the battery note at the bottom stopped after two lines with an "…":
 * the banner capped its title at two lines, and this screen puts the whole explanation in the
 * title. `GraphicsMode.NATIVE` because the legacy shadow lays every string out on one line and
 * would never reach the cap.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h2200dp", fontScale = 1.3f)
class NotificationDiagnosticsFullTextTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun setContent() {
        composeRule.setThemedContent {
            NotificationDiagnosticsScreen(onNavigateBack = {}, viewModel = FakeSettingsScreenViewModel().mock)
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `the battery note is shown in full`() {
        setContent()
        val text = context.getString(R.string.notification_settings_battery_explanation)

        val layouts = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.single()
        val last = layout.lineCount - 1

        assertWithMessage("lines=${layout.lineCount}; ends at ${layout.getLineEnd(last, true)} of ${text.length}")
            .that(layout.isLineEllipsized(last)).isFalse()
        assertWithMessage("didOverflowHeight").that(layout.didOverflowHeight).isFalse()
        assertWithMessage("didOverflowWidth").that(layout.didOverflowWidth).isFalse()
        assertWithMessage("every character laid out")
            .that(layout.getLineEnd(last, visibleEnd = true)).isEqualTo(text.trimEnd().length)
    }

    @Test
    fun `test all five prayers is enabled - it only looked disabled`() {
        setContent()
        composeRule
            .onNode(hasText(context.getString(R.string.notification_settings_test_all)) and hasClickAction())
            .assertIsEnabled()
    }
}
