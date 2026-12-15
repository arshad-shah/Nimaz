package com.arshadshah.nimaz.presentation.screens.quran

import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import com.arshadshah.nimaz.presentation.components.organisms.NimazBackTopAppBar
import android.content.res.Configuration
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import com.arshadshah.nimaz.domain.reading.VisibleAyah
import com.arshadshah.nimaz.domain.reading.QuranReadingDetector
import kotlinx.coroutines.flow.distinctUntilChangedBy
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.Lifecycle
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import com.arshadshah.nimaz.presentation.components.organisms.NimazMenuAction
import com.arshadshah.nimaz.presentation.components.organisms.NimazOverflowMenu
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.core.navigation.ScreenTags
import com.arshadshah.nimaz.core.share.ContentShareManager
import com.arshadshah.nimaz.core.share.Shareables
import com.arshadshah.nimaz.domain.model.Ayah
import com.arshadshah.nimaz.domain.model.AyahReference
import com.arshadshah.nimaz.domain.model.MushafLineType
import com.arshadshah.nimaz.domain.model.MushafPageLayout
import com.arshadshah.nimaz.domain.model.MushafScript
import com.arshadshah.nimaz.domain.model.RecitationRepeat
import com.arshadshah.nimaz.domain.model.RecitationSpeed
import com.arshadshah.nimaz.domain.model.Surah
import com.arshadshah.nimaz.presentation.components.atoms.NimazFab
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazProgressPill
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcons
import com.arshadshah.nimaz.presentation.components.atoms.NimazPager
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.atoms.PageSurahSeparator
import com.arshadshah.nimaz.presentation.components.atoms.rememberNimazPagerState
import com.arshadshah.nimaz.presentation.components.molecules.AudioBottomBar
import com.arshadshah.nimaz.presentation.components.molecules.AyahActionSheet
import com.arshadshah.nimaz.presentation.components.molecules.AyahSheetActions
import com.arshadshah.nimaz.presentation.components.molecules.ayahMarkersOf
import com.arshadshah.nimaz.presentation.components.molecules.NimazDropdownChoiceList
import com.arshadshah.nimaz.presentation.components.molecules.NimazDropdownChoiceRow
import com.arshadshah.nimaz.presentation.components.molecules.NimazDropdownMenu
import com.arshadshah.nimaz.presentation.components.molecules.NimazLoadingState
import com.arshadshah.nimaz.presentation.components.molecules.NoteEditorSheet
import com.arshadshah.nimaz.presentation.components.molecules.NimazReaderPositionRow
import com.arshadshah.nimaz.presentation.components.molecules.ReaderGoToSheet
import com.arshadshah.nimaz.presentation.components.molecules.RecitationNowPlaying
import com.arshadshah.nimaz.presentation.components.molecules.RecitationSheet
import com.arshadshah.nimaz.presentation.components.molecules.SurahHeading
import com.arshadshah.nimaz.presentation.components.molecules.SurahHeadingBasmalah
import com.arshadshah.nimaz.presentation.components.organisms.AyahItem
import com.arshadshah.nimaz.presentation.components.organisms.MushafLinePage
import com.arshadshah.nimaz.presentation.components.organisms.MushafPage
import com.arshadshah.nimaz.presentation.components.organisms.PassageHeading
import com.arshadshah.nimaz.presentation.components.organisms.TajweedLegendSheet
import com.arshadshah.nimaz.presentation.components.organisms.AyahTranslationBottomSheet
import com.arshadshah.nimaz.presentation.components.organisms.MushafAyahActions
import com.arshadshah.nimaz.presentation.components.organisms.copyAyahToClipboard
import com.arshadshah.nimaz.presentation.components.organisms.dismissAyahPopupOnTouch
import com.arshadshah.nimaz.presentation.components.organisms.rememberMushafAyahActionsState
import com.arshadshah.nimaz.presentation.components.organisms.rememberMushafPopupHost
import com.arshadshah.nimaz.presentation.components.organisms.showsTranslationButton
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranReaderEvent
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranRecitationEvent
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranReaderUiState
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranReaderViewModel
import com.arshadshah.nimaz.presentation.viewmodel.quran.ReadingMode
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.arshadshah.nimaz.domain.model.KhatamConstants
import com.arshadshah.nimaz.domain.model.QuranCoordinates
import com.arshadshah.nimaz.presentation.components.atoms.QuranOrnamentalDivider
import com.arshadshah.nimaz.presentation.foundation.reader.onUnconsumedTap
import com.arshadshah.nimaz.presentation.foundation.reader.rememberNimazCollapseOnScroll
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.viewmodel.quran.ReaderGoToEvent
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox
import com.arshadshah.nimaz.presentation.components.atoms.NimazVerticalDivider

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuranReaderScreen(
    surahNumber: Int? = null,
    juzNumber: Int? = null,
    pageNumber: Int? = null,
    initialAyahNumber: Int = 1,
    onNavigateBack: () -> Unit,
    onNavigateToQuranSettings: () -> Unit = {},
    onNavigateToTafseer: (surahNumber: Int, ayahNumber: Int) -> Unit = { _, _ -> },
    onNavigateToPassages: (surahNumber: Int, currentAyah: Int) -> Unit = { _, _ -> },
    /**
     * The subject index. [surahNumber] is the surah on screen when there is one, and the
     * destination is that surah's own subjects; null in page and juz mode before the layout
     * has resolved a surah, where the only honest answer is the whole index.
     */
    onNavigateToSubjects: (surahNumber: Int?) -> Unit = {},
    onNavigateToNextSurah: (Int) -> Unit = {},
    /**
     * Open the surah reader at a verse — where Go to, or a page arrow, lands in a surah other
     * than the one on screen. Surah mode only; juz mode loads the juz instead.
     */
    onNavigateToAyah: (surahNumber: Int, ayahNumber: Int) -> Unit = { _, _ -> },
    onNavigateToReciters: () -> Unit = {},
    /** The active khatam, opened from the top bar's progress pill. */
    onNavigateToKhatam: (khatamId: Long) -> Unit = {},
    onPageModeChanged: (Boolean) -> Unit = {},
    viewModel: QuranReaderViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val state by viewModel.readerState.collectAsStateWithLifecycle()
    val audioState by viewModel.audioState.collectAsStateWithLifecycle()
    val surahByNumber = remember(state.surahs) { state.surahs.associateBy { it.number } }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var usePageView by rememberSaveable { mutableStateOf(false) }
    var showTajweedLegend by remember { mutableStateOf(false) }
    // Each sheet's verse is held as its global id in rememberSaveable — not the Ayah itself in
    // plain remember, which was dropped by a rotation and closed the sheet, taking a half-written
    // note with it (#741). The id is resolved back to an Ayah below, once the lists exist.
    //
    // The verse the ayah sheet is acting on, or null when it is closed. State, not navigation:
    // the sheet is raised over the reader and must leave the reading position exactly as it is.
    var sheetAyahId by rememberSaveable { mutableStateOf<Int?>(null) }
    // The verse whose translation sheet is open — reached from the verse sheet in Mushaf view,
    // where the translation is not already on the page.
    var translationAyahId by rememberSaveable { mutableStateOf<Int?>(null) }
    // The verse list's popup: the same five actions the Mushaf page offers, anchored at the
    // verse tapped. Its own state rather than a page's, since the list has no pages.
    val listPopup = rememberMushafAyahActionsState()
    val listPopupHost = rememberMushafPopupHost(listPopup)
    // The verse whose note is being written, or null when the editor is closed.
    var noteAyahId by rememberSaveable { mutableStateOf<Int?>(null) }
    var showRecitationSheet by remember { mutableStateOf(false) }
    // The position row folds to a line while the reader reads on, and comes back on the way up.
    val positionRow = rememberNimazCollapseOnScroll()
    // A Go to target in a juz that is still loading: scrolled to once its verses arrive.
    var pendingGoToAyahId by rememberSaveable { mutableStateOf<Int?>(null) }
    val copiedMessage = stringResource(R.string.ayah_copied_to_clipboard)
    val snackbarHostState = remember { SnackbarHostState() }
    val pageUnmarkedMessage = stringResource(R.string.quran_page_marked_unread)
    val undoLabel = stringResource(R.string.undo)
    // A verse the recitation could not load (#714). The stream reports it rather than dropping
    // it in silence: skipped, or stopped on it until play is pressed again. Keyed on the
    // occurrence so the same verse failing twice is said twice.
    val failedAyah = audioState.failedAyah
    val failedAyahMessage = failedAyah?.let {
        stringResource(
            if (it.skipped) R.string.quran_audio_verse_skipped else R.string.quran_audio_verse_failed,
            it.ayahNumber,
        )
    }
    // Seeded with the failure already in the state, so coming back to the reader does not
    // replay a snackbar about a verse that failed before it was opened.
    var lastAnnouncedFailure by rememberSaveable { mutableIntStateOf(failedAyah?.occurrence ?: 0) }
    LaunchedEffect(failedAyah?.occurrence) {
        val occurrence = failedAyah?.occurrence ?: return@LaunchedEffect
        if (occurrence <= lastAnnouncedFailure || failedAyahMessage == null) return@LaunchedEffect
        lastAnnouncedFailure = occurrence
        snackbarHostState.showSnackbar(failedAyahMessage)
    }
    var savedListIndex by rememberSaveable { mutableIntStateOf(0) }
    var savedListOffset by rememberSaveable { mutableIntStateOf(0) }
    var pendingScrollRestore by rememberSaveable { mutableStateOf(false) }

    // Notify parent when page mode changes (for adaptive layout to collapse side panel)
    val isInPageMode = state.readingMode == ReadingMode.PAGE || usePageView
    LaunchedEffect(isInPageMode) {
        onPageModeChanged(isInPageMode)
    }

    // Keep screen on based on settings
    DisposableEffect(state.keepScreenOn) {
        val window = (context as? ComponentActivity)?.window
        if (state.keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Save reading position when leaving the screen
    DisposableEffect(Unit) {
        onDispose {
            viewModel.onEvent(QuranReaderEvent.ReaderPaused)
            val ayahs = when (state.readingMode) {
                ReadingMode.SURAH -> state.surahWithAyahs?.ayahs ?: emptyList()
                ReadingMode.JUZ, ReadingMode.PAGE -> state.ayahs
            }
            if (ayahs.isNotEmpty()) {
                val idx = ayahIndexForListItem(
                    itemIndex = listState.firstVisibleItemIndex,
                    readingMode = state.readingMode,
                    hasBanner = state.surahWithAyahs != null,
                    ayahCount = ayahs.size,
                )
                val ayah = ayahs[idx]
                viewModel.onEvent(
                    QuranReaderEvent.UpdateReadingPosition(
                        surah = ayah.surahNumber,
                        ayah = ayah.numberInSurah,
                        page = ayah.page,
                        juz = ayah.juz,
                        // Leaving: the view model's wait-until-settled would be cancelled with it.
                        saveNow = true,
                    )
                )
            }
        }
    }

    // Load based on which param is provided
    LaunchedEffect(surahNumber, juzNumber, pageNumber) {
        when {
            juzNumber != null -> viewModel.onEvent(QuranReaderEvent.LoadJuz(juzNumber))
            pageNumber != null -> viewModel.onEvent(QuranReaderEvent.LoadPage(pageNumber))
            surahNumber != null -> viewModel.onEvent(QuranReaderEvent.LoadSurah(surahNumber))
        }
    }

    // Save position when entering page view, restore data when leaving.
    //
    // Only on a real toggle. A LaunchedEffect also runs on every new composition — back from
    // Tafseer or Settings, a rotation — and usePageView is restored as false there, so this used
    // to take each of those for "just left Mushaf view": it reloaded the surah and then
    // "restored" a list position never saved, throwing the reader to the top (#702).
    var lastPageView by rememberSaveable { mutableStateOf(usePageView) }
    LaunchedEffect(usePageView) {
        if (usePageView == lastPageView) return@LaunchedEffect
        lastPageView = usePageView
        if (usePageView) {
            savedListIndex = listState.firstVisibleItemIndex
            savedListOffset = listState.firstVisibleItemScrollOffset
        } else {
            pendingScrollRestore = true
            when {
                surahNumber != null -> viewModel.onEvent(QuranReaderEvent.LoadSurah(surahNumber))
                juzNumber != null -> viewModel.onEvent(QuranReaderEvent.LoadJuz(juzNumber))
            }
        }
    }

    // Restore scroll position after data reloads
    LaunchedEffect(pendingScrollRestore, state.isLoading) {
        if (pendingScrollRestore && !state.isLoading && !usePageView) {
            listState.scrollToItem(savedListIndex, savedListOffset)
            pendingScrollRestore = false
        }
    }

    // Track reading position (all modes: SURAH, JUZ, PAGE)
    val currentAyahIndex by remember {
        derivedStateOf { listState.firstVisibleItemIndex }
    }

    LaunchedEffect(currentAyahIndex, state.readingMode) {
        val ayahs = when (state.readingMode) {
            ReadingMode.SURAH -> state.surahWithAyahs?.ayahs ?: return@LaunchedEffect
            ReadingMode.JUZ, ReadingMode.PAGE -> state.ayahs
        }
        if (ayahs.isEmpty()) return@LaunchedEffect

        val ayahIdx = ayahIndexForListItem(
            itemIndex = currentAyahIndex,
            readingMode = state.readingMode,
            hasBanner = state.surahWithAyahs != null,
            ayahCount = ayahs.size,
        )
        val ayah = ayahs[ayahIdx]

        viewModel.onEvent(
            QuranReaderEvent.UpdateReadingPosition(
                surah = ayah.surahNumber,
                ayah = ayah.numberInSurah,
                page = ayah.page,
                juz = ayah.juz
            )
        )
    }

    // Scroll to initial ayah when content first loads (for search/bookmarks/favorites navigation)
    //
    // Once per surah and verse asked for. It used to be keyed on the surah's data alone, which
    // changes on every bookmark, favourite and note — so bookmarking verse 40 after opening at 10
    // threw the reader back to 10.
    var initialScrollDoneFor by rememberSaveable { mutableStateOf<String?>(null) }
    val loadedSurahNumber = state.surahWithAyahs?.surah?.number
    LaunchedEffect(loadedSurahNumber, initialAyahNumber) {
        if (initialAyahNumber > 1 && state.readingMode == ReadingMode.SURAH) {
            val ayahs = state.surahWithAyahs?.ayahs ?: return@LaunchedEffect
            val key = "$loadedSurahNumber:$initialAyahNumber"
            if (initialScrollDoneFor == key) return@LaunchedEffect
            val idx = ayahs.indexOfFirst { it.numberInSurah == initialAyahNumber }
            if (idx >= 0) {
                initialScrollDoneFor = key
                listState.animateScrollToItem(idx + 1) // +1 for banner
            }
        }
    }

    // No longer force list view when khatam is active - page view now supports khatam via bottom sheet

    val favoriteAyahIds = state.favoriteAyahIds

    val displayAyahs = when (state.readingMode) {
        ReadingMode.SURAH -> state.surahWithAyahs?.ayahs ?: emptyList()
        ReadingMode.JUZ, ReadingMode.PAGE -> state.ayahs
    }

    // Full-ayah lookup (by global id) used to resolve translation/copy/share content for a
    // 16-line word/page — best-effort from the Madani page cache; 6/7 makes the ayah source
    // fully script-aware.
    val ayahById = remember(state.pageCache) {
        state.pageCache.values.flatten().associateBy { it.id }
    }

    // The open sheets' verses, re-read from the lists on screen: the verse list first, so a
    // sheet shows a bookmark toggled a moment before, then the Mushaf page cache.
    fun ayahFor(id: Int?): Ayah? =
        id?.let { ayahId -> displayAyahs.firstOrNull { it.id == ayahId } ?: ayahById[ayahId] }
    val sheetAyah = ayahFor(sheetAyahId)
    val translationAyah = ayahFor(translationAyahId)
    val noteAyah = ayahFor(noteAyahId)

    val headerTitle = when (state.readingMode) {
        ReadingMode.SURAH -> state.surahWithAyahs?.surah?.nameEnglish ?: ""
        ReadingMode.JUZ -> state.title
        ReadingMode.PAGE -> stringResource(R.string.al_quran)
    }
    val headerSubtitle = when (state.readingMode) {
        ReadingMode.PAGE -> ""
        else -> state.subtitle
    }
    val headerLoading = state.isLoading && state.readingMode != ReadingMode.PAGE

    // Page mode state — HorizontalPager with RTL layout so swipe-left = next page.
    // Page count follows the active Mushaf edition, taken from its derived page ranges
    // rather than the count declared on the enum (#270, #325).
    val totalPages = state.totalPages

    // Dual-page mode: tablet (sw >= 600dp) in landscape orientation
    val configuration = LocalConfiguration.current
    val isDualPageMode = configuration.smallestScreenWidthDp >= 600
            && configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    // In dual mode: one spread per two pages (spread i → right page = 2i+1, left page = 2i+2)
    val pagerPageCount = if (isDualPageMode) (totalPages + 1) / 2 else totalPages

    // Stable initial page — computed once when entering page view.
    //
    // The verse at the top of the list, not the surah's first: switching to the mushaf at 2:255
    // used to open page 2 rather than page 42. Its page comes from the edition on screen, with
    // the Madani page as the fallback while that edition's ranges load.
    val initialPageForPager = remember(state.readingMode, usePageView) {
        when {
            state.readingMode == ReadingMode.PAGE && pageNumber != null -> pageNumber
            usePageView && displayAyahs.isNotEmpty() -> {
                val atTop = displayAyahs[
                    ayahIndexForListItem(
                        itemIndex = listState.firstVisibleItemIndex,
                        readingMode = state.readingMode,
                        hasBanner = state.surahWithAyahs != null,
                        ayahCount = displayAyahs.size,
                    )
                ]
                state.pagination.pageForAyah(atTop.id)
                    ?: atTop.page.takeIf { state.mushafScript == MushafScript.MADANI }
                    ?: displayAyahs.first().page
            }
            else -> null
        }
    }

    // pagerState uses 0-based index
    val pagerState = if (initialPageForPager != null) {
        val initialIndex = if (isDualPageMode) {
            (initialPageForPager - 1) / 2 // spread index
        } else {
            initialPageForPager - 1
        }
        rememberNimazPagerState(
            initialPage = initialIndex,
            pageCount = { pagerPageCount }
        )
    } else {
        null
    }

    // Scroll pager when pageNumber changes (e.g. external navigation, bookmark, search)
    pagerState?.let { ps ->
        LaunchedEffect(pageNumber, isDualPageMode) {
            if (pageNumber != null) {
                val targetIndex = if (isDualPageMode) {
                    (pageNumber - 1) / 2
                } else {
                    pageNumber - 1
                }
                if (ps.currentPage != targetIndex) {
                    ps.animateScrollToPage(targetIndex)
                }
            }
        }
    }

    // Follow along: keep the verse being recited on screen.
    //
    // Gated on the toggle now, rather than always on. Scrolling the page out from under someone
    // who started audio and then went to read something else is the reader arguing with them;
    // the highlight alone still says where the recitation is. In mushaf mode this turns the
    // page, which the list-only version could not do at all.
    //
    // Keyed on what the target is *resolved from* as well, not only on the verse: when playback
    // starts before the page ranges or the verse list have loaded, the first run finds nothing,
    // and without these keys it never ran again until the next verse.
    val followPagination = state.pagination
    LaunchedEffect(
        audioState.currentAyahId,
        audioState.followAlong,
        audioState.isActive,
        followPagination,
        displayAyahs,
        pagerState,
        isDualPageMode,
    ) {
        if (!audioState.isActive || audioState.currentAyahId <= 0 || !audioState.followAlong) {
            return@LaunchedEffect
        }
        if (usePageView || state.readingMode == ReadingMode.PAGE) {
            // Mushaf mode: turn to the page the verse is printed on *in the edition on screen*.
            // `Ayah.page` is the Madani page; in the 16-line edition the same verse sits on a
            // different page, so turning by it landed on the wrong page and the highlight was
            // nowhere to be seen. The active pagination knows the right one; `Ayah.page` is only
            // the fallback for an edition whose ranges have not loaded.
            val ayahId = audioState.currentAyahId
            val targetPage = followPagination.pageForAyah(ayahId)
                ?: (ayahById[ayahId] ?: displayAyahs.firstOrNull { it.id == ayahId })
                    ?.page
                    ?.takeIf { state.mushafScript == MushafScript.MADANI }
                ?: return@LaunchedEffect
            pagerState?.let { ps ->
                val targetIndex =
                    if (isDualPageMode) (targetPage - 1) / 2 else targetPage - 1
                if (ps.currentPage != targetIndex) ps.animateScrollToPage(targetIndex)
            }
        } else {
            val idx = displayAyahs.indexOfFirst { it.id == audioState.currentAyahId }
            // The banner is item 0 in surah mode only; juz mode has none, so "+1" there put
            // the verse *after* the recited one at the top of the screen.
            val bannerOffset =
                if (state.readingMode == ReadingMode.SURAH && state.surahWithAyahs != null) 1 else 0
            if (idx >= 0) listState.animateScrollToItem(idx + bannerOffset)
        }
    }

    // Follow the recitation across a surah boundary.
    //
    // Continuous playback rolls on into the next surah when one ends (QuranAudioManager's
    // `nextSurahToPlay`), and the reader did not roll with it: the recitation moved to Maryam
    // while the screen stayed on the whole of Al-Kahf, so anyone actually looking at the app was
    // left reading verses nobody was reciting any more. `onNavigateToNextSurah` is the same hop
    // the khatam action takes — a real navigation, so the route argument moves too and the
    // reader survives a rotation on the surah it is showing.
    val openSurahNumber = state.surahWithAyahs?.surah?.number
    LaunchedEffect(
        audioState.currentSurahNumber,
        audioState.isActive,
        openSurahNumber,
        state.readingMode,
        usePageView,
    ) {
        surahToFollowRecitationInto(
            readingMode = state.readingMode,
            inPageView = usePageView,
            openSurah = openSurahNumber,
            isAudioActive = audioState.isActive,
            recitedSurah = audioState.currentSurahNumber,
        )?.let(onNavigateToNextSurah)
    }

    // Load page(s) when pager settles
    pagerState?.let { ps ->
        val settledIndex = ps.settledPage
        LaunchedEffect(settledIndex, isDualPageMode) {
            if (isDualPageMode) {
                val rightPage = settledIndex * 2 + 1 // lower page number (right side)
                val leftPage = settledIndex * 2 + 2  // higher page number (left side)
                if (rightPage in 1..totalPages) {
                    viewModel.onEvent(QuranReaderEvent.LoadPage(rightPage))
                }
                if (leftPage in 1..totalPages) {
                    viewModel.onEvent(QuranReaderEvent.LoadPage(leftPage))
                }
            } else {
                val settledPage = settledIndex + 1
                if (settledPage in 1..totalPages) {
                    viewModel.onEvent(QuranReaderEvent.LoadPage(settledPage))
                }
            }
        }
    }

    // What the player is about, worked out once for the bar and for the recitation sheet.
    // In page mode, use current page's ayahs for audio playback. In 16-line mode the
    // pager index is an IndoPak page number (1-548) — an unrelated scheme from the
    // Madani-keyed pageCache (populated via QuranReaderEvent.LoadPage) — so it must be
    // resolved from the IndoPak layout cache instead, or the bar shows/plays the wrong
    // ayah (#280 review).
    val currentPageAyahsForAudio = if (pagerState != null) {
        val currentQuranPageForAudio = if (isDualPageMode) {
            pagerState.settledPage * 2 + 1 // right page of current spread
        } else {
            pagerState.settledPage + 1
        }
        if (state.useLineAccurateLayout) {
            state.mushafPageLayoutCache[currentQuranPageForAudio]
                ?.let { buildOrderedPageAyahsFromLayout(it, ayahById) }
                ?: displayAyahs
        } else {
            state.pageCache[currentQuranPageForAudio] ?: displayAyahs
        }
    } else {
        displayAyahs
    }

    // When audio is active, the bar should track the highlighted (audible)
    // ayah — sourced from audioState so it matches the highlight without
    // depending on the auto-scroll animation settling. Scroll position is
    // only the right source for "play from here" before playback starts.
    val playingAyah = if (audioState.isActive && audioState.currentAyahId > 0) {
        displayAyahs.find { it.id == audioState.currentAyahId }
    } else null

    // The Qur'an reading log: report the verses on screen, in reading order, whenever they change.
    // Which of them were *read* is the detector's decision (time on screen, in the foreground), not
    // this one's — a verse that scrolls past is reported and then never credited.
    val readingLogAyahs by rememberUpdatedState(
        newValue = {
            if (pagerState != null) {
                val rightPage = if (isDualPageMode) pagerState.settledPage * 2 + 1 else pagerState.settledPage + 1
                val pages = if (isDualPageMode) listOf(rightPage, rightPage + 1) else listOf(rightPage)
                pages.flatMap { page ->
                    if (state.useLineAccurateLayout) {
                        state.mushafPageLayoutCache[page]
                            ?.let { buildOrderedPageAyahsFromLayout(it, ayahById) }
                            .orEmpty()
                    } else {
                        state.pageCache[page].orEmpty()
                    }
                }
            } else {
                readingLogVisibleListAyahs(listState.layoutInfo, displayAyahs)
            }
        }
    )
    LaunchedEffect(Unit) {
        snapshotFlow { readingLogAyahs() }
            .distinctUntilChangedBy { ayahs -> ayahs.map { it.id } }
            .collect { ayahs ->
                viewModel.onEvent(QuranReaderEvent.VisibleAyahsChanged(ayahs.map { it.toVisibleAyah() }))
            }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { viewModel.onEvent(QuranReaderEvent.ReaderPaused) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onEvent(QuranReaderEvent.ReaderResumed) }

    val currentReaderAyah = playingAyah ?: when {
        pagerState != null -> currentPageAyahsForAudio.firstOrNull()
        displayAyahs.isNotEmpty() -> displayAyahs[
            ayahIndexForListItem(
                itemIndex = listState.firstVisibleItemIndex,
                readingMode = state.readingMode,
                hasBanner = state.surahWithAyahs != null,
                ayahCount = displayAyahs.size,
            )
        ]

        else -> null
    }

    // While audio is active the bar describes the **recitation**, not the reader. Open
    // surah 15 with surah 2 playing and `displayAyahs` no longer contains the recited
    // verse, so `playingAyah` is null and the bar fell back to the reader's position —
    // it kept playing Al-Baqarah while announcing Al-Hijr. `audioState` knows which
    // surah and how far in whether or not that verse is on screen.
    val audioSurah = audioState.currentSurahNumber
        .takeIf { audioState.isActive && it > 0 }
        ?.let { surahByNumber[it] }

    val readerSurah = audioSurah
        ?: currentReaderAyah?.let { surahByNumber[it.surahNumber] }
    val readerSurahName = readerSurah?.nameEnglish
        ?: audioState.currentTitle.takeIf { audioState.isActive && it.isNotBlank() }
        ?: state.surahWithAyahs?.surah?.nameEnglish
        ?: ""
    val readerTotalAyahs = when {
        audioSurah != null -> audioSurah.ayahCount
        audioState.isActive && audioState.totalAyahs > 0 -> audioState.totalAyahs
        else -> readerSurah?.ayahCount ?: 0
    }

    // The recited verse where it is resolvable, the playlist's own index where it is not — a
    // verse from another surah is not in `displayAyahs` to look up.
    val playerAyahInSurah = playingAyah?.numberInSurah
        ?: audioState.currentAyahIndex.takeIf { audioState.isActive }?.plus(1)
        ?: currentReaderAyah?.numberInSurah ?: 0
    // Page and juz only for a verse actually in hand: guessing them for an off-screen verse
    // would be inventing a coordinate.
    val playerPage = (playingAyah ?: currentReaderAyah.takeIf { !audioState.isActive })?.page ?: 0
    val playerJuz = (playingAyah ?: currentReaderAyah.takeIf { !audioState.isActive })?.juz ?: 0
    val onPlayerPlayClick: () -> Unit = {
        if (audioState.isPlaying) {
            viewModel.onEvent(QuranRecitationEvent.PauseAudio)
        } else if (audioState.isActive && !audioState.isPreparing) {
            viewModel.onEvent(QuranRecitationEvent.ResumeAudio)
        } else if (!audioState.isPreparing && currentReaderAyah != null) {
            // Start audio from the currently displayed ayah, not the
            // surah's first — preserves the reader's context.
            viewModel.onEvent(
                QuranReaderEvent.PlayAyahAudio(
                    ayahGlobalId = currentReaderAyah.id,
                    surahNumber = currentReaderAyah.surahNumber,
                    ayahNumber = currentReaderAyah.numberInSurah
                )
            )
        }
    }

    // Only offered where switching is meaningful: dedicated page mode has nothing to toggle to.
    val canToggleView = usePageView ||
            state.readingMode == ReadingMode.SURAH ||
            state.readingMode == ReadingMode.JUZ
    val passagesLabel = stringResource(R.string.surah_info_passages)
    val subjectsSurah = state.surahWithAyahs?.surah?.number
    // Scoped to the surah on screen where there is one, and labelled as such. "Topics" opening
    // the whole index from inside a surah was the reader asking a question about these verses
    // and being handed the table of contents for all 114.
    val subjectsLabel = if (subjectsSurah != null) {
        stringResource(R.string.surah_info_subjects)
    } else {
        stringResource(R.string.quran_topics_title)
    }
    val tajweedLabel = stringResource(R.string.tajweed_colour_guide)
    val settingsLabel = stringResource(R.string.cd_settings)
    val translationModeLabel = stringResource(R.string.reader_mode_translation)
    val mushafModeLabel = stringResource(R.string.reader_mode_mushaf)

    // ---- Where the reader is: the position row, its arrows, and Go to ----

    val coordinates = remember(state.surahs, state.pagination) {
        QuranCoordinates(state.surahs.sortedBy { it.number }.map { it.ayahCount }, state.pagination)
    }
    val inMushaf = pagerState != null && isInPageMode
    // The page(s) the pager has settled on, 1-based: the right-hand page of a spread first.
    val mushafRightPage = pagerState?.let {
        if (isDualPageMode) it.settledPage * 2 + 1 else it.settledPage + 1
    } ?: 1
    val mushafLeftPage = if (isDualPageMode) (mushafRightPage + 1).coerceAtMost(totalPages) else mushafRightPage
    // The verses on the settled page(s), for the khatam action.
    val mushafPageAyahs: List<Ayah> = when {
        !inMushaf -> emptyList()
        isDualPageMode -> state.pageCache[mushafRightPage].orEmpty() +
            state.pageCache[mushafLeftPage].orEmpty().takeIf { mushafLeftPage != mushafRightPage }.orEmpty()
        else -> state.pageCache[mushafRightPage] ?: displayAyahs.takeIf {
            displayAyahs.firstOrNull()?.page == mushafRightPage
        } ?: emptyList()
    }
    val listAnchorAyah = displayAyahs.getOrNull(
        ayahIndexForListItem(
            itemIndex = currentAyahIndex,
            readingMode = state.readingMode,
            hasBanner = state.surahWithAyahs != null,
            ayahCount = displayAyahs.size,
        )
    )
    val rowPosition: ReaderRowPosition? = if (inMushaf) {
        val first = state.pagination.rangeFor(mushafRightPage)?.minAyahId
        val last = state.pagination.rangeFor(mushafLeftPage)?.maxAyahId
        ReaderRowPosition(
            page = mushafRightPage,
            lastPage = mushafLeftPage,
            juz = first?.let(KhatamConstants::juzForAyahId) ?: state.pagination.juzForPage(mushafRightPage),
            // The surah the page ends in: the one a reader turning pages is reading on into.
            progress = last?.let { coordinates.locate(it) }
                ?.let { surahProgress(it.verse, it.verseCount) } ?: 0f,
            ayahId = first ?: 1,
        )
    } else {
        listAnchorAyah?.let { ayah ->
            ReaderRowPosition(
                page = state.pagination.pageForAyah(ayah.id) ?: ayah.page,
                lastPage = null,
                juz = ayah.juz,
                progress = surahProgress(
                    ayah.numberInSurah,
                    surahByNumber[ayah.surahNumber]?.ayahCount ?: ayah.numberInSurah,
                ),
                ayahId = ayah.id,
            )
        }
    }
    // The banner is item 0 in surah mode only, so a verse's row index shifts by one there.
    val listBannerOffset =
        if (state.readingMode == ReadingMode.SURAH && state.surahWithAyahs != null) 1 else 0
    // Move the reader to a verse: turn the Mushaf to its page, scroll the list to it when it is
    // loaded, and otherwise open what holds it — its juz in juz mode, its surah in surah mode.
    val goToAyah: (Int) -> Unit = { ayahId ->
        positionRow.expand()
        if (inMushaf && pagerState != null) {
            state.pagination.pageForAyah(ayahId)?.let { page ->
                val index = if (isDualPageMode) (page - 1) / 2 else page - 1
                coroutineScope.launch { pagerState.scrollToPage(index) }
            }
        } else {
            val index = displayAyahs.indexOfFirst { it.id == ayahId }
            when {
                index >= 0 -> coroutineScope.launch { listState.animateScrollToItem(index + listBannerOffset) }
                state.readingMode == ReadingMode.JUZ -> {
                    pendingGoToAyahId = ayahId
                    viewModel.onEvent(QuranReaderEvent.LoadJuz(KhatamConstants.juzForAyahId(ayahId) ?: 1))
                }
                else -> coordinates.locate(ayahId).let { onNavigateToAyah(it.surah, it.verse) }
            }
        }
    }
    LaunchedEffect(pendingGoToAyahId, displayAyahs) {
        val ayahId = pendingGoToAyahId ?: return@LaunchedEffect
        val index = displayAyahs.indexOfFirst { it.id == ayahId }
        if (index >= 0) {
            listState.scrollToItem(index + listBannerOffset)
            pendingGoToAyahId = null
        }
    }
    val stepPage: (Int) -> Unit = { delta ->
        if (inMushaf && pagerState != null) {
            coroutineScope.launch { pagerState.animateScrollToPage(pagerState.currentPage + delta) }
        } else {
            rowPosition?.let { goToAyah(coordinates.firstAyahOfPage(it.page + delta)) }
        }
    }
    // Switching between the list and the Mushaf shows the row again.
    LaunchedEffect(isInPageMode) { positionRow.expand() }

    // Mark the page(s) on screen read for the khatam — or unread, with Undo, since unticking is
    // the one that loses something; the same event again marks it read.
    val toggleMushafPageKhatam: (List<Ayah>) -> Unit = { pageAyahs ->
        val ids = pageAyahs.map { it.id }
        val wasRead = ids.all { it in state.khatamReadAyahIds }
        viewModel.onEvent(QuranReaderEvent.TogglePageKhatam(ids))
        if (wasRead) {
            coroutineScope.launch {
                val result = snackbarHostState.showSnackbar(
                    message = pageUnmarkedMessage,
                    actionLabel = undoLabel,
                    duration = SnackbarDuration.Short,
                )
                if (result == SnackbarResult.ActionPerformed) {
                    viewModel.onEvent(QuranReaderEvent.TogglePageKhatam(ids))
                }
            }
        }
    }

    NimazScreenScaffold(
        topBar = {
          BoxWithConstraints {
            // At 360dp and 1.3x text the khatam pill, the mode icon and ⋮ left the surah's name
            // as "T…". The bar gives the title room for six characters first: when it cannot,
            // the mode control moves into ⋮. The pill has no icon left to drop.
            val fit = readerTopBarFit(
                barWidth = maxWidth,
                title = headerTitle,
                khatamLabel = state.activeKhatamId?.let {
                    khatamPillLabel(state.khatamReadAyahIds.size)
                },
                hasModeIcon = canToggleView,
            )
            val modeInOverflow = canToggleView && fit != ReaderTopBarFit.Full
            NimazBackTopAppBar(
                title = headerTitle,
                // Where you are is said once, in the position row below, which is also the control
                // for changing it — so no subtitle here.
                titleLoading = headerLoading,
                onBackClick = onNavigateBack,
                actions = {
                    // Khatam progress: a pill that fills with teal as the khatam does, with the
                    // percentage on top, read by TalkBack as one phrase, that opens the khatam.
                    state.activeKhatamId?.let { khatamId ->
                        KhatamProgressBadge(
                            readAyahs = state.khatamReadAyahIds.size,
                            onClick = { onNavigateToKhatam(khatamId) },
                            // The group pads 2dp and each icon sits 12dp inside its 48dp button,
                            // so 12 + 2 puts the pill 14dp from the group's edge and 14dp from
                            // the next icon — the overflow icon's inset at the other end.
                            modifier = Modifier.padding(start = 12.dp, end = 2.dp),
                        )
                    }
                    var modeMenuExpanded by remember { mutableStateOf(false) }

                    // Reading mode gets its own control rather than a row buried in the
                    // overflow next to Passages and Settings — while the bar has room for it.
                    // Two modes, not three: the 16-line edition is a *script* (`MushafScript`,
                    // a persisted `SettingsQuran` preference that also changes the page count),
                    // not a view of the same page, so it stays in reader settings — putting it
                    // here would mean two places writing one preference. The icon shows the
                    // mode you are in, which nothing on the screen said before.
                    if (canToggleView && !modeInOverflow) {
                        NimazIconButton(
                            icon = if (usePageView) Icons.Default.AutoStories
                            else Icons.AutoMirrored.Filled.ViewList,
                            onClick = { modeMenuExpanded = true },
                            contentDescription = stringResource(R.string.reader_mode),
                            modifier = Modifier.testTag(ScreenTags.QuranReaderModeMenu),
                        )
                        NimazDropdownMenu(
                            expanded = modeMenuExpanded,
                            onDismissRequest = { modeMenuExpanded = false },
                        ) {
                            NimazDropdownChoiceList(items = listOf(false, true)) { page ->
                                NimazDropdownChoiceRow(
                                    text = if (page) mushafModeLabel else translationModeLabel,
                                    leadingIcon = if (page) Icons.Default.AutoStories
                                    else Icons.AutoMirrored.Filled.ViewList,
                                    selected = usePageView == page,
                                    onClick = {
                                        usePageView = page
                                        modeMenuExpanded = false
                                    },
                                )
                            }
                        }
                    }

                    // Reader controls collapsed into one overflow menu so the bar stays
                    // minimal and nothing floats over the Arabic text.
                    val overflow = buildList {
                        if (modeInOverflow) {
                            add(
                                NimazMenuAction(
                                    text = translationModeLabel,
                                    icon = Icons.AutoMirrored.Filled.ViewList,
                                    onClick = { usePageView = false },
                                    selected = !usePageView,
                                )
                            )
                            add(
                                NimazMenuAction(
                                    text = mushafModeLabel,
                                    icon = Icons.Default.AutoStories,
                                    onClick = { usePageView = true },
                                    selected = usePageView,
                                )
                            )
                        }
                        // The surah's table of contents, opened at the verse being read.
                        // Reachable here and not only from surah info, because "what is this
                        // passage about, and what comes next" is a question you have while
                        // reading, not one you back out to an info screen to ask.
                        val readingSurah = state.surahWithAyahs?.surah?.number
                        if (state.passages.isNotEmpty() && readingSurah != null) {
                            add(
                                NimazMenuAction(
                                    text = passagesLabel,
                                    icon = Icons.AutoMirrored.Filled.List,
                                    onClick = {
                                        val readingAyah = state.surahWithAyahs?.ayahs
                                            ?.getOrNull(
                                                ayahIndexForListItem(
                                                    itemIndex = currentAyahIndex,
                                                    readingMode = state.readingMode,
                                                    hasBanner = true,
                                                    ayahCount = state.surahWithAyahs?.ayahs?.size ?: 0,
                                                )
                                            )
                                            ?.numberInSurah
                                        onNavigateToPassages(readingSurah, readingAyah ?: 1)
                                    },
                                )
                            )
                        }
                        add(
                            NimazMenuAction(
                                text = subjectsLabel,
                                icon = Icons.Default.AccountTree,
                                onClick = { onNavigateToSubjects(subjectsSurah) },
                            )
                        )
                        if (state.showTajweed) {
                            add(
                                NimazMenuAction(
                                    text = tajweedLabel,
                                    icon = Icons.AutoMirrored.Filled.MenuBook,
                                    onClick = { showTajweedLegend = true },
                                )
                            )
                        }
                        add(
                            NimazMenuAction(
                                text = settingsLabel,
                                icon = Icons.Default.Settings,
                                onClick = onNavigateToQuranSettings,
                            )
                        )
                    }
                    NimazOverflowMenu(actions = overflow)
                },
            )
          }
        },
        bottomBar = {
            AudioBottomBar(
                isAudioActive = audioState.isActive,
                isPlaying = audioState.isPlaying,
                isDownloading = audioState.isDownloading,
                isPreparing = audioState.isPreparing,
                downloadProgress = audioState.downloadProgress,
                downloadedCount = audioState.downloadedCount,
                totalToDownload = audioState.totalToDownload,
                surahName = readerSurahName,
                currentAyahInSurah = playerAyahInSurah,
                totalAyahsInSurah = readerTotalAyahs,
                pageNumber = playerPage,
                juzNumber = playerJuz,
                onPlayClick = onPlayerPlayClick,
                positionMs = audioState.position,
                durationMs = audioState.duration,
                reciterName = audioState.reciterName,
                // Only named when it is not the default: a bar that says "1×" on every
                // screen is a bar that says nothing.
                speedLabel = audioState.speed
                    .takeIf { it != RecitationSpeed.DEFAULT }
                    ?.let { stringResource(R.string.recitation_speed_label, it.multiplier) },
                repeatLabel = when (val repeat = audioState.repeat) {
                    RecitationRepeat.Off -> null
                    is RecitationRepeat.Ayah -> stringResource(
                        R.string.recitation_repeat_summary_ayah, repeat.times
                    )

                    is RecitationRepeat.Range -> stringResource(
                        R.string.recitation_repeat_summary_range,
                        repeat.fromAyah,
                        repeat.toAyah
                    )

                    RecitationRepeat.Surah ->
                        stringResource(R.string.recitation_repeat_summary_surah)
                },
                repeatShort = when (val repeat = audioState.repeat) {
                    is RecitationRepeat.Ayah -> stringResource(
                        R.string.recitation_speed_label, repeat.times.toString()
                    )

                    is RecitationRepeat.Range -> stringResource(
                        R.string.surah_info_number_range, repeat.fromAyah, repeat.toAyah
                    )

                    else -> null
                },
                onSeek = { viewModel.onEvent(QuranRecitationEvent.SeekAudioTo(it)) },
                onNextAyah = { viewModel.onEvent(QuranRecitationEvent.NextAyahAudio) },
                onPreviousAyah = { viewModel.onEvent(QuranRecitationEvent.PreviousAyahAudio) },
                onExpand = { showRecitationSheet = true },
            )
        },
        floatingActionButton = {
            // Khatam bulk-completion action. Floated (rather than an item pinned to
            // the top of the list) so it stays reachable on long surahs without
            // scrolling back up — issue #260. Icon-only so it stays compact and never
            // spans the content the way the old extended (labelled) FAB did — the label
            // is carried by the icon's contentDescription instead. The surah list marks the
            // surah; the Mushaf marks the page(s) on screen, below.
            val khatamSurah = state.surahWithAyahs
            if (state.activeKhatamId != null && inMushaf && mushafPageAyahs.isNotEmpty()) {
                val pageRead = mushafPageAyahs.all { it.id in state.khatamReadAyahIds }
                val pageReadState = stringResource(R.string.cd_page_read)
                val pageUnreadState = stringResource(R.string.cd_page_unread)
                // Always a button: a page ticked by mistake can be unticked, with Undo.
                NimazFab(
                    onClick = { toggleMushafPageKhatam(mushafPageAyahs) },
                    icon = if (pageRead) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                    iconTint = NimazColors.Success.takeIf { pageRead },
                    contentDescription = stringResource(
                        if (pageRead) R.string.cd_mark_page_unread else R.string.cd_mark_page_as_read
                    ),
                    modifier = Modifier.semantics {
                        stateDescription = if (pageRead) pageReadState else pageUnreadState
                    },
                )
            }
            if (
                state.activeKhatamId != null &&
                state.readingMode == ReadingMode.SURAH &&
                !usePageView &&
                khatamSurah != null
            ) {
                val surahAyahIds = remember(khatamSurah.ayahs) {
                    khatamSurah.ayahs.map { it.id }.toSet()
                }
                val allRead = surahAyahIds.isNotEmpty() &&
                        surahAyahIds.all { it in state.khatamReadAyahIds }

                // Icon-only while reading, so it covers less of the Arabic; named once the reader
                // reaches the surah's end, which is when marking it or moving on is the next step.
                val atSurahEnd by remember { derivedStateOf { !listState.canScrollForward } }
                when {
                    !allRead -> NimazFab(
                        onClick = {
                            viewModel.onEvent(
                                QuranReaderEvent.MarkSurahAsReadForKhatam(khatamSurah.surah.number)
                            )
                        },
                        icon = Icons.Filled.CheckCircle,
                        contentDescription = stringResource(R.string.quran_mark_all_read),
                        label = stringResource(R.string.quran_fab_mark_read),
                        expanded = atSurahEnd,
                    )

                    khatamSurah.surah.number < 114 -> NimazFab(
                        onClick = { onNavigateToNextSurah(khatamSurah.surah.number + 1) },
                        icon = NimazIcons.Next,
                        contentDescription = stringResource(R.string.quran_continue_next_surah),
                        label = stringResource(R.string.quran_fab_next_surah),
                        expanded = atSurahEnd,
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        // Opts out of the app ornament: long-form Arabic needs a plain backdrop.
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
      Column(
          modifier = Modifier
              .fillMaxSize()
              .padding(paddingValues)
      ) {
        // Where you are, said once, in both modes — and the control for changing it. Laid out
        // above the content rather than over it, so folding it gives the text the room.
        if (rowPosition != null && (inMushaf || !state.isLoading)) {
            val label = if (rowPosition.lastPage != null && rowPosition.lastPage != rowPosition.page) {
                stringResource(R.string.reader_position_label_spread, rowPosition.juz, rowPosition.page, rowPosition.lastPage)
            } else {
                stringResource(R.string.juz_page_dot_format, rowPosition.juz, rowPosition.page)
            }
            val goToDescription = if (rowPosition.lastPage != null && rowPosition.lastPage != rowPosition.page) {
                stringResource(R.string.reader_position_go_to_spread_cd, rowPosition.juz, rowPosition.page, rowPosition.lastPage)
            } else {
                stringResource(R.string.reader_position_go_to_cd, rowPosition.juz, rowPosition.page)
            }
            NimazReaderPositionRow(
                label = label,
                progress = rowPosition.progress,
                onLabelClick = { viewModel.onEvent(ReaderGoToEvent.Open(rowPosition.ayahId)) },
                onPrevious = { stepPage(-1) },
                onNext = { stepPage(1) },
                goToContentDescription = goToDescription,
                previousEnabled = rowPosition.page > 1,
                nextEnabled = (rowPosition.lastPage ?: rowPosition.page) < totalPages,
                collapsed = positionRow.collapsed,
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .nestedScroll(positionRow.nestedScrollConnection)
        ) {
            if (state.isLoading && state.readingMode != ReadingMode.PAGE && !usePageView) {
                NimazLoadingState()
            } else if (pagerState != null && (state.readingMode == ReadingMode.PAGE || usePageView)) {
                // Page mode with HorizontalPager (RTL so swipe-left = next page)
                val surahMap = surahByNumber

                Column(modifier = Modifier.fillMaxSize()) {
                    // RTL HorizontalPager — page 1 on the right, swipe left for next
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        NimazPager(
                            state = pagerState,
                            // A tap the page does not use — its margin, a heading — folds or
                            // unfolds the position row; a verse still opens its popup.
                            modifier = Modifier
                                .fillMaxSize()
                                .onUnconsumedTap(positionRow::toggle),
                            beyondViewportPageCount = 1,
                            key = { it }
                        ) { pageIndex ->
                            // Restore LTR for page content
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                val highlightedAyahId =
                                    if (audioState.isActive) audioState.currentAyahId else null
                                // Scroll inside the page to the recited verse — only on the page
                                // the reader is looking at. A neighbour the pager keeps composed
                                // must not ask to be brought into view, or it would drag the
                                // pager off the page being read.
                                val followHighlight = audioState.followAlong &&
                                    audioState.isActive &&
                                    pageIndex == pagerState.currentPage

                                if (isDualPageMode) {
                                    // Dual-page spread: right page (lower number) + left page (higher number)
                                    val rightPageNum = pageIndex * 2 + 1
                                    val leftPageNum = (pageIndex * 2 + 2).coerceAtMost(totalPages)

                                    // Fetching is ReaderMushafPage's job — it owns both
                                    // renderers' caches and their loading states.
                                    val rightPageAyahs =
                                        state.pageCache[rightPageNum] ?: emptyList()
                                    val leftPageAyahs = state.pageCache[leftPageNum] ?: emptyList()

                                    Row(modifier = Modifier.fillMaxSize()) {
                                        // Left page (higher page number — displayed on the left in a physical Mushaf)
                                        if (leftPageNum != rightPageNum) {
                                            ReaderMushafPage(
                                                pageNumber = leftPageNum,
                                                ayahs = leftPageAyahs,
                                                surahMap = surahMap,
                                                state = state,
                                                highlightedAyahId = highlightedAyahId,
                                                followHighlight = followHighlight,
                                                onMoreClick = { sheetAyahId = it.id },
                                                ayahById = ayahById,
                                                onEvent = viewModel::onEvent,
                                                onNavigateToTafseer = onNavigateToTafseer,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight()
                                                    .background(MaterialTheme.colorScheme.background)
                                            )
                                        }

                                        // Spine divider
                                        NimazVerticalDivider(
                                            modifier = Modifier.fillMaxHeight(),
                                            thickness = 1.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant
                                        )

                                        // Right page (lower page number — displayed on the right in a physical Mushaf)
                                        ReaderMushafPage(
                                            pageNumber = rightPageNum,
                                            ayahs = rightPageAyahs,
                                            surahMap = surahMap,
                                            state = state,
                                            highlightedAyahId = highlightedAyahId,
                                            followHighlight = followHighlight,
                                            onMoreClick = { sheetAyahId = it.id },
                                            ayahById = ayahById,
                                            onEvent = viewModel::onEvent,
                                            onNavigateToTafseer = onNavigateToTafseer,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .background(MaterialTheme.colorScheme.background)
                                        )
                                    }
                                } else {
                                    // Single-page mode
                                    val pageNum = pageIndex + 1

                                    val pageAyahs =
                                        state.pageCache[pageNum] ?: displayAyahs.takeIf {
                                            displayAyahs.firstOrNull()?.page == pageNum
                                        } ?: emptyList()

                                    ReaderMushafPage(
                                        pageNumber = pageNum,
                                        ayahs = pageAyahs,
                                        surahMap = surahMap,
                                        state = state,
                                        highlightedAyahId = highlightedAyahId,
                                        followHighlight = followHighlight,
                                        onMoreClick = { sheetAyahId = it.id },
                                        ayahById = ayahById,
                                        onEvent = viewModel::onEvent,
                                        onNavigateToTafseer = onNavigateToTafseer,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(MaterialTheme.colorScheme.background)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Surah/Juz mode: standard LazyColumn
                val surahStartIds = remember(displayAyahs) {
                    if (displayAyahs.isEmpty()) emptySet()
                    else {
                        val ids = mutableSetOf<Int>()
                        var lastSurah = -1
                        for (ayah in displayAyahs) {
                            if (ayah.surahNumber != lastSurah) {
                                ids.add(ayah.id)
                                lastSurah = ayah.surahNumber
                            }
                        }
                        ids
                    }
                }

                // Leave room under the last ayah for the floating khatam action so it
                // never covers content (issue #260).
                val listBottomPadding =
                    if (state.activeKhatamId != null && state.readingMode == ReadingMode.SURAH) {
                        88.dp
                    } else {
                        16.dp
                    }

                Column(modifier = Modifier.fillMaxSize()) {
                    // Scrolling the list moves the verse out from under its popup.
                    LaunchedEffect(listState) {
                        snapshotFlow { listState.isScrollInProgress }
                            .collect { if (it) listPopup.dismiss() }
                    }
                    NimazScrollbarBox(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .onGloballyPositioned(listPopupHost::onPlaced)
                            .dismissAyahPopupOnTouch(listPopup),
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = listBottomPadding)
                        ) {
                            // Surah Banner or Juz Banner
                            if (state.readingMode == ReadingMode.SURAH) {
                                state.surahWithAyahs?.let { surahWithAyahs ->
                                    item(key = "banner") {
                                        // The same heading the Mushaf page opens a surah
                                        // with — one composable, so the modes cannot drift.
                                        SurahHeading(
                                            surah = surahWithAyahs.surah,
                                            basmalah = SurahHeadingBasmalah.LIST,
                                            modifier = Modifier.padding(
                                                horizontal = 12.dp,
                                                vertical = 8.dp
                                            ),
                                        )
                                    }
                                }
                            }

                            // Ayahs
                            itemsIndexed(
                                items = displayAyahs,
                                key = { _, ayah -> ayah.id }
                            ) { index, ayah ->
                                // A new Mushaf page starts here: say so, with its juz, so the
                                // list keeps the printed page's landmarks.
                                val previous = displayAyahs.getOrNull(index - 1)
                                if (previous != null) {
                                    val page = state.pagination.pageForAyah(ayah.id) ?: ayah.page
                                    val previousPage = state.pagination.pageForAyah(previous.id) ?: previous.page
                                    if (page != previousPage) {
                                        QuranOrnamentalDivider(
                                            label = stringResource(R.string.reader_page_divider, page, ayah.juz),
                                            verticalPadding = 10.dp,
                                        )
                                    }
                                }
                                // The mushaf's own outline starts a new subject here (schemaVersion 24).
                                // Printed above the verse it opens on, so reading down the list reads as
                                // passages rather than as 286 undifferentiated verses.
                                state.passageStarts[ayah.numberInSurah]?.let { passage ->
                                    PassageHeading(passage = passage)
                                }

                                if (state.readingMode == ReadingMode.JUZ && ayah.id in surahStartIds) {
                                    val surah = surahByNumber[ayah.surahNumber]
                                    PageSurahSeparator(
                                        surahNumber = ayah.surahNumber,
                                        surahNameArabic = surah?.nameArabic ?: "",
                                        surahNameEnglish = surah?.nameEnglish
                                            ?: stringResource(
                                                R.string.surah_number_format,
                                                ayah.surahNumber
                                            ),
                                        showBismillah = ayah.numberInSurah == 1 && ayah.surahNumber != 1 && ayah.surahNumber != 9
                                    )
                                }

                                val isHighlighted =
                                    audioState.currentAyahId == ayah.id && audioState.isActive
                                val isAudioPlaying = isHighlighted && audioState.isPlaying

                                AyahItem(
                                    ayah = ayah,
                                    showTranslation = state.showTranslation,
                                    showTransliteration = state.showTransliteration,
                                    arabicFontSize = state.arabicFontSize,
                                    arabicFontFamily = state.arabicFontFamily,
                                    translationLanguage = state.translationLanguage,
                                    fontSize = state.fontSize,
                                    isHighlighted = isHighlighted,
                                    isSelected = listPopup.tooltipAyah?.id == ayah.id,
                                    isAudioPlaying = isAudioPlaying,
                                    isFavorite = ayah.id in favoriteAyahIds,
                                    hasNote = ayah.id in state.ayahNotes,
                                    isKhatamRead = ayah.id in state.khatamReadAyahIds,
                                    isKhatamMode = state.activeKhatamId != null,
                                    showTajweed = state.showTajweed,
                                    tajweedUnderline = state.tajweedUnderline,
                                    // A tap opens the quick popup at the verse; a long press
                                    // still goes straight to the full sheet.
                                    onQuickActions = { tap -> listPopupHost.show(ayah, tap) },
                                    onOpenActions = { sheetAyahId = ayah.id },
                                    onKhatamToggle = {
                                        viewModel.onEvent(QuranReaderEvent.ToggleKhatamAyah(ayah.id))
                                    },
                                    // No rule under the final verse — there is nothing below it to
                                    // divide from, and the line would hang over the list's padding.
                                    showDivider = ayah.id != displayAyahs.lastOrNull()?.id,
                                )
                            }
                        }
                        // The verse list's popup — the Mushaf page's, by the same rules. More
                        // re-reads the verse from the list, so the sheet shows a bookmark toggled
                        // in the popup a moment before.
                        MushafAyahActions(
                            state = listPopup,
                            onPlayClick = { ayah ->
                                viewModel.onEvent(
                                    QuranReaderEvent.PlayAyahAudio(ayah.id, ayah.surahNumber, ayah.numberInSurah)
                                )
                            },
                            onBookmarkClick = { ayah ->
                                viewModel.onEvent(
                                    QuranReaderEvent.ToggleBookmark(ayah.id, ayah.surahNumber, ayah.numberInSurah)
                                )
                            },
                            onTafseerClick = { ayah ->
                                onNavigateToTafseer(ayah.surahNumber, ayah.numberInSurah)
                            },
                            onMoreClick = { ayah ->
                                sheetAyahId = ayah.id
                            },
                        )
                    }
                }
            }
        }
      }
    }

    // Go to: linked surah, verse, page, juz and hizb boxes, all naming one verse. The state is
    // the view model's; going there is the screen's, since it owns the list and the pager.
    state.goTo?.let { goTo ->
        val close = { viewModel.onEvent(ReaderGoToEvent.Close) }
        ReaderGoToSheet(
            state = goTo,
            surahs = surahByNumber,
            translationLanguage = state.translationLanguage,
            onEvent = viewModel::onEvent,
            onGo = { target ->
                close()
                goToAyah(target.ayahId)
            },
            onDismiss = close,
        )
    }

    // The reader's note on a verse, opened on whatever is already written there.
    noteAyah?.let { ayah ->
        NoteEditorSheet(
            subject = AyahReference(
                surahNumber = ayah.surahNumber,
                ayahNumber = ayah.numberInSurah,
                surahName = surahByNumber[ayah.surahNumber]?.nameEnglish,
            ).format(),
            initialNote = state.ayahNotes[ayah.id],
            onDismiss = { noteAyahId = null },
            onSave = { note ->
                viewModel.onEvent(
                    QuranReaderEvent.SetAyahNote(
                        ayahId = ayah.id,
                        surahNumber = ayah.surahNumber,
                        ayahNumber = ayah.numberInSurah,
                        note = note,
                    )
                )
                noteAyahId = null
            },
        )
    }

    // Tajweed colour guide, reachable from the reader's overflow menu (#294).
    if (showTajweedLegend) {
        TajweedLegendSheet(onDismiss = { showTajweedLegend = false })
    }

    // How the recitation is played, rather than what is played: repeat, speed, follow-along.
    if (showRecitationSheet) {
        RecitationSheet(
            reciterName = audioState.reciterName,
            repeat = audioState.repeat,
            speed = audioState.speed,
            followAlong = audioState.followAlong,
            ayahCount = state.surahWithAyahs?.ayahs?.size ?: displayAyahs.size,
            onOpenReciters = {
                showRecitationSheet = false
                onNavigateToReciters()
            },
            onRepeatChange = { viewModel.onEvent(QuranRecitationEvent.SetRecitationRepeat(it)) },
            onSpeedChange = { viewModel.onEvent(QuranRecitationEvent.SetPlaybackSpeed(it)) },
            onFollowAlongChange = { viewModel.onEvent(QuranRecitationEvent.SetFollowAlong(it)) },
            onStop = {
                viewModel.onEvent(QuranRecitationEvent.StopAudio)
                showRecitationSheet = false
            },
            onDismiss = { showRecitationSheet = false },
            // The phone's bar is one slim row; the seek bar, the clocks and the transport are
            // here, at the top of the sheet the bar opens.
            nowPlaying = RecitationNowPlaying(
                title = readerSurahName,
                subtitle = listOfNotNull(
                    stringResource(
                        R.string.audio_position_ayah_format,
                        playerAyahInSurah,
                        readerTotalAyahs,
                    ),
                    playerJuz.takeIf { it > 0 }
                        ?.let { stringResource(R.string.audio_position_juz_format, it) },
                    playerPage.takeIf { it > 0 }
                        ?.let { stringResource(R.string.audio_position_page_format, it) },
                ).joinToString(" · "),
                isPlaying = audioState.isPlaying,
                isBusy = audioState.isDownloading || audioState.isPreparing,
                positionMs = audioState.position,
                durationMs = audioState.duration,
                onPlayPause = onPlayerPlayClick,
                onPrevious = { viewModel.onEvent(QuranRecitationEvent.PreviousAyahAudio) },
                onNext = { viewModel.onEvent(QuranRecitationEvent.NextAyahAudio) },
                onSeek = { viewModel.onEvent(QuranRecitationEvent.SeekAudioTo(it)) },
            ).takeIf { audioState.isActive || audioState.isPreparing },
        )
    }

    // Everything you can do to one verse, on request — the pill that used to sit on every ayah.
    sheetAyah?.let { ayah ->
        val close = { sheetAyahId = null }
        AyahActionSheet(
            reference = AyahReference(
                surahNumber = ayah.surahNumber,
                ayahNumber = ayah.numberInSurah,
                surahName = surahByNumber[ayah.surahNumber]?.nameEnglish,
            ),
            juzNumber = ayah.juz,
            pageNumber = ayah.page,
            // The live set, not the ayah's flag: in Mushaf view this verse comes from a cached
            // page, whose `isBookmarked` was stamped when it was fetched (#718).
            isBookmarked = ayah.id in state.bookmarkedAyahIds,
            isFavourite = ayah.id in state.favoriteAyahIds,
            isKhatamActive = state.activeKhatamId != null,
            onDismiss = close,
            actions = AyahSheetActions(
                onPlayFromHere = {
                    close()
                    viewModel.onEvent(
                        QuranReaderEvent.PlayAyahAudio(ayah.id, ayah.surahNumber, ayah.numberInSurah)
                    )
                },
                // Repeat this verse: the player's ayah repeat (keeping the count the reader
                // already chose, else the default), then play from here. It used to send only
                // Play, so "Repeat" played the verse once.
                onRepeatAyah = {
                    close()
                    val repeat = audioState.repeat as? RecitationRepeat.Ayah
                        ?: RecitationRepeat.Ayah(RecitationRepeat.DEFAULT_TIMES)
                    viewModel.onEvent(QuranRecitationEvent.SetRecitationRepeat(repeat))
                    viewModel.onEvent(
                        QuranReaderEvent.PlayAyahAudio(ayah.id, ayah.surahNumber, ayah.numberInSurah)
                    )
                },
                onBookmark = {
                    viewModel.onEvent(
                        QuranReaderEvent.ToggleBookmark(ayah.id, ayah.surahNumber, ayah.numberInSurah)
                    )
                    close()
                },
                onFavourite = {
                    viewModel.onEvent(
                        QuranReaderEvent.ToggleFavorite(ayah.id, ayah.surahNumber, ayah.numberInSurah)
                    )
                    close()
                },
                // The reader's own note on this verse — not the scholars' commentary, which
                // is the neighbouring action. Opening tafseer here meant the app had no way
                // to write a note about a verse at all.
                onNote = {
                    close()
                    noteAyahId = ayah.id
                },
                onTafseer = {
                    close()
                    onNavigateToTafseer(ayah.surahNumber, ayah.numberInSurah)
                },
                onSubjects = {
                    close()
                    onNavigateToSubjects(ayah.surahNumber)
                },
                onCopy = {
                    close()
                    // The same clipboard helper the two mushaf renderers use — verse,
                    // translation and reference, in one place.
                    copyAyahToClipboard(context, ayah, copiedMessage)
                },
                onShare = {
                    close()
                    coroutineScope.launch {
                        ContentShareManager.shareBranded(context, Shareables.ayah(context, ayah))
                    }
                },
                onMarkReadForKhatam = {
                    viewModel.onEvent(QuranReaderEvent.ToggleKhatamAyah(ayah.id))
                    close()
                },
                // Only in Mushaf view, where the translation is not already on the page — the
                // verse list prints it under every verse.
                onTranslation = {
                    close()
                    translationAyahId = ayah.id
                }.takeIf {
                    isInPageMode && showsTranslationButton(
                        ayah = ayah,
                        showTranslation = state.showTranslation,
                        showTransliteration = state.showTransliteration,
                    )
                },
            ),
        )
    }

    translationAyah?.let { ayah ->
        AyahTranslationBottomSheet(
            translationLanguage = state.translationLanguage,
            ayah = ayah,
            surahName = surahByNumber[ayah.surahNumber]?.nameEnglish,
            showTranslation = state.showTranslation,
            showTransliteration = state.showTransliteration,
            onDismissRequest = { translationAyahId = null },
        )
    }
}

/**
 * Renders one Quran page inside the reader pager, choosing the renderer by the active Mushaf
 * script: the line-accurate 16-line IndoPak page ([MushafLinePage], 5/7 of #263) when
 * [QuranReaderUiState.useLineAccurateLayout] is set, otherwise the default Uthmani page
 * ([MushafPage]). Centralises the (identical) interaction wiring the single- and dual-page
 * call sites used to duplicate.
 *
 * Either way it lazily fetches what it needs for [pageNumber] — the layout in line-accurate
 * mode, the page's ayahs otherwise — and shows a spinner until that arrives, so a page whose
 * content has not landed yet reads as *loading* rather than as a blank Mushaf frame. Both
 * requests are prefetches: the reader's current page is designated by the pager's settle
 * handler, not by a page merely being composed. [ayahById] supplies full-ayah content
 * (translation/copy/share) when available.
 */
@Composable
private fun ReaderMushafPage(
    pageNumber: Int,
    ayahs: List<Ayah>,
    surahMap: Map<Int, Surah>,
    state: QuranReaderUiState,
    highlightedAyahId: Int?,
    /** The popup's More: open the full verse sheet. */
    onMoreClick: (Ayah) -> Unit,
    ayahById: Map<Int, Ayah>,
    onEvent: (QuranReaderEvent) -> Unit,
    onNavigateToTafseer: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
    followHighlight: Boolean = false,
) {
    // The reader's marks, live: the bookmark stream, the favourites, the notes (#718). Not the
    // page's ayah copies, whose `isBookmarked` is stamped when the page is fetched.
    val ayahMarkers = remember(state.bookmarkedAyahIds, state.favoriteAyahIds, state.ayahNotes) {
        ayahMarkersOf(state.bookmarkedAyahIds, state.favoriteAyahIds, state.ayahNotes)
    }
    if (state.useLineAccurateLayout) {
        val layout = state.mushafPageLayoutCache[pageNumber]
        // Keyed on the script too: switching edition clears the cache, and without the key
        // this effect would not re-fire for a page that is still composed.
        LaunchedEffect(pageNumber, state.mushafScript) {
            if (pageNumber !in state.mushafPageLayoutCache) {
                onEvent(QuranReaderEvent.LoadMushafPageLayout(pageNumber))
            }
        }
        if (layout == null) {
            NimazLoadingState(modifier = modifier)
        } else {
            MushafLinePage(
                pageNumber = pageNumber,
                layout = layout,
                surahMap = surahMap,
                arabicFontSize = state.arabicFontSize,
                highlightedAyahId = highlightedAyahId,
                followHighlight = followHighlight,
                ayahLookup = { ayahById[it] },
                onBookmarkClick = { ayah ->
                    onEvent(
                        QuranReaderEvent.ToggleBookmark(ayah.id, ayah.surahNumber, ayah.numberInSurah)
                    )
                },
                onPlayClick = { ayah ->
                    onEvent(
                        QuranReaderEvent.PlayAyahAudio(ayah.id, ayah.surahNumber, ayah.numberInSurah)
                    )
                },
                onTafseerClick = { ayah ->
                    onNavigateToTafseer(ayah.surahNumber, ayah.numberInSurah)
                },
                onMoreClick = onMoreClick,
                ayahMarkers = ayahMarkers,
                modifier = modifier,
            )
        }
    } else {
        // Same keys as the layout branch above: a script or translation change clears
        // `pageCache`, and this page may still be composed when it does.
        LaunchedEffect(pageNumber, state.mushafScript, state.selectedTranslatorId) {
            if (pageNumber !in state.pageCache) {
                onEvent(QuranReaderEvent.PrefetchPage(pageNumber))
            }
        }
        // Not fetched yet — distinct from a fetched page that happens to be empty, which
        // still renders (as the framed, empty page it is).
        if (pageNumber !in state.pageCache && ayahs.isEmpty()) {
            NimazLoadingState(modifier = modifier)
        } else {
            MushafPage(
                pageNumber = pageNumber,
                ayahs = ayahs,
                surahMap = surahMap,
                arabicFontSize = state.arabicFontSize,
                arabicFontFamily = state.arabicFontFamily,
                highlightedAyahId = highlightedAyahId,
                followHighlight = followHighlight,
                showTajweed = state.showTajweed,
                tajweedUnderline = state.tajweedUnderline,
                onBookmarkClick = { ayah ->
                    onEvent(
                        QuranReaderEvent.ToggleBookmark(ayah.id, ayah.surahNumber, ayah.numberInSurah)
                    )
                },
                onPlayClick = { ayah ->
                    onEvent(
                        QuranReaderEvent.PlayAyahAudio(ayah.id, ayah.surahNumber, ayah.numberInSurah)
                    )
                },
                onTafseerClick = { ayah ->
                    onNavigateToTafseer(ayah.surahNumber, ayah.numberInSurah)
                },
                onMoreClick = onMoreClick,
                ayahMarkers = ayahMarkers,
                modifier = modifier,
            )
        }
    }
}

/**
 * The active khatam's progress in the reader's top bar: a [NimazProgressPill] that fills from
 * the left as the khatam does, with the percentage on top — "Done" on solid teal once every
 * verse is read — announced as "Khatam 13% complete". Tapping it opens the khatam through
 * [onClick]. The visible pill is 32dp; Material pads its touch area to 48dp.
 */
@Composable
internal fun KhatamProgressBadge(
    readAyahs: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val percent = khatamPercent(readAyahs)
    NimazProgressPill(
        progress = khatamFraction(readAyahs),
        label = stringResource(R.string.quran_khatam_progress_percent, percent),
        onClick = onClick,
        contentDescription = stringResource(R.string.quran_khatam_progress_cd, percent),
        modifier = modifier.testTag(KHATAM_PILL_TAG),
    )
}

/** What the pill shows: the percentage, or "Done" once the khatam is complete. */
@Composable
private fun khatamPillLabel(readAyahs: Int): String =
    if (khatamFraction(readAyahs) >= 1f) {
        stringResource(R.string.done)
    } else {
        stringResource(R.string.quran_khatam_progress_percent, khatamPercent(readAyahs))
    }

/**
 * What the position row says: the page (and, for a two-page spread, its second page), the juz,
 * how far through the surah, and the verse "Where I was" goes back to.
 */
internal data class ReaderRowPosition(
    val page: Int,
    val lastPage: Int?,
    val juz: Int,
    val progress: Float,
    val ayahId: Int,
)

/** How far [verse] is through a surah of [verseCount] verses: 0 on the first, 1 on the last. */
internal fun surahProgress(verse: Int, verseCount: Int): Float =
    if (verseCount <= 1) 1f else ((verse - 1).toFloat() / (verseCount - 1)).coerceIn(0f, 1f)

/** The khatam's progress as a fraction of the Quran's verses. */
private fun khatamFraction(readAyahs: Int): Float =
    (readAyahs.toFloat() / com.arshadshah.nimaz.domain.model.Khatam.TOTAL_QURAN_AYAHS)
        .coerceIn(0f, 1f)

/** Whole-number khatam progress for [readAyahs] of the Quran's verses. */
private fun khatamPercent(readAyahs: Int): Int = (khatamFraction(readAyahs) * 100).toInt()

/** How much the reader's top bar keeps inline, from roomiest to tightest. */
internal enum class ReaderTopBarFit {
    /** Khatam pill, the reading-mode icon, and ⋮. */
    Full,

    /** The reading mode moves into ⋮. */
    ModeInOverflow,
}

/**
 * The roomiest [ReaderTopBarFit] that still leaves the title pill [MinTitleChars] characters
 * plus an ellipsis, on a bar [barWidth] wide at the current font scale.
 *
 * The sums mirror the bar's own layout: `NimazTopAppBar` pads 12dp a side, holds a 48dp back
 * pill and spaces its three slots 10dp apart; the title pill pads 18dp a side; the actions group
 * pads 2dp a side around 48dp icon buttons; the progress pill pads its label 12dp a side and is
 * never narrower than 72dp, and the reader insets it 12dp + 2dp. With the pill's icon gone there
 * is one step left: when even the mode icon's removal does not free six characters, the title
 * ellipsizes further, which is the least bad of the options. `QuranReaderKhatamPillTest` holds the result to
 * the screen as drawn, so a drift in any of these shows up there.
 */
@Composable
private fun readerTopBarFit(
    barWidth: Dp,
    title: String,
    khatamLabel: String?,
    hasModeIcon: Boolean,
): ReaderTopBarFit {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val titleStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
    val pillStyle = MaterialTheme.typography.labelLarge.copy(
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = "tnum",
    )
    return remember(barWidth, title, khatamLabel, hasModeIcon, density, titleStyle, pillStyle) {
        with(density) {
            val shownTitle = if (title.length > MinTitleChars) {
                title.take(MinTitleChars) + "\u2026"
            } else {
                title
            }
            val titleNeed = measurer.measure(shownTitle, titleStyle).size.width.toDp() +
                    TitlePillPadding
            val pillText = khatamLabel?.let { measurer.measure(it, pillStyle).size.width.toDp() }
            val pill = pillText?.let { maxOf(it + PillLabelPadding, PillMinWidth) + PillInset }
                ?: 0.dp
            val mode = if (hasModeIcon) TopBarIconButton else 0.dp
            val need = BarChrome + titleNeed + ActionsGroupPadding + pill + mode + TopBarIconButton
            if (need <= barWidth) ReaderTopBarFit.Full else ReaderTopBarFit.ModeInOverflow
        }
    }
}

/** The fewest characters of the surah's name the top bar keeps before giving up icons. */
private const val MinTitleChars = 6
private val BarChrome = 12.dp * 2 + 48.dp + 10.dp * 2
private val TitlePillPadding = 18.dp * 2
private val ActionsGroupPadding = 2.dp * 2
private val TopBarIconButton = 48.dp
private val PillLabelPadding = 12.dp * 2
private val PillMinWidth = 72.dp
private val PillInset = 12.dp + 2.dp

internal const val KHATAM_PILL_TAG = "quran_reader_khatam_pill"

/**
 * Which verse a row of the reader's list is, given [itemIndex] (the list's row index).
 */
internal fun ayahIndexForListItem(
    itemIndex: Int,
    readingMode: ReadingMode,
    hasBanner: Boolean,
    ayahCount: Int,
): Int {
    if (ayahCount <= 0) return 0
    // The surah banner is item 0 in surah mode only. Juz mode has no banner, so subtracting
    // one there put the saved place, Play and the top label one verse behind.
    val bannerItems = if (readingMode == ReadingMode.SURAH && hasBanner) 1 else 0
    return (itemIndex - bannerItems).coerceIn(0, ayahCount - 1)
}

/**
 * The surah the reader should move to because the recitation has rolled past the end of the one
 * on screen, or `null` to stay where it is.
 *
 * Pure, and separate from the effect that acts on it, because the rule is the whole of the
 * change and the effect is one call: driving it the other way round means an instrumented reader
 * with a real ExoPlayer reaching the end of a surah — the same reason
 * `QuranAudioManager.nextSurahToPlay`, the other half of this hand-off, is pure.
 *
 * Deliberately narrow. It fires only when the surah on screen is precisely the one that just
 * ended and the recitation has moved to its immediate successor, which is the one thing
 * continuous playback does at a boundary. Reading Al-Hijr with Al-Baqarah playing is a supported
 * state — the audio bar is written for it — and must not throw the reader to Al-Imran when
 * Al-Baqarah ends.
 *
 * Not gated on the player's **follow-along** toggle, which is about scrolling *within* what the
 * reader is showing and is off by default; what the reader is showing here has finished, and
 * leaving it up is leaving up a surah nobody is reciting. Surah mode only: in juz mode the
 * recitation carries on inside content the reader already has, and the mushaf pager is paginated,
 * not navigated — moving it is a page turn, which is follow-along's job.
 */
internal fun surahToFollowRecitationInto(
    readingMode: ReadingMode,
    inPageView: Boolean,
    openSurah: Int?,
    isAudioActive: Boolean,
    recitedSurah: Int,
): Int? {
    if (!isAudioActive || recitedSurah <= 0) return null
    if (readingMode != ReadingMode.SURAH || inPageView) return null
    if (openSurah == null) return null
    return recitedSurah.takeIf { it == openSurah + 1 }
}

/**
 * Reconstructs the ordered list of distinct ayahs printed on a 16-line Mushaf [layout] page,
 * preferring full ayah content from [ayahById] (the Madani-keyed page cache) and falling back
 * to a minimal layout-derived [Ayah] when the id isn't cached yet — mirrors the per-tap
 * reconstruction [com.arshadshah.nimaz.presentation.components.organisms.MushafLinePage] does,
 * so the audio bottom bar reads the same IndoPak page it renders instead of the unrelated
 * Madani page at the same page number (#280 review).
 */
internal fun buildOrderedPageAyahsFromLayout(
    layout: MushafPageLayout,
    ayahById: Map<Int, Ayah>
): List<Ayah> {
    val result = mutableListOf<Ayah>()
    val seen = mutableSetOf<Int>()
    for (line in layout.lines) {
        if (line.type != MushafLineType.AYAH) continue
        for (word in line.words) {
            if (!seen.add(word.ayahId)) continue
            result.add(
                ayahById[word.ayahId] ?: Ayah(
                    id = word.ayahId,
                    surahNumber = line.surahId,
                    ayahNumber = word.ayahNumber,
                    textArabic = "",
                    textSimple = "",
                    juzNumber = 0,
                    hizbNumber = 0,
                    rubNumber = 0,
                    pageNumber = layout.page,
                    sajdaType = null,
                    sajdaNumber = null,
                )
            )
        }
    }
    return result
}

/**
 * The verses of the verse list that are really on screen, top to bottom, for the reading log.
 *
 * A verse counts when at least half of it is visible — or, for a verse taller than the screen,
 * when it fills at least half of the screen. The banner and anything else that is not a verse
 * (their keys are not verse ids) are left out.
 */
internal fun readingLogVisibleListAyahs(layoutInfo: LazyListLayoutInfo, ayahs: List<Ayah>): List<Ayah> {
    if (ayahs.isEmpty()) return emptyList()
    val byId = ayahs.associateBy { it.id }
    val start = layoutInfo.viewportStartOffset
    val end = layoutInfo.viewportEndOffset
    val viewport = (end - start).coerceAtLeast(1)
    return layoutInfo.visibleItemsInfo.mapNotNull { item ->
        val ayah = byId[item.key as? Int ?: return@mapNotNull null] ?: return@mapNotNull null
        val shown = minOf(item.offset + item.size, end) - maxOf(item.offset, start)
        ayah.takeIf { shown * 2 >= minOf(item.size, viewport) }
    }
}

/** A verse as the reading detector sees it: its letters set how long it takes to read. */
internal fun Ayah.toVisibleAyah(): VisibleAyah = VisibleAyah(
    id = id,
    surah = surahNumber,
    page = pageNumber,
    letters = QuranReadingDetector.arabicLetterCount(textArabic),
)

