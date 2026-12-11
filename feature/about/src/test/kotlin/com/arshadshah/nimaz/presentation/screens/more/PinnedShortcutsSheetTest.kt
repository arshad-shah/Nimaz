package com.arshadshah.nimaz.presentation.screens.more

import androidx.compose.ui.test.assert
import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.PinnedShortcut
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Choosing what sits above the menu — and the cap, which is the whole of the design here.
 *
 * The cap is expressed by **disabling the rows you cannot add** rather than by ignoring the tap,
 * and the exception is the part that has to hold: a *pinned* row is never disabled, whatever the
 * count. Get that wrong and reaching five pins makes the one you want to remove the one row you
 * cannot touch — a dead end with no way out except clearing app data, and one that only appears
 * for people who used the feature enough to fill it.
 *
 * The sheet reports *which* shortcut was tapped; the new list — appended, never inserted, and
 * capped — is computed from what is stored by `PinnedShortcut.toggle` (see `PinnedShortcutCodecTest`),
 * inside one DataStore edit. Handing back a whole list built from the drawn snapshot let two quick
 * taps undo each other.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2200dp")
class PinnedShortcutsSheetTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val changes = mutableListOf<PinnedShortcut>()
    private var dismissals = 0

    private fun setContent(pinned: List<PinnedShortcut>) {
        composeRule.setThemedContent {
            PinnedShortcutsSheet(
                pinned = pinned,
                onToggle = { changes += it },
                onDismiss = { dismissals++ },
            )
        }
    }

    private fun string(@StringRes res: Int, vararg args: Any): String =
        context.getString(res, *args)

    private fun label(shortcut: PinnedShortcut): String = string(shortcut.labelRes())

    @Test
    fun `every pinnable destination is offered`() {
        setContent(PinnedShortcut.DEFAULTS)

        // A destination missing from this list can never be pinned, and nothing else would say
        // so — the pin row simply would not show it.
        PinnedShortcut.entries.forEach {
            composeRule.onNodeWithText(label(it)).assertExists()
        }
    }

    @Test
    fun `tapping an unpinned row asks to pin that shortcut`() {
        setContent(listOf(PinnedShortcut.TASBIH, PinnedShortcut.KHATAM))

        composeRule.onNodeWithText(label(PinnedShortcut.QIBLA)).performClick()

        assertThat(changes).containsExactly(PinnedShortcut.QIBLA)
    }

    @Test
    fun `tapping a pinned row asks to unpin that shortcut`() {
        setContent(listOf(PinnedShortcut.TASBIH, PinnedShortcut.KHATAM, PinnedShortcut.QIBLA))

        composeRule.onNodeWithText(label(PinnedShortcut.KHATAM)).performClick()

        assertThat(changes).containsExactly(PinnedShortcut.KHATAM)
    }

    /** The box in the row is display-only, so the row itself must say it is a checkbox, and which way. */
    @Test
    fun `each row is a checkbox that says whether it is pinned`() {
        setContent(listOf(PinnedShortcut.TASBIH))

        composeRule.onNode(hasText(label(PinnedShortcut.TASBIH)) and hasClickAction())
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.On))
        composeRule.onNode(hasText(label(PinnedShortcut.QIBLA)) and hasClickAction())
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Off))
    }

    @Test
    fun `at the cap an unpinned row does nothing`() {
        setContent(fullList())

        composeRule.onNodeWithText(label(PinnedShortcut.QAIDA)).performClick()

        // Disabled, not silently ignored: the header says why, and the row looks unavailable.
        assertThat(changes).isEmpty()
    }

    @Test
    fun `at the cap a pinned row still unpins`() {
        // The exception that makes the cap survivable. Without it the row you want gone is the
        // one row you cannot reach.
        setContent(fullList())

        composeRule.onNodeWithText(label(PinnedShortcut.TASBIH)).performClick()

        assertThat(changes).containsExactly(PinnedShortcut.TASBIH)
    }

    @Test
    fun `the header counts the pins against the cap`() {
        setContent(listOf(PinnedShortcut.TASBIH, PinnedShortcut.KHATAM))

        composeRule.onNodeWithText(string(R.string.more_pins_sheet_title)).assertExists()
        composeRule.onNodeWithText(string(R.string.more_pins_count, 2, PinnedShortcut.MAX_PINS))
            .assertExists()
    }

    @Test
    fun `a full row says so rather than counting`() {
        setContent(fullList())

        composeRule.onNodeWithText(string(R.string.more_pins_full, PinnedShortcut.MAX_PINS))
            .assertExists()
    }

    @Test
    fun `an empty selection says nothing is pinned`() {
        setContent(emptyList())

        composeRule.onNodeWithText(string(R.string.more_pins_empty)).assertExists()
    }

    private fun fullList(): List<PinnedShortcut> =
        PinnedShortcut.entries.take(PinnedShortcut.MAX_PINS)
}
