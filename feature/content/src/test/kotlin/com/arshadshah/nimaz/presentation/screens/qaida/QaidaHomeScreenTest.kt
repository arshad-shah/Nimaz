package com.arshadshah.nimaz.presentation.screens.qaida

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.LessonStatus
import com.arshadshah.nimaz.feature.content.R as FeatureR
import com.arshadshah.nimaz.presentation.viewmodel.content.QaidaReaderEvent
import com.arshadshah.nimaz.presentation.components.molecules.QaidaCopy
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The Qaida journey — the screen a child lands on: "Keep going" opens where they left off, the
 * course map shows every lesson with its stars, and locked lessons say what unlocks them.
 * It is also the one place the whole journey can be thrown away, so that is confirmed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2200dp")
class QaidaHomeScreenTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val h = QaidaScreenHarness(initialCourse = null)
    private val openedLessons = mutableListOf<Int>()
    private var lettersOpened = 0

    private fun setContent() {
        composeRule.setThemedContent {
            QaidaHomeScreen(
                onNavigateBack = {},
                onOpenLesson = { openedLessons += it },
                onOpenLetters = { lettersOpened++ },
                viewModel = h.viewModel,
            )
        }
    }

    private fun string(@StringRes res: Int, vararg args: Any): String = context.getString(res, *args)
    private fun title(id: Int) = string(QaidaCopy.lessonTitleRes(id)!!)

    private val threeLessons = qaidaCourse(
        lessons = listOf(
            qaidaLessonState(1, status = LessonStatus.COMPLETED, stars = 2, completedCells = 10),
            qaidaLessonState(2, status = LessonStatus.IN_PROGRESS, completedCells = 4, totalCells = 12),
            qaidaLessonState(3, status = LessonStatus.LOCKED),
        ),
        nextLessonId = 2,
    )

    @Test
    fun `the journey renders before any progress has arrived`() {
        setContent()
        composeRule.onNodeWithText(string(FeatureR.string.qaida_getting_ready)).assertExists()
    }

    @Test
    fun `keep going opens the lesson the course points at, and says how much of it is read`() {
        h.course.value = threeLessons
        setContent()

        composeRule.onNodeWithText(string(R.string.qaida_path_lesson_title, 2, title(2))).assertExists()
        composeRule.onNodeWithText(context.resources.getQuantityString(FeatureR.plurals.qaida_sounds_read, 12, 4, 12)).assertExists()
        composeRule.onNodeWithText(string(FeatureR.string.qaida_keep_going)).performClick()

        assertThat(openedLessons).containsExactly(2)
    }

    @Test
    fun `every lesson is on the map, titled in the reader's language, with its state`() {
        h.course.value = threeLessons
        setContent()

        composeRule.onNodeWithContentDescription(
            context.resources.getQuantityString(R.plurals.qaida_a11y_lesson_complete_format, 2, 1, title(1), 2)
        ).assertExists()
        composeRule.onNodeWithContentDescription(string(R.string.qaida_a11y_lesson_current_format, 2, title(2))).assertExists()
        composeRule.onNodeWithContentDescription(
            string(R.string.qaida_a11y_lesson_locked_format, 3, title(3)) + ". " + string(R.string.qaida_path_unlock_hint, 2)
        ).assertExists()
    }

    @Test
    fun `tapping a lesson on the map opens that lesson`() {
        h.course.value = threeLessons
        setContent()
        composeRule.onNodeWithContentDescription(
            context.resources.getQuantityString(R.plurals.qaida_a11y_lesson_complete_format, 2, 1, title(1), 2)
        ).performClick()

        assertThat(openedLessons).containsExactly(1)
    }

    @Test
    fun `a finished course says so and keeps going with the last lesson`() {
        h.course.value = qaidaCourse(
            lessons = listOf(
                qaidaLessonState(1, status = LessonStatus.COMPLETED, stars = 3, completedCells = 10),
                qaidaLessonState(2, status = LessonStatus.COMPLETED, stars = 3, completedCells = 10),
            ),
            nextLessonId = null,
        )
        setContent()

        composeRule.onNodeWithText(string(FeatureR.string.qaida_course_done)).assertExists()
        composeRule.onNodeWithText(string(FeatureR.string.qaida_keep_going)).performClick()
        assertThat(openedLessons).containsExactly(2)
    }

    @Test
    fun `the letter explorer is reachable from the top bar`() {
        setContent()
        composeRule.onNodeWithContentDescription(string(R.string.qaida_letter_explorer)).performClick()
        assertThat(lettersOpened).isEqualTo(1)
    }

    @Test
    fun `resetting the journey from the settings sheet is confirmed first`() {
        h.course.value = threeLessons
        setContent()

        composeRule.onNodeWithContentDescription(string(FeatureR.string.qaida_settings)).performClick()
        composeRule.onNodeWithText(string(R.string.qaida_reset_journey)).performClick()
        assertThat(h.events).doesNotContain(QaidaReaderEvent.ResetJourney)

        composeRule.onAllNodesWithText(string(R.string.reset)).filterToOne(hasClickAction()).performClick()
        assertThat(h.events).contains(QaidaReaderEvent.ResetJourney)
    }

    @Test
    fun `cancelling the reset leaves the journey alone`() {
        setContent()
        composeRule.onNodeWithContentDescription(string(FeatureR.string.qaida_settings)).performClick()
        composeRule.onNodeWithText(string(R.string.qaida_reset_journey)).performClick()
        composeRule.onNodeWithText(string(R.string.cancel)).performClick()
        assertThat(h.events).doesNotContain(QaidaReaderEvent.ResetJourney)
    }
}
