package com.arshadshah.nimaz.presentation.screens.qaida

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.navigation.NavigableListDetailPaneScaffold
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R as CoreR
import com.arshadshah.nimaz.domain.model.QaidaCourseProgress
import com.arshadshah.nimaz.domain.model.QaidaLessonState
import com.arshadshah.nimaz.domain.model.QaidaProgressRules
import com.arshadshah.nimaz.feature.content.R
import com.arshadshah.nimaz.presentation.components.atoms.NimazButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazProgressTrack
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.components.atoms.QaidaMedallion
import com.arshadshah.nimaz.presentation.components.atoms.toArabicNumber
import com.arshadshah.nimaz.presentation.components.molecules.NimazBanner
import com.arshadshah.nimaz.presentation.components.molecules.NimazBannerVariant
import com.arshadshah.nimaz.presentation.components.molecules.NimazDetailPlaceholder
import com.arshadshah.nimaz.presentation.components.molecules.qaidaLessonTitle
import com.arshadshah.nimaz.presentation.components.organisms.NimazBackTopAppBar
import com.arshadshah.nimaz.presentation.components.organisms.QaidaCoursePath
import com.arshadshah.nimaz.presentation.theme.NimazLayout
import com.arshadshah.nimaz.presentation.theme.QaidaMedallionState
import com.arshadshah.nimaz.presentation.theme.currentWindowSizeClass
import com.arshadshah.nimaz.presentation.theme.isExpandedWidth
import com.arshadshah.nimaz.presentation.theme.rememberQaidaPalette
import com.arshadshah.nimaz.presentation.viewmodel.content.QaidaReaderViewModel
import java.time.ZoneId
import kotlinx.coroutines.launch

/**
 * The Qaida journey: a "Keep going" card that opens where the child left off — once the course
 * is finished, or once that lesson is far enough down the path to be off the first screen
 * ([showKeepGoing]) — then the course map: every lesson a big medallion with its title and stars;
 * locked lessons say what unlocks them. Settings open as a sheet.
 *
 * On an expanded window (840dp and up) this is list-detail: the journey on the left and the open
 * lesson on the right, opening on the lesson to keep going with.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun QaidaHomeScreen(
    onNavigateBack: () -> Unit,
    onOpenLesson: (Int) -> Unit,
    onOpenLetters: () -> Unit,
    viewModel: QaidaReaderViewModel = hiltViewModel(),
) {
    if (!currentWindowSizeClass().isExpandedWidth) {
        QaidaJourney(onNavigateBack, onOpenLesson, onOpenLetters, viewModel)
        return
    }

    val navigator = rememberListDetailPaneScaffoldNavigator<Int>()
    val scope = rememberCoroutineScope()
    val course by viewModel.courseProgress.collectAsStateWithLifecycle()
    fun open(id: Int) {
        scope.launch { navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, id) }
    }
    // Open on the lesson to keep going with, so the right half is never empty on arrival.
    LaunchedEffect(course != null) {
        val target = course?.let { keepGoingTarget(it)?.lesson?.id }
        if (navigator.currentDestination?.contentKey == null && target != null) open(target)
    }
    NavigableListDetailPaneScaffold(
        navigator = navigator,
        listPane = {
            AnimatedPane {
                QaidaJourney(onNavigateBack, ::open, onOpenLetters, viewModel,
                    selectedLessonId = navigator.currentDestination?.contentKey)
            }
        },
        detailPane = {
            AnimatedPane {
                val id = navigator.currentDestination?.contentKey
                if (id == null) {
                    NimazDetailPlaceholder(
                        title = stringResource(R.string.qaida_choose_lesson),
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                    )
                } else {
                    QaidaReaderScreen(
                        lessonId = id,
                        onNavigateBack = { scope.launch { navigator.navigateBack() } },
                        viewModel = viewModel,
                        onOpenLesson = ::open,
                    )
                }
            }
        },
    )
}

/** The lesson "Keep going" opens: the first one not finished, else one whose review is open, else the last. */
internal fun keepGoingTarget(
    course: QaidaCourseProgress,
    now: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
): QaidaLessonState? =
    course.lessons.firstOrNull { it.lesson.id == course.nextLessonId }
        ?: course.lessons.firstOrNull { QaidaProgressRules.reviewOpen(it.stars, it.completedAt, now, zone) }
        ?: course.lessons.lastOrNull()

/**
 * The path index from which the current lesson's node starts below the fold on a phone: the hero
 * and its button cover the first one and a half nodes, so without the hero lessons 1–3 are all on
 * the first screen, and their own node and "You are here" label already say what the hero would.
 */
internal const val KEEP_GOING_FIRST_INDEX = 3

/**
 * Whether the "Keep going" hero is drawn (#787): always once the course is finished — it carries
 * the "review" message — and otherwise only when the lesson it opens is fourth or later on the
 * path. A fixed index rather than measuring the node: the path is a plain `Column`, and measuring
 * would make the hero appear or vanish after the first frame.
 */
internal fun showKeepGoing(course: QaidaCourseProgress, target: QaidaLessonState): Boolean =
    course.nextLessonId == null ||
        course.lessons.indexOfFirst { it.lesson.id == target.lesson.id } >= KEEP_GOING_FIRST_INDEX

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QaidaJourney(
    onNavigateBack: () -> Unit,
    onOpenLesson: (Int) -> Unit,
    onOpenLetters: () -> Unit,
    viewModel: QaidaReaderViewModel,
    selectedLessonId: Int? = null,
) {
    val course by viewModel.courseProgress.collectAsStateWithLifecycle()
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    NimazScreenScaffold(
        topBar = {
            NimazBackTopAppBar(
                title = stringResource(CoreR.string.qaida),
                onBackClick = onNavigateBack,
                actions = {
                    NimazIconButton(Icons.Default.Translate, onOpenLetters,
                        contentDescription = stringResource(CoreR.string.qaida_letter_explorer))
                    NimazIconButton(Icons.Default.Settings, { settingsOpen = true },
                        contentDescription = stringResource(R.string.qaida_settings))
                },
            )
        },
    ) { padding ->
        val cp = course
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (cp == null) {
                NimazBanner(
                    title = stringResource(R.string.qaida_getting_ready), variant = NimazBannerVariant.INFO,
                    isLoading = true, maxTitleLines = Int.MAX_VALUE,
                    modifier = Modifier.padding(horizontal = NimazLayout.ScreenGutter),
                )
                return@Column
            }
            val target = keepGoingTarget(cp)
            if (target != null && showKeepGoing(cp, target)) {
                KeepGoingCard(
                    state = target,
                    courseDone = cp.nextLessonId == null,
                    onOpen = { onOpenLesson(target.lesson.id) },
                    modifier = Modifier.padding(horizontal = NimazLayout.ScreenGutter),
                )
            }
            val now = System.currentTimeMillis()
            val zone = ZoneId.systemDefault()
            QaidaCoursePath(
                lessons = cp.lessons,
                currentLessonId = selectedLessonId ?: cp.nextLessonId,
                onLessonClick = onOpenLesson,
                title = { qaidaLessonTitle(it.lesson) },
                reviewOpen = { QaidaProgressRules.reviewOpen(it.stars, it.completedAt, now, zone) },
                reviewHint = stringResource(R.string.qaida_review_star_hint),
                scrollState = null,
                modifier = Modifier.padding(horizontal = NimazLayout.ScreenGutter - 8.dp),
            )
        }
    }
    if (settingsOpen) QaidaSettingsSheet(onDismiss = { settingsOpen = false }, viewModel = viewModel)
}

/** Where the child left off: the lesson, how much of it is read, and one big button. */
@Composable
private fun KeepGoingCard(
    state: QaidaLessonState,
    courseDone: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = qaidaLessonTitle(state.lesson)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NimazCard(modifier = Modifier.fillMaxWidth(), tone = NimazTone.ACCENT, onClick = onOpen) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    QaidaMedallion(
                        label = toArabicNumber(state.lesson.lessonNumber),
                        state = QaidaMedallionState.CURRENT,
                        contentDescription = title,
                        palette = rememberQaidaPalette(),
                        size = 56.dp,
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(CoreR.string.qaida_path_lesson_title, state.lesson.lessonNumber, title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        val progress = when {
                            courseDone -> stringResource(R.string.qaida_course_done)
                            // A lesson not started yet has no stored total to count against.
                            state.totalCells > 0 -> pluralStringResource(R.plurals.qaida_sounds_read, state.totalCells, state.completedCells, state.totalCells)
                            else -> null
                        }
                        if (progress != null) {
                            Text(text = progress, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                NimazProgressTrack(state.completionFraction, Modifier.fillMaxWidth())
            }
        }
        // Outside the card: on the accent card a primary button would be teal on teal.
        NimazButton(
            text = stringResource(R.string.qaida_keep_going),
            onClick = onOpen,
            leadingIcon = Icons.Default.PlayArrow,
            fullWidth = true,
            modifier = Modifier.heightIn(min = 56.dp),
        )
    }
}
