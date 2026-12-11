package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextLayoutResult
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadge
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A row's title never breaks inside a word to make room for its trailing badge.
 *
 * Diagnostics at 360dp and 130% text drew "Battery optimisatio / n": the "Restricted" badge took
 * its width first and the title got what was left. The title has priority now; when a title's
 * longest word and the badge cannot share a line, the badge moves under the title.
 *
 * Real text measurement (`GraphicsMode.NATIVE`): the legacy shadow lays every string out on one
 * line and would never break anything.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NimazMenuItemTrailingWrapTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private fun layoutOf(text: String): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single()
    }

    /** Every line but the last ends at a space or after a hyphen — never between two letters. */
    private fun assertBreaksOnlyBetweenWords(text: String) {
        val layout = layoutOf(text)
        val lines = (0 until layout.lineCount).map {
            text.substring(layout.getLineStart(it), layout.getLineEnd(it))
        }
        for (i in 0 until layout.lineCount - 1) {
            val end = layout.getLineEnd(i)
            val atBoundary = text[end - 1].isWhitespace() || text[end - 1] == '-' ||
                text[end].isWhitespace()
            assertWithMessage("\"$text\" broke as $lines").that(atBoundary).isTrue()
        }
    }

    private fun row(title: String, badge: String) {
        // The app's own theme (its fonts set the widths) and Diagnostics' 16dp screen gutter.
        composeRule.setContent {
            NimazTheme(themeMode = ThemeMode.LIGHT) {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    NimazMenuGroup {
                        NimazMenuItem(
                            title = title,
                            icon = Icons.Default.BatteryAlert,
                            onClick = {},
                            trailing = { NimazBadge(text = badge, tone = NimazTone.WARNING) },
                        )
                    }
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp", fontScale = 1.3f)
    fun `battery optimisation beside restricted keeps its words whole`() {
        row("Battery optimisation", "Restricted")
        assertBreaksOnlyBetweenWords("Battery optimisation")
        // The badge is still there, and inside the screen.
        val root = composeRule.onRoot().fetchSemanticsNode().size.width
        val badge = composeRule.onNodeWithText("Restricted", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        assertThat(badge.right.value * composeRule.density.density).isAtMost(root.toFloat())
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp", fontScale = 1.3f)
    fun `notification permission beside granted keeps its words whole`() {
        row("Notification permission", "Granted")
        assertBreaksOnlyBetweenWords("Notification permission")
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp", fontScale = 1.3f)
    fun `exact alarms beside not allowed keeps its words whole`() {
        row("Exact alarms", "Not allowed")
        assertBreaksOnlyBetweenWords("Exact alarms")
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp", fontScale = 1.3f)
    fun `german battery row keeps its words whole`() {
        row("Akku-Optimierung", "Uneingeschränkt")
        assertBreaksOnlyBetweenWords("Akku-Optimierung")
    }

    @Test
    @Config(qualifiers = "w411dp-h800dp")
    fun `with room the badge stays beside the title`() {
        row("Battery optimisation", "Restricted")
        val title = composeRule.onNodeWithText("Battery optimisation", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val badge = composeRule.onNodeWithText("Restricted", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        assertThat(badge.left.value).isGreaterThan(title.right.value)
        assertThat(layoutOf("Battery optimisation").lineCount).isEqualTo(1)
    }
}
