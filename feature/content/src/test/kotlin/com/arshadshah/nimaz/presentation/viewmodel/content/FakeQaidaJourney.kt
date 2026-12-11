package com.arshadshah.nimaz.presentation.viewmodel.content

import com.arshadshah.nimaz.domain.model.QaidaLearningSettings
import com.arshadshah.nimaz.domain.repository.QaidaJourneyRepository
import kotlinx.coroutines.flow.MutableStateFlow

/** An in-memory [QaidaJourneyRepository]: what `QaidaJourneyStore` keeps, without the file. */
internal class FakeQaidaJourney : QaidaJourneyRepository {
    override val settings = MutableStateFlow(QaidaLearningSettings())
    val resume = mutableMapOf<Int, Int>()
    var resets = 0

    override fun updateSettings(value: QaidaLearningSettings) {
        settings.value = value
    }

    override fun resumeCell(lessonId: Int): Int? = resume[lessonId]

    override fun setResume(lessonId: Int, cellId: Int) {
        resume[lessonId] = cellId
    }

    override fun reset() {
        resume.clear()
        resets++
    }
}
