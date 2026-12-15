package com.arshadshah.nimaz.presentation.screens.qaida

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R as CoreR
import com.arshadshah.nimaz.domain.model.LessonStatus
import com.arshadshah.nimaz.domain.model.QaidaCell
import com.arshadshah.nimaz.domain.model.QaidaLetter
import com.arshadshah.nimaz.domain.model.QaidaMarks
import com.arshadshah.nimaz.feature.content.R
import com.arshadshah.nimaz.presentation.components.atoms.NimazButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazProgressTrack
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.molecules.NimazBanner
import com.arshadshah.nimaz.presentation.components.molecules.NimazBannerDensity
import com.arshadshah.nimaz.presentation.components.molecules.NimazBannerVariant
import com.arshadshah.nimaz.presentation.components.molecules.NimazBottomSheet
import com.arshadshah.nimaz.presentation.components.molecules.NimazEmptyState
import com.arshadshah.nimaz.presentation.components.molecules.nimazEmptyStateItem
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox
import com.arshadshah.nimaz.presentation.components.molecules.QaidaColourKey
import com.arshadshah.nimaz.presentation.components.molecules.qaidaLessonTitle
import com.arshadshah.nimaz.presentation.components.molecules.qaidaLineInstruction
import com.arshadshah.nimaz.presentation.components.organisms.NimazBackTopAppBar
import com.arshadshah.nimaz.presentation.components.organisms.QaidaCelebrationOverlay
import com.arshadshah.nimaz.presentation.components.organisms.QaidaCellSheet
import com.arshadshah.nimaz.presentation.components.organisms.QaidaLetterDetailSheet
import com.arshadshah.nimaz.presentation.components.organisms.QaidaLinesState
import com.arshadshah.nimaz.presentation.components.organisms.qaidaLessonLines
import com.arshadshah.nimaz.presentation.theme.NimazLayout
import com.arshadshah.nimaz.presentation.viewmodel.content.QaidaReaderEvent
import com.arshadshah.nimaz.presentation.viewmodel.content.QaidaReaderViewModel

/**
 * A Qaida lesson, laid out the way the data is: lines of big cells, like a printed qaida page.
 *
 * At the top, how much of the lesson has been read and its colour key (one chip per mark the
 * lesson teaches). Tapping a cell opens it big in a sheet ([QaidaCellSheet]) with "I read it",
 * which counts it, and — only when this lesson's recordings exist — a speaker. A letter cell
 * links to its letter card. Finishing the lesson (or reviewing it on a later day for the third
 * star) shows [QaidaCelebrationOverlay].
 *
 * [onOpenLesson] moves to another lesson (the next one, from the celebration): a navigation on
 * a phone, the detail pane on a tablet. [onNavigateBack] returns to the journey.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QaidaReaderScreen(
    lessonId: Int,
    onNavigateBack: () -> Unit,
    viewModel: QaidaReaderViewModel = hiltViewModel(),
    onOpenLesson: (Int) -> Unit = { viewModel.onEvent(QaidaReaderEvent.SelectLesson(it)) },
) {
    LaunchedEffect(lessonId) { viewModel.onEvent(QaidaReaderEvent.SelectLesson(lessonId)) }
    // Fires on pause and on leaving composition alike, so audio never outlives the screen.
    LifecycleResumeEffect(Unit) {
        onPauseOrDispose { viewModel.onEvent(QaidaReaderEvent.StopAudio) }
    }
    val selectedId by viewModel.selectedLessonId.collectAsStateWithLifecycle()
    val activeId = selectedId ?: lessonId
    val course by viewModel.courseProgress.collectAsStateWithLifecycle()
    val content by viewModel.lessonContent.collectAsStateWithLifecycle()
    val download by viewModel.download.collectAsStateWithLifecycle()
    val audio by viewModel.audioState.collectAsStateWithLifecycle()
    val playing by viewModel.playingCell.collectAsStateWithLifecycle()
    val completed by viewModel.completedCellIds.collectAsStateWithLifecycle()
    val review by viewModel.lessonReview.collectAsStateWithLifecycle()
    val celebration by viewModel.celebration.collectAsStateWithLifecycle()
    val letters by viewModel.letters.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val resumeCellId by viewModel.resumeCellId.collectAsStateWithLifecycle()

    val lesson = content?.takeIf { it.lesson.id == activeId }
    val cells = remember(lesson) { lesson?.lines?.flatMap { it.cells }.orEmpty() }
    val state = course?.lessons?.firstOrNull { it.lesson.id == activeId }
    var openCellId by rememberSaveable(activeId) { mutableStateOf<Int?>(null) }
    var openLetterId by rememberSaveable { mutableStateOf<Int?>(null) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    val openCell = cells.firstOrNull { it.id == openCellId }
    val listState = rememberLazyListState()

    // "Keep going" opens where the child left off: scroll to the line of the last cell read.
    LaunchedEffect(lesson?.lesson?.id) {
        val current = lesson ?: return@LaunchedEffect
        val resume = resumeCellId ?: state?.lastCellId ?: return@LaunchedEffect
        val line = current.lines.indexOfFirst { l -> l.cells.any { it.id == resume } }
        if (line > 0) listState.scrollToItem(line + HEADER_ITEMS)
    }

    fun openAt(cell: QaidaCell?) {
        viewModel.onEvent(QaidaReaderEvent.StopAudio)
        openCellId = cell?.id
        cell?.let { viewModel.onEvent(QaidaReaderEvent.SavePosition(it)) }
    }

    BackHandler(celebration != null) { viewModel.onEvent(QaidaReaderEvent.DismissCelebration) }

    val title = lesson?.let { stringResource(R.string.qaida_lesson_row, it.lesson.lessonNumber, qaidaLessonTitle(it.lesson)) }
        ?: stringResource(CoreR.string.qaida)
    Box(Modifier.fillMaxSize()) {
        NimazScreenScaffold(
            topBar = {
                NimazBackTopAppBar(
                    title = title,
                    onBackClick = onNavigateBack,
                    actions = {
                        NimazIconButton(Icons.Default.Settings, {
                            viewModel.onEvent(QaidaReaderEvent.StopAudio); settingsOpen = true
                        }, contentDescription = stringResource(R.string.qaida_settings))
                    },
                )
            },
        ) { padding ->
            NimazScrollbarBox(state = listState, modifier = Modifier.fillMaxSize().padding(padding)) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = listState,
                    contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when {
                        lesson == null -> item {
                            NimazBanner(
                                title = stringResource(R.string.qaida_getting_ready),
                                variant = NimazBannerVariant.INFO, isLoading = true, maxTitleLines = Int.MAX_VALUE,
                                modifier = Modifier.padding(horizontal = NimazLayout.ScreenGutter),
                            )
                        }

                        state?.status == LessonStatus.LOCKED -> nimazEmptyStateItem(listState) {
                            NimazEmptyState(
                                title = title,
                                message = stringResource(R.string.qaida_lesson_locked_open),
                                icon = Icons.Default.Lock,
                                iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                                actionLabel = stringResource(R.string.qaida_back_journey),
                                onAction = onNavigateBack,
                                modifier = Modifier.padding(horizontal = NimazLayout.ScreenGutter),
                            )
                        }

                        else -> {
                            item(key = "progress") {
                                LessonHeader(
                                    read = completed.count { id -> cells.any { it.id == id } },
                                    total = cells.size,
                                    reviewText = review?.let { r ->
                                        when {
                                            r.earned -> stringResource(R.string.qaida_review_earned)
                                            r.open -> stringResource(R.string.qaida_review_progress, r.reviewedCells.coerceAtMost(r.neededCells), r.neededCells)
                                            else -> stringResource(R.string.qaida_review_tomorrow)
                                        }
                                    },
                                )
                            }
                            item(key = "key") {
                                QaidaColourKey(
                                    marks = remember(lesson) { QaidaMarks.taughtIn(cells.map { it.highlightGroup }) },
                                    modifier = Modifier.padding(horizontal = NimazLayout.ScreenGutter),
                                )
                            }
                            if (download.loading || download.failed || audio.error != null) item(key = "audio") {
                                AudioStatus(
                                    loading = download.loading, completed = download.completed, total = download.total,
                                    failed = download.failed, playbackFailed = audio.error != null,
                                    onRetry = { viewModel.onEvent(QaidaReaderEvent.RetryAudio) },
                                )
                            }
                            qaidaLessonLines(
                                lines = lesson.lines,
                                state = QaidaLinesState(
                                    selectedCellId = openCellId,
                                    playingCellId = playing?.id,
                                    completedCellIds = completed,
                                    showTransliteration = settings.showTransliteration,
                                    audioReady = download.ready,
                                ),
                                onCellTap = ::openAt,
                                onPlayLine = { viewModel.onEvent(QaidaReaderEvent.PlayLine(it)) },
                                instruction = { qaidaLineInstruction(it) },
                            )
                        }
                    }
                }
            }
        }

        celebration?.takeIf { it.lessonId == activeId }?.let { moment ->
            val next = course?.lessons?.firstOrNull { it.lesson.id == moment.nextLessonId }
            QaidaCelebrationOverlay(
                visible = true,
                stars = moment.stars,
                lessonTitle = lesson?.let { qaidaLessonTitle(it.lesson) } ?: "",
                unlockedTitle = if (moment.reviewed) null else next?.let { qaidaLessonTitle(it.lesson) },
                note = if (moment.reviewed) stringResource(R.string.qaida_celebrate_reviewed)
                else pluralStringResource(R.plurals.qaida_celebrate_read, moment.cellsRead, moment.cellsRead) + "\n" +
                    stringResource(R.string.qaida_celebrate_come_back),
                onNext = moment.nextLessonId?.takeIf { !moment.reviewed }?.let { nextId ->
                    {
                        viewModel.onEvent(QaidaReaderEvent.DismissCelebration)
                        openCellId = null
                        onOpenLesson(nextId)
                    }
                },
                onMap = {
                    viewModel.onEvent(QaidaReaderEvent.DismissCelebration)
                    onNavigateBack()
                },
            )
        }
    }

    if (openCell != null) {
        val index = cells.indexOf(openCell)
        NimazBottomSheet(
            onDismissRequest = { openAt(null) },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            QaidaCellSheet(
                cell = openCell,
                letter = letters.firstOrNull { it.id == openCell.letterId },
                showTransliteration = settings.showTransliteration,
                audioReady = download.ready,
                isPlaying = audio.isPlaying && playing?.id == openCell.id,
                isRead = openCell.id in completed,
                hasPrevious = index > 0,
                hasNext = index < cells.lastIndex,
                onPrevious = { openAt(cells.getOrNull(index - 1)) },
                onNext = { openAt(cells.getOrNull(index + 1)) },
                onPlay = { viewModel.onEvent(QaidaReaderEvent.CellTapped(openCell)) },
                onStop = { viewModel.onEvent(QaidaReaderEvent.StopAudio) },
                onReadIt = {
                    viewModel.onEvent(QaidaReaderEvent.PractisedCell(openCell))
                    // On to the next sound; the last one closes the sheet.
                    openAt(cells.getOrNull(index + 1))
                },
                onOpenLetter = { openLetterId = it.id },
            )
        }
    }

    letters.firstOrNull { it.id == openLetterId }?.let { letter: QaidaLetter ->
        NimazBottomSheet(
            onDismissRequest = { openLetterId = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            contentPadding = PaddingValues(0.dp),
        ) {
            QaidaLetterDetailSheet(
                letter = letter,
                audioAvailable = download.ready,
                onPlay = { viewModel.onEvent(QaidaReaderEvent.PlayLetter(it)) },
            )
        }
    }

    if (settingsOpen) {
        QaidaSettingsSheet(onDismiss = { settingsOpen = false }, viewModel = viewModel, onJourneyReset = onNavigateBack)
    }
}

/** The items above the first line: progress, then the colour key (and the audio status). */
private const val HEADER_ITEMS = 2

@Composable
private fun LessonHeader(read: Int, total: Int, reviewText: String?) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = NimazLayout.ScreenGutter),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        NimazProgressTrack(if (total == 0) 0f else read.toFloat() / total, Modifier.fillMaxWidth())
        Text(
            text = pluralStringResource(R.plurals.qaida_sounds_read, total, read, total),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (reviewText != null) {
            NimazBanner(
                title = reviewText,
                variant = NimazBannerVariant.INFO,
                density = NimazBannerDensity.INLINE,
                icon = Icons.Default.Star,
                maxTitleLines = Int.MAX_VALUE,
            )
        }
    }
}

/** Only shown while recordings are downloading or have failed: a lesson without any is normal. */
@Composable
private fun AudioStatus(
    loading: Boolean,
    completed: Int,
    total: Int,
    failed: Boolean,
    playbackFailed: Boolean,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = NimazLayout.ScreenGutter),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (loading) {
            NimazBanner(
                title = stringResource(R.string.qaida_download_progress, completed, total),
                variant = NimazBannerVariant.INFO, density = NimazBannerDensity.INLINE,
                isLoading = true, maxTitleLines = Int.MAX_VALUE,
            )
            NimazProgressTrack(if (total == 0) 0f else completed.toFloat() / total, Modifier.fillMaxWidth())
        }
        if (failed) {
            NimazBanner(
                title = stringResource(R.string.qaida_audio_failed),
                variant = NimazBannerVariant.ERROR, density = NimazBannerDensity.INLINE,
                maxTitleLines = Int.MAX_VALUE,
            )
            NimazButton(stringResource(R.string.qaida_retry_audio), onRetry, fullWidth = true,
                variant = com.arshadshah.nimaz.presentation.components.atoms.NimazButtonVariant.QUIET)
        }
        if (playbackFailed) {
            NimazBanner(
                title = stringResource(R.string.qaida_playback_failed),
                variant = NimazBannerVariant.ERROR, density = NimazBannerDensity.INLINE,
                maxTitleLines = Int.MAX_VALUE,
            )
        }
    }
}
