package com.arshadshah.nimaz.presentation.screens.settings

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.WorshipReminderType
import com.arshadshah.nimaz.presentation.viewmodel.settings.NotificationSettingsUiState
import com.arshadshah.nimaz.testing.FakeSettingsScreenViewModel
import com.arshadshah.nimaz.testing.compose.edgeToEdge
import com.arshadshah.nimaz.testing.compose.sendInsets
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The settings lists whose number fields open a keyboard keep the one being typed above it.
 *
 * The window no longer pans for the keyboard (`MainActivity` is `adjustResize`, the khatam form's
 * fix in 3.0.160), so each list has to make room for it itself. The field is scrolled to the
 * bottom of the list first — where a keyboard covers it — and then tapped. (Prayer settings'
 * offsets are not here: they live in a bottom sheet, a window of its own. The weekly reminders
 * have the same fix, but their list is too short at this height to put a field under a keyboard.)
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
class SettingsNumberFieldKeyboardTest(private val screen: String) {

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun screens(): List<Array<Any>> =
            listOf("appearance", "worship-reminders").map { arrayOf(it) }
    }

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val viewModel = FakeSettingsScreenViewModel().apply {
        // Reminders on, so their minute fields are editable rather than locked behind a switch.
        notificationState.value = NotificationSettingsUiState(
            worshipReminders = WorshipReminderType.entries.associate { it.key to true },
        )
    }

    @Composable
    private fun Screen() = when (screen) {
        "appearance" -> AppearanceSettingsScreen(onNavigateBack = {}, viewModel = viewModel.mock)
        else -> WorshipRemindersScreen(onNavigateBack = {}, viewModel = viewModel.mock)
    }

    @Test
    fun `the number being typed is above the keyboard`() {
        composeRule.edgeToEdge()
        composeRule.setContent { MaterialTheme { Screen() } }
        val bars = composeRule.sendInsets()
        val density = composeRule.activity.resources.displayMetrics.density

        if (screen != "appearance") {
            // The minute fields are inside each reminder's accordion: open the first.
            val collapsed = composeRule.activity.getString(R.string.cd_state_collapsed)
            composeRule.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, collapsed))
                .onFirst().performClick()
        }
        // The page's own list: the tallest scrollable one (Appearance has a horizontal row too).
        val lists = composeRule.onAllNodes(hasScrollToIndexAction())
        val list = lists[lists.fetchSemanticsNodes().withIndex().maxBy { it.value.size.height }.index]
        list.performScrollToNode(hasSetTextAction())

        // Then down to the list's bottom edge, where a keyboard would land on it.
        val field = composeRule.onAllNodes(hasSetTextAction()).onFirst()
        val listBottom = list.fetchSemanticsNode().boundsInRoot.bottom
        fun bottom() = field.fetchSemanticsNode().let { it.positionInRoot.y + it.size.height }
        val drop = bottom() - (listBottom - 8 * density)
        list.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, drop) }
        composeRule.waitForIdle()
        assertThat(bottom()).isGreaterThan(bars.rootHeight - 320 * density)
        field.performClick()

        val insets = composeRule.sendInsets(imeDp = 320)

        assertThat(bottom()).isAtMost(insets.imeTop.toFloat())
    }
}
