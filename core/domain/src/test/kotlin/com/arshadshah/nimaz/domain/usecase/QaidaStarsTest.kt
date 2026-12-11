package com.arshadshah.nimaz.domain.usecase

import app.cash.turbine.test
import com.arshadshah.nimaz.domain.model.LessonStatus
import com.arshadshah.nimaz.domain.model.LineType
import com.arshadshah.nimaz.domain.model.QaidaCell
import com.arshadshah.nimaz.domain.model.QaidaLesson
import com.arshadshah.nimaz.domain.model.QaidaLessonContent
import com.arshadshah.nimaz.domain.model.QaidaLine
import com.arshadshah.nimaz.domain.model.QaidaLineContent
import com.arshadshah.nimaz.domain.model.QaidaProgressRules
import com.arshadshah.nimaz.domain.model.TokenType
import com.arshadshah.nimaz.domain.repository.FakeQaidaRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * The three stars a child can earn, walked over real days against stored rows:
 * one for reading half a lesson, two for all of it, three for reading at least half of it again
 * on a later day.
 */
class QaidaStarsTest {

    private val zone: ZoneId = ZoneOffset.UTC
    private fun at(day: Int, hour: Int = 10): Long =
        LocalDateTime.of(2026, 11, day, hour, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

    private fun content(lessonId: Int, cells: Int) = QaidaLessonContent(
        lesson = QaidaLesson(lessonId, lessonId, "Lesson $lessonId", "درس", "dars", "", emptyList(), "", lessonId),
        lines = listOf(
            QaidaLineContent(
                QaidaLine(lessonId * 100, lessonId, 1, LineType.PRACTICE, null, null, 1),
                (1..cells).map { n ->
                    val id = lessonId * 100 + n
                    QaidaCell(id, lessonId * 100, lessonId, n, "بَ", "ba", TokenType.HARAKAH, "k$id", "", "fatha", 2, null)
                },
            ),
        ),
    )

    private val repo = FakeQaidaRepository(mapOf(1 to content(1, 4), 2 to content(2, 2)))
    private val mark = MarkCellHeardUseCase(repo, UnlockNextLessonUseCase(repo))
    private val review = ObserveLessonReviewUseCase(repo)

    private suspend fun read(vararg cells: Int, now: Long) =
        cells.map { mark.markPractised(1, it, now, zone) }.last()

    @Test
    fun `half the lesson is one star, all of it is two and unlocks the next`() = runTest {
        assertThat(read(101, now = at(1)).starsAfter).isEqualTo(0)
        val half = read(102, now = at(1))
        assertThat(half.starsAfter).isEqualTo(1)
        assertThat(half.celebrate).isFalse()

        val all = read(103, 104, now = at(1))
        assertThat(all.starsBefore).isEqualTo(1)
        assertThat(all.starsAfter).isEqualTo(2)
        assertThat(all.celebrate).isTrue()
        assertThat(all.unlockedLessonId).isEqualTo(2)
        assertThat(repo.lessonRows.value.getValue(1).completedAt).isEqualTo(at(1))
        assertThat(repo.lessonRows.value.getValue(2).status).isEqualTo(LessonStatus.UNLOCKED)
    }

    @Test
    fun `reading it all again the same day earns no third star`() = runTest {
        read(101, 102, 103, 104, now = at(1, 9))
        val again = read(101, 102, 103, 104, now = at(1, 20))
        assertThat(again.starsAfter).isEqualTo(2)
        assertThat(again.celebrate).isFalse()
    }

    @Test
    fun `reading half of it again on a later day earns the third star, once`() = runTest {
        read(101, 102, 103, 104, now = at(1))

        assertThat(read(101, now = at(2)).starsAfter).isEqualTo(2) // one of two needed
        val third = read(102, now = at(2))
        assertThat(third.starsBefore).isEqualTo(2)
        assertThat(third.starsAfter).isEqualTo(3)
        assertThat(third.celebrate).isTrue()
        // Already open: no second unlock row, no second celebration.
        assertThat(third.unlockedLessonId).isNull()
        assertThat(read(103, now = at(3)).celebrate).isFalse()
        // The day it was completed does not move.
        assertThat(repo.lessonRows.value.getValue(1).completedAt).isEqualTo(at(1))
    }

    @Test
    fun `the review says come back tomorrow, then counts, then is earned`() = runTest {
        read(101, 102, 103, 104, now = at(1))
        var today = at(1, 18)
        review(1, now = { today }, zone = zone).test {
            val sameDay = awaitItem()!!
            assertThat(sameDay.open).isFalse()
            assertThat(sameDay.earned).isFalse()
            assertThat(sameDay.neededCells).isEqualTo(2)

            today = at(2)
            read(101, now = at(2))
            val next = expectMostRecentItem()!!
            assertThat(next.open).isTrue()
            assertThat(next.reviewedCells).isEqualTo(1)

            read(102, now = at(2))
            val done = expectMostRecentItem()!!
            assertThat(done.earned).isTrue()
            assertThat(done.open).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `an unfinished lesson has no review`() = runTest {
        read(101, now = at(1))
        assertThat(review(1, now = { at(5) }, zone = zone).first()).isNull()
    }

    @Test
    fun `a lesson completed before this rule existed reviews from its stored date`() = runTest {
        // An older row: complete, two stars, its completion day is whatever created_at held.
        read(101, 102, 103, 104, now = at(1))
        repo.lessonRows.value = repo.lessonRows.value + (1 to repo.lessonRows.value.getValue(1).copy(completedAt = null))
        // The next read stamps the completion day it finds: today. Tomorrow it can be reviewed.
        read(101, now = at(4))
        assertThat(repo.lessonRows.value.getValue(1).completedAt).isEqualTo(at(4))
        assertThat(read(101, 102, now = at(5)).starsAfter).isEqualTo(3)
    }

    @Test
    fun `review rules hold at their edges`() {
        assertThat(QaidaProgressRules.reviewCellsNeeded(1)).isEqualTo(1)
        assertThat(QaidaProgressRules.reviewCellsNeeded(87)).isEqualTo(44)
        assertThat(QaidaProgressRules.reviewCellsNeeded(0)).isEqualTo(1)
        assertThat(QaidaProgressRules.reviewEarned(5, 0)).isFalse()
        assertThat(QaidaProgressRules.reviewOpen(2, null, at(5), zone)).isFalse()
        assertThat(QaidaProgressRules.reviewOpen(3, at(1), at(5), zone)).isFalse()
        assertThat(QaidaProgressRules.reviewOpen(2, at(1), at(2), zone)).isTrue()
        // A day is the learner's day: 23:00 and 01:00 are different days in UTC.
        assertThat(QaidaProgressRules.reviewOpen(2, at(1, 23), at(2, 1), zone)).isTrue()
    }
}
