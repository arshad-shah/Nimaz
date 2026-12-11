package com.arshadshah.nimaz.presentation.screens.adaptive

import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import com.arshadshah.nimaz.core.ui.R
import androidx.compose.ui.res.stringResource
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.Icons
import com.arshadshah.nimaz.presentation.components.molecules.NimazDetailPlaceholder
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.layout.PaneScaffoldDirective
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.material3.adaptive.navigation.NavigableListDetailPaneScaffold
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import com.arshadshah.nimaz.presentation.components.molecules.NimazDropdownMenu
import com.arshadshah.nimaz.presentation.components.molecules.NimazDropdownRow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.navigation.Route
import com.arshadshah.nimaz.presentation.screens.quran.QuranBrowseScreen
import com.arshadshah.nimaz.presentation.screens.quran.QuranHomeScreen
import com.arshadshah.nimaz.presentation.screens.quran.QuranReaderScreen
import com.arshadshah.nimaz.presentation.theme.currentWindowSizeClass
import com.arshadshah.nimaz.presentation.theme.isCompact
import kotlinx.coroutines.launch

/**
 * Adaptive Quran screen that shows:
 * - Phone (Compact): QuranHomeScreen only, navigates to QuranReader through `onNavigate`
 * - Tablet (Medium/Expanded): Two-pane layout with surah list on left, reader on right
 *   - Collapses to single pane when reader is in page/mushaf mode
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun AdaptiveQuranScreen(
    onNavigate: (Route) -> Unit,
    onBack: () -> Unit,
    onNavigateToSearch: () -> Unit,
    onNavigateToTopics: () -> Unit,
    onNavigateToBrowse: () -> Unit,
    onNavigateToSaved: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToKhatam: () -> Unit,
    /** The tablet's list pane. A seam so a test can see what it is handed. */
    browsePane: @Composable (QuranBrowsePane) -> Unit = { pane ->
        QuranBrowseScreen(
            onNavigateBack = pane.onBack,
            onNavigateToSurah = pane.onOpenSurah,
            onNavigateToJuz = pane.onOpenJuz,
            onNavigateToPage = pane.onOpenPage,
            onNavigateToAyah = pane.onOpenAyah,
            onOpenBackground = pane.onOpenBackground,
            onOpenPassages = pane.onOpenPassages,
            onOpenSubjects = pane.onOpenSubjects,
            selectedSurahNumber = pane.selectedSurahNumber,
            topBarActions = pane.shortcuts,
            onNavigateToReciters = pane.onOpenReciters,
            showPlayer = pane.showPlayer,
        )
    },
) {
    val windowSizeClass = currentWindowSizeClass()

    if (windowSizeClass.isCompact) {
        // Phone: Unchanged behavior — delegate to QuranHomeScreen directly
        QuranHomeScreen(
            onNavigateToSearch = onNavigateToSearch,
            onNavigateToTopics = onNavigateToTopics,
            onNavigateToSurah = { surahNumber ->
                onNavigate(Route.QuranReader(surahNumber))
            },
            onNavigateToBrowse = onNavigateToBrowse,
            onNavigateToSaved = onNavigateToSaved,
            onNavigateToSettings = onNavigateToSettings,
            onNavigateToQuranAyah = { surahNumber, ayahNumber ->
                onNavigate(Route.QuranReader(surahNumber, ayahNumber))
            },
            onNavigateToKhatam = onNavigateToKhatam,
        )
    } else {
        // Tablet: Two-pane list-detail layout
        val scope = rememberCoroutineScope()

        // Track whether the detail pane is in page/mushaf mode
        var isDetailInPageMode by remember { mutableStateOf(false) }

        // When page mode is active, force single-pane to give the reader full width
        val defaultDirective = calculatePaneScaffoldDirective(currentWindowAdaptiveInfo())
        val scaffoldDirective = if (isDetailInPageMode) {
            PaneScaffoldDirective(
                maxHorizontalPartitions = 1,
                horizontalPartitionSpacerSize = 0.dp,
                maxVerticalPartitions = defaultDirective.maxVerticalPartitions,
                verticalPartitionSpacerSize = defaultDirective.verticalPartitionSpacerSize,
                defaultPanePreferredWidth = defaultDirective.defaultPanePreferredWidth,
                excludedBounds = defaultDirective.excludedBounds
            )
        } else {
            defaultDirective
        }

        val navigator = rememberListDetailPaneScaffoldNavigator<QuranDetailArgs>(
            scaffoldDirective = scaffoldDirective
        )

        // Extract current selection from navigator for list pane highlighting
        val currentArgs = navigator.currentDestination?.contentKey

        NavigableListDetailPaneScaffold(
            navigator = navigator,
            listPane = {
                AnimatedPane {
                    // The list pane is Browse, not home: a two-pane layout wants a *list* on
                    // the left, and home stopped being one when its 114-row browse tab became
                    // a destination. Home's other content is a phone-shaped front door.
                    browsePane(
                        QuranBrowsePane(
                            onBack = { onBack() },
                            onOpenSurah = { surahNumber ->
                                scope.launch {
                                    navigator.navigateTo(
                                        ListDetailPaneScaffoldRole.Detail,
                                        QuranDetailArgs(surahNumber = surahNumber)
                                    )
                                }
                            },
                            onOpenJuz = { juzNumber ->
                                scope.launch {
                                    navigator.navigateTo(
                                        ListDetailPaneScaffoldRole.Detail,
                                        QuranDetailArgs(juzNumber = juzNumber)
                                    )
                                }
                            },
                            onOpenAyah = { surahNumber, ayahNumber ->
                                scope.launch {
                                    navigator.navigateTo(
                                        ListDetailPaneScaffoldRole.Detail,
                                        QuranDetailArgs(surahNumber = surahNumber, ayahNumber = ayahNumber)
                                    )
                                }
                            },
                            onOpenPage = { pageNumber ->
                                scope.launch {
                                    navigator.navigateTo(
                                        ListDetailPaneScaffoldRole.Detail,
                                        QuranDetailArgs(pageNumber = pageNumber)
                                    )
                                }
                            },
                            // Surah info's three doors. They were left at Browse's do-nothing
                            // defaults here, so on a tablet all three did nothing.
                            onOpenBackground = { onNavigate(Route.SurahBackground(it)) },
                            onOpenPassages = { onNavigate(Route.SurahPassages(it)) },
                            onOpenSubjects = { onNavigate(Route.SurahSubjects(it)) },
                            selectedSurahNumber = currentArgs?.surahNumber,
                            // The detail pane's reader draws the same player from the same
                            // AudioState. With nothing selected there is no reader, so the list
                            // keeps it — the tablet case where "Listen" would otherwise have
                            // nowhere to show.
                            showPlayer = currentArgs == null,
                            onOpenReciters = { onNavigate(Route.SelectReciter) },
                            // The tablet shows Browse instead of Quran home, so home's ways
                            // out — search, saved verses, khatam, subjects, settings — have to
                            // be offered here or a tablet has no way to reach them.
                            shortcuts = {
                                QuranTabletShortcuts(
                                    onSearch = onNavigateToSearch,
                                    onSaved = onNavigateToSaved,
                                    onKhatam = onNavigateToKhatam,
                                    onTopics = onNavigateToTopics,
                                    onSettings = onNavigateToSettings,
                                )
                            },
                        )
                    )
                }
            },
            detailPane = {
                AnimatedPane {
                    val args = navigator.currentDestination?.contentKey
                    if (args != null) {
                        QuranReaderScreen(
                            surahNumber = args.surahNumber,
                            juzNumber = args.juzNumber,
                            pageNumber = args.pageNumber,
                            initialAyahNumber = args.ayahNumber,
                            onNavigateBack = {
                                isDetailInPageMode = false
                                scope.launch { navigator.navigateBack() }
                            },
                            onNavigateToQuranSettings = onNavigateToSettings,
                            onNavigateToTafseer = { surah, ayah ->
                                onNavigate(Route.Tafseer(surah, ayah))
                            },
                            onNavigateToKhatam = { id -> onNavigate(Route.KhatamDetail(id)) },
                            onNavigateToPassages = { surah, ayah ->
                                onNavigate(Route.SurahPassages(surah, ayah))
                            },
                            onNavigateToSubjects = { surah ->
                                onNavigate(
                                    if (surah != null) {
                                        Route.SurahSubjects(surah)
                                    } else {
                                        Route.QuranTopics
                                    }
                                )
                            },
                            onNavigateToNextSurah = { nextSurah ->
                                scope.launch {
                                    navigator.navigateTo(
                                        ListDetailPaneScaffoldRole.Detail,
                                        QuranDetailArgs(surahNumber = nextSurah)
                                    )
                                }
                            },
                            onPageModeChanged = { inPageMode ->
                                isDetailInPageMode = inPageMode
                            }
                        )
                    } else {
                        // Nothing chosen yet: say what goes here rather than a blank half-screen (U12).
                        NimazDetailPlaceholder(
                            title = stringResource(R.string.detail_placeholder_surah),
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                        )
                    }
                }
            }
        )
    }
}

/**
 * Arguments for the Quran detail pane. Only one of surahNumber/juzNumber/pageNumber
 * should be set at a time (matching QuranReaderScreen's parameter pattern).
 */
@kotlinx.parcelize.Parcelize
data class QuranDetailArgs(
    val surahNumber: Int? = null,
    val juzNumber: Int? = null,
    val pageNumber: Int? = null,
    val ayahNumber: Int = 1,
) : android.os.Parcelable

/** What the tablet's list pane is handed. */
data class QuranBrowsePane(
    val onBack: () -> Unit,
    val onOpenSurah: (Int) -> Unit,
    val onOpenJuz: (Int) -> Unit,
    val onOpenPage: (Int) -> Unit,
    val onOpenBackground: (Int) -> Unit,
    val onOpenPassages: (Int) -> Unit,
    val onOpenSubjects: (Int) -> Unit,
    val selectedSurahNumber: Int?,
    /** A "continued" row: open the surah at the verse this juz picks it up from. */
    val onOpenAyah: (surah: Int, ayah: Int) -> Unit = { surah, _ -> onOpenSurah(surah) },
    val shortcuts: @Composable RowScope.() -> Unit = {},
    /** Whether the list pane draws the recitation player (not while a reader is beside it). */
    val showPlayer: Boolean = true,
    val onOpenReciters: () -> Unit = {},
)

/**
 * Quran home's ways out, for the tablet's list pane: Search as its own button, the rest in an
 * overflow so the pane's title keeps its room.
 */
@Composable
internal fun QuranTabletShortcuts(
    onSearch: () -> Unit,
    onSaved: () -> Unit,
    onKhatam: () -> Unit,
    onTopics: () -> Unit,
    onSettings: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    NimazIconButton(
        icon = Icons.Default.Search,
        onClick = onSearch,
        contentDescription = stringResource(R.string.quran_home_search),
    )
    Box {
        NimazIconButton(
            icon = Icons.Default.MoreVert,
            onClick = { expanded = true },
            contentDescription = stringResource(R.string.cd_more_options),
        )
        NimazDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            NimazDropdownRow(
                text = stringResource(R.string.saved),
                leadingIcon = Icons.Default.Bookmark,
                onClick = { expanded = false; onSaved() },
            )
            NimazDropdownRow(
                text = stringResource(R.string.khatam),
                leadingIcon = Icons.Default.DonutLarge,
                onClick = { expanded = false; onKhatam() },
            )
            NimazDropdownRow(
                text = stringResource(R.string.quran_home_browse_subjects),
                leadingIcon = Icons.Default.AccountTree,
                onClick = { expanded = false; onTopics() },
            )
            NimazDropdownRow(
                text = stringResource(R.string.quran_home_quran_settings),
                leadingIcon = Icons.Default.Settings,
                onClick = { expanded = false; onSettings() },
            )
        }
    }
}
