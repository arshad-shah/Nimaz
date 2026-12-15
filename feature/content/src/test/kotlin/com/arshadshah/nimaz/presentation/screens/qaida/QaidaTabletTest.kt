package com.arshadshah.nimaz.presentation.screens.qaida

import android.content.Context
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
 * On a tablet the journey and the open lesson sit side by side: the journey on the left, the
 * lesson on the right, opening on the lesson to keep going with. Choosing a lesson on the map
 * opens it in the right pane instead of navigating away.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w1280dp-h800dp")
class QaidaTabletTest {
    @get:Rule val composeRule = createComponentComposeRule()
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val h = QaidaScreenHarness(
        initialContent = qaidaLessonContent(lessonId = 2, cells = listOf(qaidaCell(id = 21, lessonId = 2, transliteration = "ba"))),
        initialCourse = qaidaCourse(
            listOf(
                qaidaLessonState(1, status = LessonStatus.COMPLETED, stars = 2),
                qaidaLessonState(2),
            ),
            nextLessonId = 2,
        ),
    )
    private val navigated = mutableListOf<Int>()

    @Test
    fun `the journey and the lesson to keep going with are both on screen`() {
        composeRule.setThemedContent { QaidaHomeScreen({}, { navigated += it }, {}, h.viewModel) }

        // Lesson 2 is near the top of the path, so its node marks it rather than the "Keep going"
        // hero, which waits for lesson 4 (#787).
        val two = context.getString(QaidaCopy.lessonTitleRes(2)!!)
        composeRule.onNodeWithContentDescription(
            context.getString(R.string.qaida_a11y_lesson_current_format, 2, two)
        ).assertExists()
        composeRule.onNodeWithText(context.getString(FeatureR.string.qaida_line_label, 1)).assertExists()
        assertThat(h.events).contains(QaidaReaderEvent.SelectLesson(2))
        assertThat(navigated).isEmpty()
    }

    @Test
    fun `choosing another lesson opens it in the right pane, not a new screen`() {
        composeRule.setThemedContent { QaidaHomeScreen({}, { navigated += it }, {}, h.viewModel) }
        val one = context.getString(QaidaCopy.lessonTitleRes(1)!!)
        composeRule.onNodeWithContentDescription(
            context.resources.getQuantityString(R.plurals.qaida_a11y_lesson_complete_format, 2, 1, one, 2)
        ).performClick()
        composeRule.waitForIdle()

        assertThat(h.events).contains(QaidaReaderEvent.SelectLesson(1))
        assertThat(navigated).isEmpty()
    }
}
