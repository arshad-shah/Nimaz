package com.arshadshah.nimaz.presentation.screens.more

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Abc
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarViewMonth
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.core.navigation.Route
import com.arshadshah.nimaz.core.navigation.ScreenTags
import com.arshadshah.nimaz.core.util.WorshipReminderContent
import com.arshadshah.nimaz.core.common.formatCurrency
import com.arshadshah.nimaz.domain.model.PinnedShortcut
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButtonSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.atoms.NimazSectionHeader
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuDivider
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuGroup
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuItem
import com.arshadshah.nimaz.presentation.components.organisms.NimazTopAppBar
import com.arshadshah.nimaz.presentation.screens.about.rememberAppPromotion
import com.arshadshah.nimaz.presentation.screens.resolve
import com.arshadshah.nimaz.presentation.viewmodel.more.MoreEvent
import com.arshadshah.nimaz.presentation.viewmodel.more.MoreUiState
import com.arshadshah.nimaz.presentation.viewmodel.more.MoreViewModel
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox
import androidx.compose.foundation.lazy.rememberLazyListState

/**
 * The menu every feature that is not a bottom-nav tab is reached from.
 *
 * Every row names its [Route] and hands it to [onNavigate]; the host decides what navigating
 * means (a push on a phone, a detail pane on a tablet for About and Help — see
 * `AdaptiveMoreScreen`). Rate and Share stay on this screen, as they do on About.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreMenuScreen(
    onNavigate: (Route) -> Unit,
    viewModel: MoreViewModel = hiltViewModel(),
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showPinSheet by remember { mutableStateOf(false) }
    val promotion = rememberAppPromotion()
    promotion.ShareSheet()

    // The countdown to the next worship window is a snapshot, not a live flow, and this
    // ViewModel outlives a trip to another screen — it is scoped to the back-stack entry. Asking
    // on every resume, the first included, is the only place it is resolved: coming back to More
    // after an hour must not show an hour-old "in 5h 12m", and no timer runs behind the menu.
    LifecycleResumeEffect(Unit) {
        viewModel.onEvent(MoreEvent.Refresh)
        onPauseOrDispose { }
    }

    if (showPinSheet) {
        PinnedShortcutsSheet(
            pinned = state.pinnedShortcuts,
            onToggle = { viewModel.onEvent(MoreEvent.TogglePin(it)) },
            onDismiss = { showPinSheet = false },
        )
    }

    NimazScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            NimazTopAppBar(
                title = stringResource(R.string.more),
                actions = {
                    NimazIconButton(
                        icon = Icons.Default.Settings,
                        onClick = { onNavigate(Route.Settings) },
                        contentDescription = stringResource(R.string.settings),
                    )
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { paddingValues ->
        val scrollbarState = rememberLazyListState()
        NimazScrollbarBox(
            state = scrollbarState,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
        ) {
            LazyColumn(
                state = scrollbarState,
                modifier = Modifier.fillMaxSize().testTag(ScreenTags.MoreList).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item { Spacer(modifier = Modifier.height(4.dp)) }

                // Pinned shortcuts — above the first section, because reaching them without
                // scrolling is the entire point.
                item {
                    NimazSectionHeader(
                        title = stringResource(R.string.more_pinned_title),
                        trailingContent = {
                            NimazIconButton(
                                icon = Icons.Default.Edit,
                                onClick = { showPinSheet = true },
                                contentDescription = stringResource(R.string.more_pinned_edit),
                                size = NimazIconButtonSize.SMALL,
                            )
                        }
                    )
                }
                item {
                    PinnedShortcutRow(pinned = state.pinnedShortcuts, onNavigate = onNavigate)
                }

                // Daily Practice Section
                item {
                    NimazSectionHeader(title = stringResource(R.string.daily_practice))
                }
                item {
                    NimazMenuGroup {
                        // First, because it gathers what every row below it records.
                        NimazMenuItem(
                            title = stringResource(R.string.statistics),
                            subtitle = stringResource(R.string.more_statistics_subtitle),
                            icon = Icons.Outlined.Insights,
                            iconTint = MoreSectionTints.dailyPractice,
                            onClick = { onNavigate(Route.Statistics()) }
                        )
                        NimazMenuDivider()
                        NimazMenuItem(
                            title = stringResource(R.string.prayer_tracker),
                            subtitle = MoreSubtitles.prayerTracker(
                                logged = state.prayersLogged,
                                total = state.prayersTrackable ?: 0,
                            ).resolve(),
                            icon = Icons.Default.Schedule,
                            iconTint = MoreSectionTints.dailyPractice,
                            onClick = { onNavigate(Route.PrayerTracker) }
                        )
                        NimazMenuDivider()
                        NimazMenuItem(
                            title = stringResource(R.string.fasting),
                            subtitle = MoreSubtitles.fasting(state.pendingMakeupFasts).resolve(),
                            icon = Icons.Default.Fastfood,
                            iconTint = MoreSectionTints.dailyPractice,
                            onClick = { onNavigate(Route.FastingHome) }
                        )
                        NimazMenuDivider()
                        NimazMenuItem(
                            title = stringResource(R.string.night_worship_title),
                            subtitle = MoreSubtitles.nightWorship(
                                nameRes = state.nextWorship?.let(WorshipReminderContent::nameRes),
                                minutesUntil = state.minutesUntilNextWorship,
                            ).resolve(),
                            icon = Icons.Default.Bedtime,
                            iconTint = MoreSectionTints.dailyPractice,
                            onClick = { onNavigate(Route.NightWorship) }
                        )
                        NimazMenuDivider()
                        NimazMenuItem(
                            title = stringResource(R.string.khatam_quran),
                            subtitle = MoreSubtitles.khatam(
                                juz = state.khatamJuz,
                                daysAgainstPace = state.khatamDaysAgainstPace,
                            ).resolve(),
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            iconTint = MoreSectionTints.dailyPractice,
                            onClick = { onNavigate(Route.KhatamList) }
                        )
                    }
                }

                // Learning Section
                item {
                    NimazSectionHeader(title = stringResource(R.string.learning))
                }
                item {
                    NimazMenuGroup {
                        NimazMenuItem(
                            title = stringResource(R.string.learn_pray_title),
                            subtitle = stringResource(R.string.learn_pray_subtitle),
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            iconTint = MoreSectionTints.learning,
                            onClick = { onNavigate(Route.LearnToPray) },
                        )
                        NimazMenuDivider()
                        NimazMenuItem(
                            title = stringResource(R.string.qaida),
                            subtitle = MoreSubtitles.qaida(
                                currentLesson = state.qaidaLesson,
                                totalLessons = state.qaidaTotalLessons ?: 0,
                            ).resolve(),
                            icon = Icons.Default.Abc,
                            iconTint = MoreSectionTints.learning,
                            onClick = { onNavigate(Route.QaidaHome) }
                        )
                        NimazMenuDivider()
                        // No subtitle from here down: these are reference collections with nothing
                        // true to report about them. Restating the title is what was removed.
                        // One row for what used to be three — "Allah's 99 Names", "Prophet's 99
                        // Names" and "Prophets of Islam" are three tabs of one screen now, and
                        // this is the one place a reader looks for any of them.
                        NimazMenuItem(
                            title = stringResource(R.string.names_title),
                            subtitle = stringResource(R.string.names_more_subtitle),
                            icon = Icons.Default.AutoAwesome,
                            iconTint = MoreSectionTints.learning,
                            onClick = { onNavigate(Route.Names()) }
                        )
                        NimazMenuDivider()
                        NimazMenuItem(
                            title = stringResource(R.string.hadith),
                            icon = Icons.Default.FormatQuote,
                            iconTint = MoreSectionTints.learning,
                            onClick = { onNavigate(Route.HadithHome) }
                        )
                        NimazMenuDivider()
                        NimazMenuItem(
                            title = stringResource(R.string.duas),
                            icon = ImageVector.vectorResource(R.drawable.ic_dua),
                            iconTint = MoreSectionTints.learning,
                            onClick = { onNavigate(Route.DuaHome) }
                        )
                        NimazMenuDivider()
                        NimazMenuItem(
                            title = stringResource(R.string.tafseer),
                            icon = Icons.AutoMirrored.Filled.Article,
                            iconTint = MoreSectionTints.learning,
                            onClick = { onNavigate(Route.TafseerChapters) }
                        )
                    }
                }

                // Tools Section
                item {
                    NimazSectionHeader(title = stringResource(R.string.tools))
                }
                item {
                    NimazMenuGroup {
                        NimazMenuItem(
                            title = stringResource(R.string.calendar),
                            subtitle = MoreSubtitles.islamicCalendar(state.hijriToday).resolve(),
                            icon = Icons.Default.CalendarMonth,
                            iconTint = MoreSectionTints.tools,
                            onClick = { onNavigate(Route.IslamicCalendar) }
                        )
                        NimazMenuDivider()
                        NimazMenuItem(
                            title = stringResource(R.string.prayer_times),
                            icon = Icons.Default.Mosque,
                            iconTint = MoreSectionTints.tools,
                            onClick = { onNavigate(Route.PrayerTimes) }
                        )
                        NimazMenuDivider()
                        NimazMenuItem(
                            title = stringResource(R.string.monthly_prayer_times),
                            icon = Icons.Default.CalendarViewMonth,
                            iconTint = MoreSectionTints.tools,
                            onClick = { onNavigate(Route.MonthlyPrayerTimes) }
                        )
                        NimazMenuDivider()
                        NimazMenuItem(
                            title = stringResource(R.string.zakat),
                            subtitle = state.zakatSubtitle(),
                            icon = Icons.Default.Calculate,
                            iconTint = MoreSectionTints.tools,
                            onClick = { onNavigate(Route.ZakatCalculator) }
                        )
                    }
                }

                // Support Section
                item {
                    NimazSectionHeader(title = stringResource(R.string.support))
                }
                item {
                    NimazMenuGroup {
                        NimazMenuItem(
                            title = stringResource(R.string.about_nimaz),
                            icon = Icons.Default.Info,
                            onClick = { onNavigate(Route.SettingsAbout) }
                        )
                        NimazMenuDivider()
                        NimazMenuItem(
                            title = stringResource(R.string.help_support),
                            icon = Icons.AutoMirrored.Filled.Help,
                            onClick = { onNavigate(Route.SettingsHelp) }
                        )
                        NimazMenuDivider()
                        NimazMenuItem(
                            title = stringResource(R.string.share_app),
                            icon = Icons.Default.Share,
                            onClick = promotion::share
                        )
                        NimazMenuDivider()
                        NimazMenuItem(
                            title = stringResource(R.string.rate_us),
                            icon = Icons.Default.Star,
                            onClick = promotion::rate
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}

/**
 * The pinned pills.
 *
 * A `LazyRow` rather than a grid: the grid alternative broke at the largest font scale and in
 * German and Turkish, where two of these labels are half again as long. Scrolling degrades
 * gracefully where a fixed grid does not.
 *
 * Each pill is `NimazCard(onClick = …)`, never a `Modifier.clickable` wrapped around a card — a
 * wrapping clickable paints a sharp-cornered ripple that ignores the card's radius (rule 8).
 */
@Composable
private fun PinnedShortcutRow(pinned: List<PinnedShortcut>, onNavigate: (Route) -> Unit) {
    if (pinned.isEmpty()) {
        Text(
            text = stringResource(R.string.more_pins_empty),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 4.dp),
        )
        return
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(pinned, key = { it.key }) { shortcut ->
            NimazCard(onClick = { onNavigate(shortcut.route()) }) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NimazIcon(imageVector = shortcut.icon(), contentDescription = null)
                    Text(
                        text = stringResource(shortcut.labelRes()),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

/** The route a pin opens — the same one its menu row does. Exhaustive, so a new shortcut must say. */
internal fun PinnedShortcut.route(): Route = when (this) {
    PinnedShortcut.TASBIH -> Route.TasbihHome
    PinnedShortcut.PRAYER_TRACKER -> Route.PrayerTracker
    PinnedShortcut.KHATAM -> Route.KhatamList
    PinnedShortcut.ZAKAT -> Route.ZakatCalculator
    PinnedShortcut.QIBLA -> Route.Qibla
    PinnedShortcut.FASTING -> Route.FastingHome
    PinnedShortcut.NIGHT_WORSHIP -> Route.NightWorship
    PinnedShortcut.QAIDA -> Route.QaidaHome
    PinnedShortcut.ISLAMIC_CALENDAR -> Route.IslamicCalendar
    PinnedShortcut.STATISTICS -> Route.Statistics()
}

/** The same icon the destination's own menu row carries, so a pill is recognisable as it. */
private fun PinnedShortcut.icon(): ImageVector = when (this) {
    PinnedShortcut.TASBIH -> Icons.Default.RadioButtonChecked
    PinnedShortcut.PRAYER_TRACKER -> Icons.Default.Schedule
    PinnedShortcut.KHATAM -> Icons.AutoMirrored.Filled.MenuBook
    PinnedShortcut.ZAKAT -> Icons.Default.Calculate
    PinnedShortcut.QIBLA -> Icons.Default.Explore
    PinnedShortcut.FASTING -> Icons.Default.Fastfood
    PinnedShortcut.NIGHT_WORSHIP -> Icons.Default.Bedtime
    PinnedShortcut.QAIDA -> Icons.Default.Abc
    PinnedShortcut.ISLAMIC_CALENDAR -> Icons.Default.CalendarMonth
    PinnedShortcut.STATISTICS -> Icons.Outlined.Insights
}

/**
 * Zakat's subtitle, which needs the amount formatted before the mapper can phrase it.
 *
 * The formatting stays here rather than in the ViewModel: `formatCurrency` is presentation, and
 * the mapper takes a `String` precisely so the layer that knows the user's currency is the one
 * that renders it.
 */
@Composable
private fun MoreUiState.zakatSubtitle(): String? = MoreSubtitles.zakat(
    loaded = zakatHistoryLoaded,
    dueThisYear = zakatDueThisYear?.let { formatCurrency(it, zakatCurrency) },
).resolve()

/**
 * One tint per section of the More menu.
 *
 * Every one of the seventeen icon wells used to be `onPrimaryContainer` — the same grey on a
 * screen whose whole job is to distinguish seventeen destinations. The colour now says which
 * group a row is in, reinforcing the section header rather than repeating it.
 *
 * **Per section, not per feature.** Colour as identity — a hue per destination, matching the
 * accent of the screen it opens — was the alternative, and it is a seventeen-colour palette that
 * needs a decision every time a feature is added. Grouping needs none: a new row inherits its
 * section's tint.
 *
 * All four come from tokens the theme already defines, so a theme change still reaches them.
 * Support keeps the neutral: it is not a feature, and colouring it would say it were.
 */
private object MoreSectionTints {
    val dailyPractice: Color
        @Composable get() = MaterialTheme.colorScheme.primary

    val learning: Color
        @Composable get() = MaterialTheme.colorScheme.tertiary

    val tools: Color
        @Composable get() = NimazColors.Success
}
