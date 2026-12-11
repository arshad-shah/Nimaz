package com.arshadshah.nimaz.presentation.screens.khatam

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.toSize
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.screens.str
import com.arshadshah.nimaz.presentation.viewmodel.quran.KhatamFormMode
import com.arshadshah.nimaz.presentation.viewmodel.quran.KhatamFormUiState
import com.arshadshah.nimaz.presentation.viewmodel.quran.KhatamViewModel
import com.arshadshah.nimaz.testing.compose.FakeInsets
import com.arshadshah.nimaz.testing.compose.edgeToEdge
import com.arshadshah.nimaz.testing.compose.sendInsets
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The khatam form with the keyboard open (3.0.160, found on device).
 *
 * Tapping the note field used to slide the whole window up under the status bar, hide the top
 * bar, cut the form to a short strip and leave "Save changes" floating mid-screen above a white
 * gap. Two things moved the form for one keyboard: the system panned the window, and the screen
 * padded its bottom bar by the keyboard's height as well.
 *
 * The pan is the activity's half (`adjustResize`, pinned by `:app`'s `MainActivitySoftInputModeTest`).
 * This class pins the screen's half: given a keyboard, the top bar stays under the status bar,
 * Save sits on the keyboard, and the note being typed in is inside the form, not behind the bar.
 * The list used to run its full height under the Save bar, so the rows behind the bar counted as
 * "visible" — a tap on the notes header landed on the bar, and the note sat under the keyboard.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
class KhatamFormKeyboardTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val notes = "Read after Fajr, then a page before sleep"
    private val formState = MutableStateFlow(
        KhatamFormUiState(
            mode = KhatamFormMode.Edit(7),
            name = "Ramadan",
            notes = notes,
            totalAyahsRead = 110,
        ),
    )
    private val viewModel: KhatamViewModel = mockk(relaxed = true) {
        every { formState } returns this@KhatamFormKeyboardTest.formState
    }

    private val density get() = composeRule.activity.resources.displayMetrics.density
    private fun dp(value: Int) = value * density

    /** The Save bar's own margin around the button (NimazSpacing.Large). */
    private val barMargin get() = dp(16)

    @Before
    fun render() {
        composeRule.edgeToEdge()
        composeRule.setContent {
            MaterialTheme {
                KhatamFormScreen(khatamId = 7, onNavigateBack = {}, viewModel = viewModel)
            }
        }
        composeRule.sendInsets()
    }

    /** Opens the notes, taps into the note and opens a 320dp keyboard — what the owner did. */
    private fun typeInNote(): Pair<SemanticsNodeInteraction, FakeInsets> {
        composeRule.onNode(hasScrollToIndexAction())
            .performScrollToNode(hasText(str(R.string.field_notes), substring = true))
        composeRule.onNodeWithText(str(R.string.field_notes), substring = true).performClick()
        val note = composeRule.onNode(hasSetTextAction() and hasText(notes))
        note.performScrollTo().performClick()
        return note to composeRule.sendInsets(imeDp = 320)
    }

    private val SemanticsNodeInteraction.bounds: Rect get() = fetchSemanticsNode().boundsInRoot

    /** The whole node, NOT clipped to the list's viewport — `boundsInRoot` would hide a cut-off field. */
    private val SemanticsNodeInteraction.fullBounds: Rect
        get() = fetchSemanticsNode().let { Rect(it.positionInRoot, it.size.toSize()) }

    private fun title() = composeRule.onNodeWithText(str(R.string.khatam_edit_title)).bounds
    private fun save() = composeRule.onNodeWithText(str(R.string.khatam_action_save)).bounds

    @Test
    fun `the top bar stays under the status bar when the keyboard opens`() {
        val (_, insets) = typeInNote()

        assertThat(title().top).isAtLeast(insets.statusBar.toFloat())
    }

    @Test
    fun `the Save button sits directly on the keyboard`() {
        val (_, insets) = typeInNote()

        // The bar's own margin and nothing more: no navigation-bar height on top of the
        // keyboard's, and no window pan.
        assertThat(save().bottom + barMargin).isWithin(dp(1)).of(insets.imeTop.toFloat())
    }

    @Test
    fun `without the keyboard the Save button sits on the navigation bar`() {
        val insets = composeRule.sendInsets()

        assertThat(save().bottom + barMargin)
            .isWithin(dp(1)).of((insets.rootHeight - insets.navigationBar).toFloat())
    }

    @Test
    fun `the note being typed in is inside the visible form`() {
        val (note, _) = typeInNote()

        val field = note.fullBounds
        // Between the top bar and the Save bar (whose top is the bar margin above the button),
        // so neither the bar nor the keyboard covers any of it.
        assertThat(field.top).isAtLeast(title().bottom)
        assertThat(field.bottom).isAtMost(save().top - barMargin + dp(1))
    }
}
