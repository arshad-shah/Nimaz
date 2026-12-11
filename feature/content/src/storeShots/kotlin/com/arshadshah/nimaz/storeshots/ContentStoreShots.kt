package com.arshadshah.nimaz.storeshots

import android.app.Application
import com.arshadshah.nimaz.domain.model.LessonStatus
import com.arshadshah.nimaz.presentation.screens.qaida.QaidaHomeScreen
import com.arshadshah.nimaz.presentation.screens.qaida.QaidaScreenHarness
import com.arshadshah.nimaz.presentation.screens.qaida.qaidaCourse
import com.arshadshah.nimaz.presentation.screens.qaida.qaidaLessonState
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Store screenshot: the Qaida journey, a few lessons in. See `StoreShots`. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34], qualifiers = StoreShots.QUALIFIERS)
class ContentStoreShots(private val locale: String) {

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun locales() = StoreShots.locales()
    }

    @get:Rule(order = 0) val localeRule = StoreShots.localeRule(locale)
    @get:Rule(order = 1) val rule = createComponentComposeRule()

    @Test
    fun qaida() {
        // Three lessons done (stars earned), the fourth under way, the rest still to unlock —
        // the journey as a learner a fortnight in sees it.
        val lessons = (1..10).map { id ->
            when {
                id <= 3 -> qaidaLessonState(id, status = LessonStatus.COMPLETED, stars = if (id == 2) 2 else 3, completedCells = 12, totalCells = 12)
                id == 4 -> qaidaLessonState(id, status = LessonStatus.IN_PROGRESS, completedCells = 7, totalCells = 16)
                else -> qaidaLessonState(id, status = LessonStatus.LOCKED, totalCells = 14)
            }
        }
        val harness = QaidaScreenHarness(
            initialCourse = qaidaCourse(lessons = lessons, completedLessons = 3, totalStars = 8, nextLessonId = 4),
        )
        StoreShots.content(rule) {
            QaidaHomeScreen(onNavigateBack = {}, onOpenLesson = {}, onOpenLetters = {}, viewModel = harness.viewModel)
        }
        StoreShots.capture(rule, locale, "qaida")
    }
}
