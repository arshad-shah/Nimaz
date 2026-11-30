package com.arshadshah.nimaz.domain.usecase

import com.arshadshah.nimaz.domain.model.LessonStatus
import com.arshadshah.nimaz.domain.model.QaidaCellProgress
import com.arshadshah.nimaz.domain.model.QaidaCourseProgress
import com.arshadshah.nimaz.domain.model.QaidaLessonProgress
import com.arshadshah.nimaz.domain.model.QaidaLessonState
import com.arshadshah.nimaz.domain.model.QaidaProgressRules
import com.arshadshah.nimaz.domain.repository.QaidaRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.ZoneId
import javax.inject.Inject

/**
 * The Qaida "learning loop" use cases (epic #171, sub-issue E of #176): the
 * testable domain logic for persisted progress, lesson gating, stars and
 * resume. All thresholds live in [QaidaProgressRules]; these classes only
 * orchestrate reads/writes through the repository.
 */

/**
 * What reading one cell did to its lesson, so the screen can celebrate the moment a star is
 * earned (and only then).
 */
data class QaidaCellRecord(
    val lessonId: Int,
    val starsBefore: Int,
    val starsAfter: Int,
    /** The lesson this read unlocked, if it completed this one for the first time. */
    val unlockedLessonId: Int?,
    /** Cells of the lesson read so far, and in all. */
    val completedCells: Int = 0,
    val totalCells: Int = 0,
) {
    /** A new star at two or three: the lesson was finished, or reviewed on a later day. */
    val celebrate: Boolean get() = starsAfter > starsBefore && starsAfter >= QaidaProgressRules.MAX_STARS - 1
}

/**
 * Records that a cell was heard (its clip played to the end) or read ("I read it"), then
 * recomputes and persists the lesson's progress (completed cells, status, stars, resume
 * pointer). Completing the lesson unlocks the following one.
 *
 * Stars: one for half the lesson, two for all of it, three for reading at least half of it
 * again on a later calendar day than the one it was completed on ([QaidaProgressRules]).
 *
 * [now] and [zone] are injectable so tests can pin the day.
 */
class MarkCellHeardUseCase @Inject constructor(
    private val repository: QaidaRepository,
    private val unlockNextLesson: UnlockNextLessonUseCase
) {
    suspend operator fun invoke(
        lessonId: Int,
        cellId: Int,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): QaidaCellRecord = record(lessonId, cellId, now, zone, heard = true)

    /** Explicit learner confirmation advances study without inventing an audio play. */
    suspend fun markPractised(
        lessonId: Int,
        cellId: Int,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): QaidaCellRecord = record(lessonId, cellId, now, zone, heard = false)

    private suspend fun record(lessonId: Int, cellId: Int, now: Long, zone: ZoneId, heard: Boolean): QaidaCellRecord {
        // Keep actual audio plays separate from learner-confirmed practice.
        val existingCell = repository.getCellProgress(lessonId, cellId)
        repository.upsertCellProgress(
            QaidaCellProgress(
                lessonId = lessonId,
                cellId = cellId,
                heardCount = (existingCell?.heardCount ?: 0) + if (heard) 1 else 0,
                isCompleted = true,
                lastPracticedAt = now
            )
        )

        // 2. Recompute the lesson rollup from the data-driven rules.
        val totalCells = repository.getCellCountForLesson(lessonId)
        val completedCells = repository.getCompletedCellCount(lessonId)
        val existingProgress = repository.getLessonProgress(lessonId)
        val complete = QaidaProgressRules.isComplete(completedCells, totalCells)
        val completedAt = existingProgress?.completedAt ?: if (complete) now else null
        val reviewed = complete && completedAt != null &&
            QaidaProgressRules.dayOf(now, zone) > QaidaProgressRules.dayOf(completedAt, zone) &&
            QaidaProgressRules.reviewEarned(
                QaidaProgressRules.reviewedCells(
                    repository.observeCellProgressForLesson(lessonId).first(), completedAt, zone,
                ),
                totalCells,
            )
        val stars = QaidaProgressRules.starsFor(completedCells, totalCells, reviewedOnLaterDay = reviewed)
        val status = QaidaProgressRules.statusFor(completedCells, totalCells, isUnlocked = true)
        val starsBefore = existingProgress?.stars ?: 0
        // Stars never regress once earned.
        val starsAfter = maxOf(stars, starsBefore)

        repository.upsertLessonProgress(
            QaidaLessonProgress(
                lessonId = lessonId,
                status = status,
                stars = starsAfter,
                lastCellId = cellId,
                completedCells = completedCells,
                totalCells = totalCells,
                updatedAt = now,
                completedAt = completedAt,
            )
        )

        // 3. Completing this lesson unlocks the next one.
        val unlocked = if (complete) unlockNextLesson(lessonId, now) else null
        return QaidaCellRecord(lessonId, starsBefore, starsAfter, unlocked, completedCells, totalCells)
    }
}

/**
 * Persists an `UNLOCKED` progress row for the lesson that follows [lessonId]
 * (by display order), if there is one and it has not already been started.
 * Returns the newly-unlocked lesson id, or null if nothing changed.
 */
class UnlockNextLessonUseCase @Inject constructor(
    private val repository: QaidaRepository
) {
    suspend operator fun invoke(
        lessonId: Int,
        now: Long = System.currentTimeMillis()
    ): Int? {
        val lessons = repository.getLessons().first().sortedBy { it.displayOrder }
        val index = lessons.indexOfFirst { it.id == lessonId }
        if (index == -1 || index == lessons.lastIndex) return null

        val next = lessons[index + 1]
        // Don't clobber progress the learner has already made on the next lesson.
        if (repository.getLessonProgress(next.id) != null) return null

        repository.upsertLessonProgress(
            QaidaLessonProgress(
                lessonId = next.id,
                status = LessonStatus.UNLOCKED,
                stars = 0,
                lastCellId = null,
                completedCells = 0,
                totalCells = repository.getCellCountForLesson(next.id),
                updatedAt = now
            )
        )
        return next.id
    }
}

/**
 * Observes the set of cell ids the learner has already heard/completed in a
 * lesson, so the reader can mark done tiles and a returning child can see where
 * they left off.
 */
class ObserveCompletedCellsUseCase @Inject constructor(
    private val repository: QaidaRepository
) {
    operator fun invoke(lessonId: Int): Flow<Set<Int>> =
        repository.observeCellProgressForLesson(lessonId)
            .map { progress -> progress.filter { it.isCompleted }.map { it.cellId }.toSet() }
}

/**
 * Clears all Qaida progress — every lesson's status, stars and resume pointer,
 * plus the fine-grained cell history — returning the course to a fresh start
 * (Lesson 1 unlocked, everything else locked, zero stars). Used by the "reset
 * journey" action so a family can hand the course to another child.
 */
class ResetQaidaProgressUseCase @Inject constructor(
    private val repository: QaidaRepository
) {
    suspend operator fun invoke() = repository.resetProgress()
}

/**
 * Observes the derived display state ([QaidaLessonState]) for a single lesson,
 * with status correctly gated against the preceding lessons. Emits null if the
 * lesson id is unknown.
 */
class GetLessonProgressUseCase @Inject constructor(
    private val repository: QaidaRepository
) {
    operator fun invoke(lessonId: Int): Flow<QaidaLessonState?> =
        combine(repository.getLessons(), repository.getAllProgress()) { lessons, progress ->
            QaidaProgressRules.deriveCourseProgress(
                lessons = lessons,
                progressByLessonId = progress.associateBy { it.lessonId }
            ).lessons.firstOrNull { it.lesson.id == lessonId }
        }
}

/**
 * Observes the whole-course rollup ([QaidaCourseProgress]): every lesson's
 * gated status, overall completion %, total stars and the "continue where you
 * left off" pointer. Recomputes reactively as progress is written.
 */
class GetCourseProgressUseCase @Inject constructor(
    private val repository: QaidaRepository
) {
    operator fun invoke(): Flow<QaidaCourseProgress> =
        combine(repository.getLessons(), repository.getAllProgress()) { lessons, progress ->
            QaidaProgressRules.deriveCourseProgress(
                lessons = lessons,
                progressByLessonId = progress.associateBy { it.lessonId }
            )
        }
}

/** Where a completed lesson stands on its third star. */
data class QaidaLessonReview(
    /** Cells read again since the day the lesson was completed. */
    val reviewedCells: Int,
    /** Cells to read again for the star. */
    val neededCells: Int,
    /** True from the day after completion until the star is earned. False on completion day. */
    val open: Boolean,
    /** The third star is already earned. */
    val earned: Boolean,
)

/**
 * Observes a lesson's review towards its third star, or null while the lesson is not complete.
 * [now] is read on every emission, so a screen left open past midnight opens the review.
 */
class ObserveLessonReviewUseCase @Inject constructor(
    private val repository: QaidaRepository
) {
    operator fun invoke(
        lessonId: Int,
        now: () -> Long = System::currentTimeMillis,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Flow<QaidaLessonReview?> =
        combine(
            repository.observeLessonProgress(lessonId),
            repository.observeCellProgressForLesson(lessonId),
        ) { progress, cells ->
            val completedAt = progress?.completedAt ?: return@combine null
            if (progress.stars < QaidaProgressRules.MAX_STARS - 1) return@combine null
            val earned = progress.stars >= QaidaProgressRules.MAX_STARS
            QaidaLessonReview(
                reviewedCells = QaidaProgressRules.reviewedCells(cells, completedAt, zone),
                neededCells = QaidaProgressRules.reviewCellsNeeded(progress.totalCells),
                open = !earned && QaidaProgressRules.reviewOpen(progress.stars, completedAt, now(), zone),
                earned = earned,
            )
        }
}
