package com.arshadshah.nimaz.domain.repository

import com.arshadshah.nimaz.domain.model.QaidaCell
import com.arshadshah.nimaz.domain.model.QaidaCellProgress
import com.arshadshah.nimaz.domain.model.QaidaLesson
import com.arshadshah.nimaz.domain.model.QaidaLessonContent
import com.arshadshah.nimaz.domain.model.QaidaLessonProgress
import com.arshadshah.nimaz.domain.model.QaidaLetter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * An in-memory [QaidaRepository] holding real progress rows, so the star and unlock rules can be
 * walked over days the way a child walks them — read, come back tomorrow, read again — rather
 * than against a mock that answers whatever the test expects.
 *
 * Content is [contents] (lesson id → content); progress starts empty.
 */
class FakeQaidaRepository(
    private val contents: Map<Int, QaidaLessonContent>,
    private val letters: List<QaidaLetter> = emptyList(),
) : QaidaRepository {

    val lessonRows = MutableStateFlow<Map<Int, QaidaLessonProgress>>(emptyMap())
    val cellRows = MutableStateFlow<Map<Int, QaidaCellProgress>>(emptyMap())

    private val lessons get() = contents.values.map { it.lesson }.sortedBy { it.displayOrder }
    private fun cellsOf(lessonId: Int): List<QaidaCell> =
        contents[lessonId]?.lines?.flatMap { it.cells }.orEmpty()

    override fun getLessons(): Flow<List<QaidaLesson>> = MutableStateFlow(lessons)
    override suspend fun getLesson(lessonId: Int): QaidaLesson? = contents[lessonId]?.lesson
    override fun getLessonContent(lessonId: Int): Flow<QaidaLessonContent?> = MutableStateFlow(contents[lessonId])
    override fun getLetters(): Flow<List<QaidaLetter>> = MutableStateFlow(letters)
    override suspend fun getLetter(letterId: Int): QaidaLetter? = letters.firstOrNull { it.id == letterId }
    override suspend fun getCell(cellId: Int): QaidaCell? =
        contents.values.flatMap { c -> c.lines.flatMap { it.cells } }.firstOrNull { it.id == cellId }
    override fun getCellsForLesson(lessonId: Int): Flow<List<QaidaCell>> = MutableStateFlow(cellsOf(lessonId))
    override suspend fun getCellCountForLesson(lessonId: Int): Int = cellsOf(lessonId).size

    override fun getAllProgress(): Flow<List<QaidaLessonProgress>> = lessonRows.map { it.values.toList() }
    override fun observeLessonProgress(lessonId: Int): Flow<QaidaLessonProgress?> = lessonRows.map { it[lessonId] }
    override suspend fun getLessonProgress(lessonId: Int): QaidaLessonProgress? = lessonRows.value[lessonId]
    override suspend fun upsertLessonProgress(progress: QaidaLessonProgress) {
        lessonRows.value = lessonRows.value + (progress.lessonId to progress)
    }

    override suspend fun getCellProgress(lessonId: Int, cellId: Int): QaidaCellProgress? = cellRows.value[cellId]
    override fun observeCellProgressForLesson(lessonId: Int): Flow<List<QaidaCellProgress>> =
        cellRows.map { rows -> rows.values.filter { it.lessonId == lessonId } }
    override suspend fun getCompletedCellCount(lessonId: Int): Int =
        cellRows.value.values.count { it.lessonId == lessonId && it.isCompleted }
    override suspend fun upsertCellProgress(progress: QaidaCellProgress) {
        cellRows.value = cellRows.value + (progress.cellId to progress)
    }

    override suspend fun resetProgress() {
        lessonRows.value = emptyMap()
        cellRows.value = emptyMap()
    }
}
