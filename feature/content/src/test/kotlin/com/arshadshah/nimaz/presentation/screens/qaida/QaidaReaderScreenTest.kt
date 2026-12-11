package com.arshadshah.nimaz.presentation.screens.qaida

import android.content.Context
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.core.ui.R as CoreR
import com.arshadshah.nimaz.domain.model.LessonStatus
import com.arshadshah.nimaz.domain.usecase.QaidaLessonReview
import com.arshadshah.nimaz.feature.content.R
import com.arshadshah.nimaz.presentation.viewmodel.content.QaidaCelebration
import com.arshadshah.nimaz.presentation.viewmodel.content.QaidaDownloadState
import com.arshadshah.nimaz.presentation.viewmodel.content.QaidaReaderEvent
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A lesson, laid out in lines like the printed page, and everything a cell opens. The flow has
 * to work fully without recordings (none exist yet): no speaker, no "play line", and "I read it"
 * counts the cell.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2200dp")
class QaidaReaderScreenTest {
    @get:Rule val composeRule = createComponentComposeRule()
    private val context: Context = ApplicationProvider.getApplicationContext()

    private val ba = qaidaCell(id = 1, textArabic = "بَ", transliteration = "ba", highlightGroup = "fatha", letterId = 2)
    private val bi = qaidaCell(id = 2, textArabic = "بِ", transliteration = "bi", highlightGroup = "kasra", letterId = 2)
    private val h = QaidaScreenHarness(
        initialContent = qaidaLessonContent(lessonId = 4, cells = listOf(ba, bi), instructionEnglish = null),
        initialCourse = qaidaCourse(listOf(qaidaLessonState(1, status = LessonStatus.COMPLETED, stars = 2), qaidaLessonState(4), qaidaLessonState(5, status = LessonStatus.LOCKED))),
    )
    private var backs = 0
    private val opened = mutableListOf<Int>()

    private fun text(id: Int, vararg args: Any) = composeRule.onNodeWithText(context.getString(id, *args))
    private fun show(lessonId: Int = 4) = composeRule.setThemedContent {
        QaidaReaderScreen(lessonId, { backs++ }, h.viewModel, onOpenLesson = { opened += it })
    }

    @Test fun `opens the requested lesson, titled in the reader's language, laid out in lines`() {
        show()
        assertThat(h.events).contains(QaidaReaderEvent.SelectLesson(4))
        text(R.string.qaida_lesson_row, 4, context.getString(R.string.qaida_lesson_title_4)).assertExists()
        text(R.string.qaida_line_label, 1).assertExists()
        composeRule.onNodeWithText("ba").assertExists()
        composeRule.onNodeWithText("bi").assertExists()
        composeRule.onNodeWithText(context.resources.getQuantityString(R.plurals.qaida_sounds_read, 2, 0, 2)).assertExists()
    }

    @Test fun `a lesson this build has no translation for falls back to the data's English`() {
        h.content.value = qaidaLessonContent(lessonId = 99, titleEnglish = "A New Lesson", cells = listOf(ba.copy(lessonId = 99)))
        h.selected.value = 99
        show(99)
        text(R.string.qaida_lesson_row, 99, "A New Lesson").assertExists()
    }

    @Test fun `the colour key shows one chip per taught mark`() {
        show()
        composeRule.onNodeWithContentDescription(context.getString(R.string.qaida_colour_key_item, context.getString(R.string.qaida_mark_fatha), "a")).assertExists()
        composeRule.onNodeWithContentDescription(context.getString(R.string.qaida_colour_key_item, context.getString(R.string.qaida_mark_kasra), "i")).assertExists()
        composeRule.onNodeWithContentDescription(context.getString(R.string.qaida_colour_key_item, context.getString(R.string.qaida_mark_damma), "u")).assertDoesNotExist()
    }

    @Test fun `a lesson that teaches no single mark has no colour key`() {
        h.content.value = qaidaLessonContent(lessonId = 4, cells = listOf(qaidaCell(id = 9, lessonId = 4)))
        show()
        composeRule.onNodeWithContentDescription(context.getString(R.string.qaida_colour_key)).assertDoesNotExist()
    }

    @Test fun `without recordings there is no speaker and no play line, and I read it counts the cell`() {
        show()
        text(CoreR.string.qaida_play_line).assertDoesNotExist()
        composeRule.onNodeWithText("ba").performClick()
        composeRule.onNodeWithContentDescription(context.getString(R.string.qaida_play_sound)).assertDoesNotExist()

        text(R.string.qaida_i_read_it).performClick()

        assertThat(h.events.filterIsInstance<QaidaReaderEvent.PractisedCell>()).containsExactly(QaidaReaderEvent.PractisedCell(ba))
        assertThat(h.events.filterIsInstance<QaidaReaderEvent.CellTapped>()).isEmpty()
        // On to the next sound: the sheet now shows bi big.
        assertThat(composeRule.onAllNodesWithText("bi").fetchSemanticsNodes().size).isAtLeast(2)
    }

    @Test fun `reading the last sound closes the sheet`() {
        show()
        composeRule.onNodeWithText("bi").performClick()
        text(R.string.qaida_i_read_it).performClick()
        text(R.string.qaida_i_read_it).assertDoesNotExist()
    }

    @Test fun `previous and next walk the lesson's sounds`() {
        show()
        composeRule.onNodeWithText("ba").performClick()
        composeRule.onNodeWithContentDescription(context.getString(R.string.qaida_next_sound)).performClick()
        assertThat(composeRule.onAllNodesWithText("bi").fetchSemanticsNodes().size).isAtLeast(2)
        composeRule.onNodeWithContentDescription(context.getString(R.string.qaida_previous_sound)).performClick()
        assertThat(composeRule.onAllNodesWithText("ba").fetchSemanticsNodes().size).isAtLeast(2)
    }

    @Test fun `with recordings the speaker plays the cell and play line plays the line`() {
        h.download.value = QaidaDownloadState(ready = true)
        show()
        text(CoreR.string.qaida_play_line).performClick()
        assertThat(h.events).contains(QaidaReaderEvent.PlayLine(1))

        composeRule.onNodeWithText("ba").performClick()
        composeRule.onNodeWithContentDescription(context.getString(R.string.qaida_play_sound)).performClick()
        assertThat(h.events).contains(QaidaReaderEvent.CellTapped(ba))
    }

    @Test fun `a letter cell links to its letter card`() {
        h.letters.value = listOf(qaidaLetter(id = 2, letterArabic = "ب", nameTransliteration = "baa", isConnecting = true))
        show()
        composeRule.onNodeWithText("ba").performClick()
        text(CoreR.string.qaida_made_with_format, context.getString(CoreR.string.makhraj_jawf)).assertExists()
        text(R.string.qaida_letter_chip, "baa").performClick()
        // The letter card's own heading (drawn upper-case).
        composeRule.onNodeWithText(context.getString(CoreR.string.qaida_its_shapes).uppercase()).assertExists()
    }

    @Test fun `finishing the lesson celebrates and the next lesson opens from it`() {
        h.celebration.value = QaidaCelebration(lessonId = 4, stars = 2, cellsRead = 2, nextLessonId = 5, reviewed = false)
        show()
        text(CoreR.string.qaida_mashaallah).assertExists()
        composeRule.onNodeWithText(context.getString(R.string.qaida_celebrate_come_back), substring = true).assertExists()
        text(CoreR.string.qaida_next_lesson).performClick()
        assertThat(h.events).contains(QaidaReaderEvent.DismissCelebration)
        assertThat(opened).containsExactly(5)
    }

    @Test fun `the third star celebration goes back to the journey`() {
        h.celebration.value = QaidaCelebration(lessonId = 4, stars = 3, cellsRead = 2, nextLessonId = 5, reviewed = true)
        show()
        text(R.string.qaida_celebrate_reviewed).assertExists()
        text(CoreR.string.qaida_next_lesson).assertDoesNotExist()
        text(R.string.qaida_back_journey).performClick()
        assertThat(backs).isEqualTo(1)
    }

    @Test fun `a celebration for another lesson is not shown here`() {
        h.celebration.value = QaidaCelebration(lessonId = 1, stars = 2, cellsRead = 2, nextLessonId = 2, reviewed = false)
        show()
        text(CoreR.string.qaida_mashaallah).assertDoesNotExist()
    }

    @Test fun `a finished lesson says when its third star can be earned`() {
        h.review.value = QaidaLessonReview(reviewedCells = 0, neededCells = 1, open = false, earned = false)
        show()
        text(R.string.qaida_review_tomorrow).assertExists()
        h.review.value = QaidaLessonReview(reviewedCells = 3, neededCells = 1, open = true, earned = false)
        text(R.string.qaida_review_progress, 1, 1).assertExists()
        h.review.value = QaidaLessonReview(reviewedCells = 1, neededCells = 1, open = false, earned = true)
        text(R.string.qaida_review_earned).assertExists()
    }

    @Test fun `a locked lesson says what opens it instead of its cells`() {
        h.content.value = qaidaLessonContent(lessonId = 5, cells = listOf(ba.copy(lessonId = 5)))
        h.selected.value = 5
        show(5)
        text(R.string.qaida_lesson_locked_open).assertExists()
        composeRule.onNodeWithText("ba").assertDoesNotExist()
    }

    @Test fun `loading content does not display the previous lesson`() {
        h.content.value = qaidaLessonContent(lessonId = 2)
        show()
        text(R.string.qaida_getting_ready).assertExists()
    }

    @Test fun `a failed download offers a retry and credits nothing`() {
        h.download.value = QaidaDownloadState(failed = true)
        show()
        text(R.string.qaida_retry_audio).performScrollTo().performClick()
        assertThat(h.events).contains(QaidaReaderEvent.RetryAudio)
        assertThat(h.events.filterIsInstance<QaidaReaderEvent.PractisedCell>()).isEmpty()
    }

    @Test fun `downloads announce real per clip progress, and no recordings says nothing`() {
        h.download.value = QaidaDownloadState(loading = true, completed = 1, total = 2)
        show()
        text(R.string.qaida_download_progress, 1, 2).assertExists()
        h.download.value = QaidaDownloadState()
        text(R.string.qaida_download_progress, 1, 2).assertDoesNotExist()
    }

    @Test fun `transliteration can be hidden without hiding the Arabic`() {
        h.settings.value = h.settings.value.copy(showTransliteration = false)
        show()
        composeRule.onNodeWithText("ba").assertDoesNotExist()
        composeRule.onNodeWithText("بَ").assertExists()
    }

    @Test fun `settings open as a sheet and a reset leaves the lesson`() {
        show()
        composeRule.onNodeWithContentDescription(context.getString(R.string.qaida_settings)).performClick()
        text(CoreR.string.qaida_reset_journey).performClick()
        composeRule.onAllNodesWithText(context.getString(CoreR.string.reset)).filterToOne(hasClickAction()).performClick()
        assertThat(h.events).contains(QaidaReaderEvent.ResetJourney)
        assertThat(backs).isEqualTo(1)
    }

    @Test fun `a cell is a big target`() {
        show()
        composeRule.onNodeWithContentDescription(context.getString(R.string.qaida_a11y_cell, "ba"))
            .assertWidthIsAtLeast(72.dp).assertHeightIsAtLeast(72.dp)
    }

    @Test fun `a cell already read is announced as read`() {
        h.completed.value = setOf(1)
        show()
        composeRule.onNodeWithContentDescription(context.getString(R.string.qaida_a11y_cell_read, "ba")).assertExists()
        composeRule.onNodeWithText(context.resources.getQuantityString(R.plurals.qaida_sounds_read, 2, 1, 2)).assertExists()
    }

    private fun longLesson(): com.arshadshah.nimaz.domain.model.QaidaLessonContent {
        val base = qaidaLessonContent(lessonId = 4, cells = listOf(ba))
        val lines = (1..8).map { n ->
            com.arshadshah.nimaz.domain.model.QaidaLineContent(
                base.lines.first().line.copy(id = n, lineNumber = n, instructionEnglish = null),
                listOf(qaidaCell(id = n * 10, lineId = n, lessonId = 4, textArabic = "بَ", transliteration = "s$n", highlightGroup = "fatha")),
            )
        }
        return base.copy(lines = lines)
    }

    @Test @Config(qualifiers = "w411dp-h700dp")
    fun `keep going opens on the line of the last sound read`() {
        h.content.value = longLesson()
        h.resume.value = 80
        show()
        composeRule.onNodeWithText("s8").assertIsDisplayed()
    }

    @Test @Config(qualifiers = "w411dp-h700dp")
    fun `with no saved position it falls back to the lesson's stored last cell`() {
        h.content.value = longLesson()
        h.course.value = qaidaCourse(listOf(qaidaLessonState(4).copy(lastCellId = 70)))
        show()
        composeRule.onNodeWithText("s7").assertIsDisplayed()
    }

    @Test fun `the open cell playing shows stop, and stop stops it`() {
        h.download.value = QaidaDownloadState(ready = true)
        h.audio.value = com.arshadshah.nimaz.domain.model.QaidaAudioState(isPlaying = true, currentKey = ba.audioKey)
        h.playing.value = ba
        show()
        composeRule.onAllNodesWithText("ba")[0].performClick()
        composeRule.onNodeWithContentDescription(context.getString(R.string.qaida_stop_sound)).performClick()
        assertThat(h.events).contains(QaidaReaderEvent.StopAudio)
    }
}
