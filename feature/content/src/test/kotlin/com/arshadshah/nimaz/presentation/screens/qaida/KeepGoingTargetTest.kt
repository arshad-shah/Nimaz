package com.arshadshah.nimaz.presentation.screens.qaida

import com.arshadshah.nimaz.domain.model.LessonStatus
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.ZoneOffset

/** Which lesson "Keep going" opens. */
class KeepGoingTargetTest {
    private val day = 86_400_000L

    @Test
    fun `the lesson the course points at comes first`() {
        val course = qaidaCourse(listOf(qaidaLessonState(1, status = LessonStatus.COMPLETED), qaidaLessonState(2)), nextLessonId = 2)
        assertThat(keepGoingTarget(course)?.lesson?.id).isEqualTo(2)
    }

    @Test
    fun `with every lesson finished, a lesson whose review is open today comes next, else the last`() {
        val done = listOf(
            qaidaLessonState(1, status = LessonStatus.COMPLETED, stars = 3),
            qaidaLessonState(2, status = LessonStatus.COMPLETED, stars = 2).copy(completedAt = 10 * day),
            qaidaLessonState(3, status = LessonStatus.COMPLETED, stars = 3),
        )
        val course = qaidaCourse(done, nextLessonId = null)
        assertThat(keepGoingTarget(course, now = 12 * day, zone = ZoneOffset.UTC)?.lesson?.id).isEqualTo(2)
        // On the day it was finished the review is not open yet.
        assertThat(keepGoingTarget(course, now = 10 * day + 1000, zone = ZoneOffset.UTC)?.lesson?.id).isEqualTo(3)
    }

    @Test
    fun `an empty course has nothing to keep going with`() {
        assertThat(keepGoingTarget(qaidaCourse(emptyList(), nextLessonId = null))).isNull()
    }
}
