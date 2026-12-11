package com.arshadshah.nimaz.presentation.components.organisms

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.LessonStatus
import com.arshadshah.nimaz.domain.model.QaidaLesson
import com.arshadshah.nimaz.domain.model.QaidaLessonState
import com.arshadshah.nimaz.presentation.components.atoms.QaidaMedallion
import com.arshadshah.nimaz.presentation.components.atoms.QaidaStarRow
import com.arshadshah.nimaz.presentation.components.atoms.toArabicNumber
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.QaidaMedallionState
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import com.arshadshah.nimaz.presentation.theme.rememberQaidaPalette

/**
 * The Qaida course map: every lesson as a big medallion, zig-zagging down the page with a trail
 * drawn between them. Beside each medallion is its title and its stars (every lesson, so a child
 * sees what is still to earn), plus a short line saying where they are: "You are here" on the
 * current lesson, "Finish lesson N" on a locked one (what unlocks it), and [reviewHint] on a
 * finished lesson whose third star can be earned today.
 *
 * The walked stretch (up to the current lesson) is a solid gold→teal gradient; the locked
 * stretch is a faded dashed line. Medallions are real composables, so taps, stars and the
 * current-node ring are normal Compose. The medallion is the control (≥48dp; 72dp here) and the
 * one node a screen reader announces; the title beside it opens the same lesson by touch.
 *
 * [scrollState] scrolls the map itself; pass null when it sits inside a parent that scrolls.
 */
@Composable
fun QaidaCoursePath(
    lessons: List<QaidaLessonState>,
    currentLessonId: Int?,
    onLessonClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    title: @Composable (QaidaLessonState) -> String = { it.lesson.titleEnglish },
    reviewOpen: (QaidaLessonState) -> Boolean = { false },
    reviewHint: String? = null,
    scrollState: ScrollState? = rememberScrollState(),
) {
    val palette = rememberQaidaPalette()
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val currentIndex = lessons.indexOfFirst { it.lesson.id == currentLessonId }
        .let { if (it >= 0) it else lessons.indexOfLast { l -> l.status != LessonStatus.LOCKED } }
        .coerceAtLeast(0)

    val rowH = 112.dp
    val medallion = 72.dp
    val inset = 8.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (scrollState != null) Modifier.verticalScroll(scrollState) else Modifier)
            .drawBehind {
                if (lessons.size < 2) return@drawBehind
                val rowPx = with(density) { rowH.toPx() }
                val strokePx = with(density) { 8.dp.toPx() }
                val startX = with(density) { (inset + medallion / 2).toPx() }
                val endX = size.width - startX
                // Even rows sit at the start edge, odd rows at the end edge.
                fun cx(i: Int): Float {
                    val atStart = i % 2 == 0
                    return if (atStart != rtl) startX else endX
                }
                fun cy(i: Int) = rowPx * i + rowPx / 2f
                fun trail(from: Int, to: Int): Path = Path().apply {
                    if (to <= from) return@apply
                    moveTo(cx(from), cy(from))
                    for (i in from until to) {
                        val midY = (cy(i) + cy(i + 1)) / 2f
                        cubicTo(cx(i), midY, cx(i + 1), midY, cx(i + 1), cy(i + 1))
                    }
                }
                // Walked path: gold→teal gradient.
                if (currentIndex > 0) {
                    drawPath(
                        path = trail(0, currentIndex),
                        brush = Brush.verticalGradient(listOf(palette.gold, palette.current)),
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                        alpha = 0.5f,
                    )
                }
                // Locked path: faded dashes.
                if (currentIndex < lessons.lastIndex) {
                    drawPath(
                        path = trail(currentIndex, lessons.lastIndex),
                        color = palette.trailLocked,
                        style = Stroke(
                            width = strokePx * 0.85f,
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 22f)),
                        ),
                    )
                }
            },
    ) {
        lessons.forEachIndexed { i, ls ->
            val state = when (ls.status) {
                LessonStatus.COMPLETED -> QaidaMedallionState.DONE
                LessonStatus.LOCKED -> QaidaMedallionState.LOCKED
                else -> QaidaMedallionState.CURRENT
            }
            val name = title(ls)
            val previous = lessons.getOrNull(i - 1)?.lesson?.lessonNumber
            val note: String? = when {
                state == QaidaMedallionState.LOCKED && previous != null ->
                    stringResource(R.string.qaida_path_unlock_hint, previous)
                ls.lesson.id == lessons.getOrNull(currentIndex)?.lesson?.id && state == QaidaMedallionState.CURRENT ->
                    stringResource(R.string.qaida_path_you_are_here)
                state == QaidaMedallionState.DONE && reviewHint != null && reviewOpen(ls) -> reviewHint
                else -> null
            }
            val desc = when (state) {
                QaidaMedallionState.DONE -> pluralStringResource(
                    R.plurals.qaida_a11y_lesson_complete_format,
                    ls.stars,
                    ls.lesson.lessonNumber,
                    name,
                    ls.stars,
                )

                QaidaMedallionState.CURRENT -> stringResource(
                    R.string.qaida_a11y_lesson_current_format,
                    ls.lesson.lessonNumber,
                    name,
                )

                QaidaMedallionState.LOCKED -> stringResource(
                    R.string.qaida_a11y_lesson_locked_format,
                    ls.lesson.lessonNumber,
                    name,
                )
            }.let { if (note != null && state == QaidaMedallionState.LOCKED) "$it. $note" else it }
            val atStart = i % 2 == 0
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(rowH)
                    .padding(horizontal = inset),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val medallionNode = @Composable {
                    QaidaMedallion(
                        label = toArabicNumber(ls.lesson.lessonNumber),
                        state = state,
                        contentDescription = desc,
                        palette = palette,
                        size = medallion,
                        onClick = { onLessonClick(ls.lesson.id) },
                    )
                }
                if (atStart) medallionNode()
                Column(
                    modifier = Modifier
                        .weight(1f)
                        // The medallion is the announced control; this is the same tap for touch.
                        .clearAndSetSemantics { }
                        .then(
                            if (state != QaidaMedallionState.LOCKED) {
                                Modifier.clickable { onLessonClick(ls.lesson.id) }
                            } else Modifier
                        ),
                    horizontalAlignment = if (atStart) Alignment.Start else Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.qaida_path_lesson_title, ls.lesson.lessonNumber, name),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (state == QaidaMedallionState.LOCKED) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.onSurface,
                        textAlign = if (atStart) TextAlign.Start else TextAlign.End,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (state != QaidaMedallionState.LOCKED) {
                        QaidaStarRow(filled = ls.stars, starSize = 18.dp)
                    }
                    if (note != null) {
                        Text(
                            text = note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = if (atStart) TextAlign.Start else TextAlign.End,
                        )
                    }
                }
                if (!atStart) medallionNode()
            }
        }
    }
}


// ==================== PREVIEWS ====================

private fun sampleLessonState(
    id: Int,
    status: LessonStatus,
    stars: Int,
): QaidaLessonState {
    val lesson = QaidaLesson(
        id = id,
        lessonNumber = id,
        titleEnglish = "Lesson $id",
        titleArabic = "الدرس",
        titleTransliteration = "Dars $id",
        description = "",
        conceptTags = emptyList(),
        icon = "",
        displayOrder = id,
    )
    return QaidaLessonState(
        lesson = lesson,
        status = status,
        stars = stars,
        completedCells = if (status == LessonStatus.COMPLETED) 10 else 0,
        totalCells = 10,
        completionFraction = if (status == LessonStatus.COMPLETED) 1f else 0f,
        lastCellId = null,
    )
}

@Composable
private fun QaidaCoursePathShowcase() {
    val lessons = listOf(
        sampleLessonState(1, LessonStatus.COMPLETED, 3),
        sampleLessonState(2, LessonStatus.COMPLETED, 2),
        sampleLessonState(3, LessonStatus.IN_PROGRESS, 0),
        sampleLessonState(4, LessonStatus.LOCKED, 0),
        sampleLessonState(5, LessonStatus.LOCKED, 0),
    )
    QaidaCoursePath(
        lessons = lessons,
        currentLessonId = 3,
        onLessonClick = {},
        modifier = Modifier.height(600.dp),
    )
}

@Preview(showBackground = true, name = "Qaida Course Path — Light", heightDp = 600)
@Composable
private fun QaidaCoursePathLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) {
        QaidaCoursePathShowcase()
    }
}

@Preview(showBackground = true, name = "Qaida Course Path — Dark", heightDp = 600)
@Composable
private fun QaidaCoursePathDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) {
        QaidaCoursePathShowcase()
    }
}
