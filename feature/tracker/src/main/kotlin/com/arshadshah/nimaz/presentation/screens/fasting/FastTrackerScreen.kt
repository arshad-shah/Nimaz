package com.arshadshah.nimaz.presentation.screens.fasting

import com.arshadshah.nimaz.presentation.components.atoms.rememberToday
import android.content.res.Configuration
import com.arshadshah.nimaz.presentation.theme.AdaptiveSpacing
import com.arshadshah.nimaz.presentation.theme.nimazContentWidth
import com.arshadshah.nimaz.presentation.theme.NimazLayout
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.calendar.HijriDateCalculator
import com.arshadshah.nimaz.core.common.formatCurrency
import com.arshadshah.nimaz.domain.model.FastRecord
import com.arshadshah.nimaz.domain.model.FastStatus
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.atoms.NimazSectionHeader
import com.arshadshah.nimaz.presentation.components.atoms.NimazStatusDotStyle
import com.arshadshah.nimaz.presentation.components.molecules.RamadanBanner
import com.arshadshah.nimaz.presentation.components.molecules.RamadanCountdownCard
import com.arshadshah.nimaz.presentation.components.molecules.calendar.NimazCalendar
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuGroup
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuItem
import com.arshadshah.nimaz.presentation.foundation.calendar.SelectionStyle
import com.arshadshah.nimaz.presentation.viewmodel.tracker.FastingTrackerUiState
import com.arshadshah.nimaz.presentation.components.organisms.NimazBackTopAppBar
import com.arshadshah.nimaz.presentation.foundation.calendar.CalendarDayState
import com.arshadshah.nimaz.presentation.foundation.calendar.CalendarLegendItem
import com.arshadshah.nimaz.presentation.screens.resolve
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import com.arshadshah.nimaz.presentation.viewmodel.tracker.FastingEvent
import com.arshadshah.nimaz.presentation.viewmodel.tracker.FastingViewModel
import java.time.LocalDate
import java.time.YearMonth
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox
import androidx.compose.foundation.lazy.rememberLazyListState

// Colour constants shared with MakeupFastsScreen.kt, which was cut out of this file — hence
// `internal` rather than `private`. They are aliases onto the palette, not literals (rule 7).
internal val OrangeAccent = NimazColors.PrayerColors.Asr
internal val GreenAccent = NimazColors.Success

/**
 * How close Ramadan has to be before the countdown card appears.
 *
 * Named because two things must agree about it — the card's gate here, and the fact that during
 * Ramadan the banner takes over instead. The failure mode of disagreement is both showing at once.
 *
 * The countdown sits **below** the day card, and is a compact row rather than a hero: thirty days
 * out it led the screen as a large purple "25 days" and pushed the day being logged off the top.
 */
private const val RamadanCardWindowDays = 30

/**
 * The fasting tracker: one scroll that reports the selected day.
 *
 * The screen this replaces was a tab row over a `LazyColumn`, with the month calendar and the
 * recommended fasts folded behind a "Go deeper" menu group. Three mechanisms — tabs, expanders and
 * a menu — for a screen with five things on it. Everything is now simply on the screen, in the
 * order someone reads it: what Ramadan is doing (during Ramadan), which day you are looking at,
 * that day, how far off Ramadan is (in the month before it), the month around the day, what is
 * coming, and what you owe.
 *
 * Make-up fasts moved out entirely, to [Route.MakeupFasts][com.arshadshah.nimaz.core.navigation.Route.MakeupFasts].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FastTrackerScreen(
    onNavigateBack: () -> Unit,
    onNavigateToMakeup: () -> Unit,
    viewModel: FastingViewModel = hiltViewModel()
) {
    val state by viewModel.trackerState.collectAsStateWithLifecycle()
    val makeupState by viewModel.makeupState.collectAsStateWithLifecycle()
    val ramadanState by viewModel.ramadanState.collectAsStateWithLifecycle()
    val calendarState by viewModel.calendarState.collectAsStateWithLifecycle()

    // Sheet visibility is screen state, not ViewModel state: which sheet is open survives a
    // rotation and nothing else needs to know about it. What they *edit* comes from
    // `state.selectedRecord`, so the sheets never hold a second copy of the day.
    var exemptionSheetOpen by rememberSaveable { mutableStateOf(false) }
    var noteSheetOpen by rememberSaveable { mutableStateOf(false) }

    // "Today" is whatever the ViewModel is anchored to. Reading the clock here would let the rail
    // and the ViewModel disagree about the date across midnight.
    val clockToday by rememberToday()
    val today = if (state.isSelectedToday) state.selectedDate else clockToday

    FastExemptionSheet(
        isVisible = exemptionSheetOpen,
        date = state.selectedDate,
        initialReason = state.selectedRecord?.exemptionReason,
        onSave = { reason ->
            viewModel.onEvent(FastingEvent.SaveExemption(state.selectedDate, reason))
            exemptionSheetOpen = false
        },
        onDismiss = { exemptionSheetOpen = false },
    )

    FastNoteSheet(
        isVisible = noteSheetOpen,
        date = state.selectedDate,
        initialNote = state.selectedRecord?.note.orEmpty(),
        onSave = { note ->
            viewModel.onEvent(FastingEvent.SaveNote(state.selectedDate, note))
            noteSheetOpen = false
        },
        onDismiss = { noteSheetOpen = false },
    )

    NimazScreenScaffold(
        topBar = {
            NimazBackTopAppBar(
                title = stringResource(R.string.fasting_title),
                onBackClick = onNavigateBack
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
                // Capped and centred on a tablet (U9).
                modifier = Modifier.fillMaxSize().nimazContentWidth(AdaptiveSpacing.maxContentWidth()),
                contentPadding = PaddingValues(vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                if (ramadanState.isRamadan) {
                    item {
                        RamadanBanner(
                            fastedDays = ramadanState.fastedDays,
                            totalDays = ramadanState.fastedDays +
                                    ramadanState.missedDays + ramadanState.remainingDays,
                            currentDay = ramadanState.currentDay,
                            missedDays = ramadanState.missedDays,
                            remainingDays = ramadanState.remainingDays,
                            modifier = Modifier.padding(horizontal = NimazLayout.ScreenGutter),
                        )
                    }
                }

                item {
                    FastingWeekRail(
                        state = state,
                        today = today,
                        onSelectDate = { viewModel.onEvent(FastingEvent.SelectDate(it)) },
                        modifier = Modifier.padding(horizontal = NimazLayout.ScreenGutter),
                    )
                }

                item {
                    FastingDayCard(
                        state = state,
                        onSetStatus = {
                            viewModel.onEvent(FastingEvent.SetFastStatus(state.selectedDate, it))
                        },
                        onOpenExemption = { exemptionSheetOpen = true },
                        onOpenNote = { noteSheetOpen = true },
                        onBackToToday = { viewModel.onEvent(FastingEvent.SelectDate(today)) },
                        modifier = Modifier.padding(horizontal = NimazLayout.ScreenGutter),
                    )
                }

                if (!ramadanState.isRamadan &&
                    ramadanState.daysUntilRamadan <= RamadanCardWindowDays
                ) {
                    ramadanState.ramadanStartsOn?.let { startsOn ->
                        item {
                            RamadanCountdownCard(
                                daysAway = ramadanState.daysUntilRamadan,
                                startsOn = startsOn,
                                modifier = Modifier.padding(horizontal = NimazLayout.ScreenGutter),
                            )
                        }
                    }
                }

                item {
                    // One heading, not two: the month's count rides in the calendar's own header
                    // rather than a "Your month · N fasted" section header stacked above it.
                    Column(modifier = Modifier.padding(horizontal = NimazLayout.ScreenGutter)) {
                        FastingCalendarSection(
                            fastedCount = calendarState.records.count {
                                it.status == FastStatus.FASTED
                            },
                            records = calendarState.records,
                            selectedDate = state.selectedDate,
                            selectedMonth = calendarState.selectedMonth,
                            selectedYear = calendarState.selectedYear,
                            onPreviousMonth = {
                                val month = if (calendarState.selectedMonth == 1) 12
                                else calendarState.selectedMonth - 1
                                val year = if (calendarState.selectedMonth == 1)
                                    calendarState.selectedYear - 1 else calendarState.selectedYear
                                viewModel.onEvent(FastingEvent.SelectMonth(month, year))
                            },
                            onNextMonth = {
                                val month = if (calendarState.selectedMonth == 12) 1
                                else calendarState.selectedMonth + 1
                                val year = if (calendarState.selectedMonth == 12)
                                    calendarState.selectedYear + 1 else calendarState.selectedYear
                                viewModel.onEvent(FastingEvent.SelectMonth(month, year))
                            },
                            // Selects the day rather than opening a sheet. The day card below is
                            // where a day is edited now, so a calendar tap answers "show me that
                            // day" — the question a calendar tap actually asks.
                            onSelectDate = { viewModel.onEvent(FastingEvent.SelectDate(it)) },
                            showRamadanIndicators = ramadanState.isRamadan,
                        )
                    }
                }

                item {
                    Column {
                        NimazSectionHeader(
                            title = stringResource(R.string.fasting_coming_up),
                            trailingText = stringResource(R.string.fasting_sunnah_virtuous),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = NimazLayout.ScreenGutter),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        ComingUpRow(
                            fasts = rememberComingUpFasts(
                                records = knownRecords(
                                    calendarRecords = calendarState.records,
                                    state = state,
                                ),
                                daysUntilAyyamAlBeed = ramadanState.daysUntilAyyamAlBeed,
                                today = today,
                            ),
                            // Only a card whose day has arrived raises this (`canLog`). It selects
                            // the day so the card above shows the change, then toggles: the
                            // ViewModel clears a day that already has the status it is given, so
                            // a second tap on a logged card takes the log back off.
                            onToggleFast = { date ->
                                viewModel.onEvent(FastingEvent.SelectDate(date))
                                viewModel.onEvent(
                                    FastingEvent.SetFastStatus(date, FastStatus.FASTED)
                                )
                            },
                        )
                    }
                }

                item {
                    MakeupFastsRow(
                        pendingCount = makeupState.pendingCount,
                        fidyaPaid = makeupState.totalFidyaPaid,
                        currency = makeupState.currency,
                        onClick = onNavigateToMakeup,
                        modifier = Modifier.padding(horizontal = NimazLayout.ScreenGutter),
                    )
                }
            }
        }
    }
}

/**
 * Every record the screen holds, one per day, for the coming-up cards' "Logged" state.
 *
 * The calendar's month alone is not enough: page it to another month and today's card would read
 * "Log this fast" over a day already logged — and its tap, a toggle, would then *clear* the log.
 * The rail's window and the selected day's own record are laid over it, the selected record last
 * because it is the one read fresh for that day.
 */
internal fun knownRecords(
    calendarRecords: List<FastRecord>,
    state: FastingTrackerUiState,
): List<FastRecord> {
    val byDay = LinkedHashMap<Long, FastRecord>()
    (calendarRecords + state.weekRecords).forEach { byDay[it.date / MILLIS_PER_DAY] = it }
    val selectedDay = state.selectedDate.toEpochDay()
    if (!state.isLoading) {
        state.selectedRecord?.let { byDay[selectedDay] = it } ?: byDay.remove(selectedDay)
    }
    return byDay.values.toList()
}

/**
 * The way through to the make-up screen, and a report of what is waiting there.
 *
 * A [NimazMenuItem] in a [NimazMenuGroup], the way the prayer tracker's Qada row is built — not a
 * hand-rolled card with its own icon box, title and badge. The count is said **once**, in the
 * subtitle ("3 still to make up"); a badge repeating the same number beside it said it twice.
 */
@Composable
private fun MakeupFastsRow(
    pendingCount: Int,
    fidyaPaid: Double,
    currency: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NimazMenuGroup(modifier = modifier) {
        NimazMenuItem(
            title = stringResource(R.string.fasting_row_makeup),
            // Only the paid figure, and only once nothing is outstanding — the mapper decides
            // which of the two facts the row leads with, and returns null when neither is worth
            // saying. A row with nothing true to report gets no second line at all.
            subtitle = FastingSubtitles.makeup(
                pending = pendingCount,
                fidyaPaid = fidyaPaid.takeIf { it > 0.0 }?.let { formatCurrency(it, currency) },
            ).resolve(),
            icon = Icons.Default.Restore,
            iconTint = OrangeAccent,
            onClick = onClick,
        )
    }
}

/**
 * The month grid, with a dot per logged day.
 *
 * `NOT_FASTED` draws a **ring**: an absent dot already means "no record", so a filled dot for
 * "recorded as not fasted" would make the two indistinguishable.
 */
@Composable
private fun FastingCalendarSection(
    fastedCount: Int,
    records: List<FastRecord>,
    selectedDate: LocalDate,
    selectedMonth: Int,
    selectedYear: Int,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    showRamadanIndicators: Boolean = true,
    modifier: Modifier = Modifier
) {
    // Follows midnight rather than staying on the day the screen opened (P9).
    val today by rememberToday()
    val displayedMonth = remember(selectedMonth, selectedYear) {
        YearMonth.of(selectedYear, selectedMonth)
    }
    val daysInMonth = displayedMonth.lengthOfMonth()

    val recordMap = remember(records) {
        records.associateBy { LocalDate.ofEpochDay(it.date / MILLIS_PER_DAY) }
    }

    val ramadanDaysInMonth = remember(selectedMonth, selectedYear, showRamadanIndicators) {
        if (showRamadanIndicators) {
            (1..daysInMonth).filter { day ->
                HijriDateCalculator.isRamadan(LocalDate.of(selectedYear, selectedMonth, day))
            }.toSet()
        } else emptySet()
    }

    val futureTextColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
    val notFastedColor = MaterialTheme.colorScheme.onSurfaceVariant

    val fastedLabel = stringResource(R.string.fasting_fasted)
    val notFastingLabel = stringResource(R.string.fasting_seg_not_fasting)
    val exemptLabel = stringResource(R.string.fasting_seg_exempt)
    val owedLabel = stringResource(R.string.fasting_makeup_owed)
    val legendItems = remember(fastedLabel, notFastingLabel, exemptLabel, owedLabel) {
        listOf(
            CalendarLegendItem(NimazColors.FastingColors.Fasted, fastedLabel),
            CalendarLegendItem(
                notFastedColor, notFastingLabel, NimazStatusDotStyle.OUTLINED
            ),
            CalendarLegendItem(NimazColors.FastingColors.Exempted, exemptLabel),
            CalendarLegendItem(NimazColors.FastingColors.Makeup, owedLabel),
        )
    }

    NimazCalendar(
        displayedMonth = displayedMonth,
        selectedDate = selectedDate,
        onDateSelected = onSelectDate,
        onPreviousMonth = onPreviousMonth,
        onNextMonth = onNextMonth,
        modifier = modifier,
        headerSubtitleText = stringResource(R.string.fasting_fasted_count, fastedCount),
        // A border, as the prayer tracker's month does. A filled selection beside today's filled
        // cell made the two near-identical teal squares in dark mode.
        selectionStyle = SelectionStyle.BORDER,
        dayStateProvider = { date ->
            if (date.monthValue == selectedMonth && date.year == selectedYear) {
                val record = recordMap[date]
                val isFuture = date.isAfter(today)
                val isRamadanDay = date.dayOfMonth in ramadanDaysInMonth
                CalendarDayState(
                    indicatorColor = when (record?.status) {
                        FastStatus.FASTED -> NimazColors.FastingColors.Fasted
                        FastStatus.NOT_FASTED -> notFastedColor
                        FastStatus.EXEMPTED -> NimazColors.FastingColors.Exempted
                        FastStatus.MAKEUP_DUE -> NimazColors.FastingColors.Makeup
                        null -> null
                    },
                    indicatorStyle = if (record?.status == FastStatus.NOT_FASTED) {
                        NimazStatusDotStyle.OUTLINED
                    } else {
                        NimazStatusDotStyle.FILLED
                    },
                    backgroundColor = if (isRamadanDay) {
                        NimazColors.FastingColors.Ramadan.copy(alpha = 0.15f)
                    } else null,
                    textColor = when {
                        isRamadanDay && !isFuture -> NimazColors.FastingColors.Ramadan
                        isFuture -> futureTextColor
                        else -> null
                    },
                    fontWeight = if (isRamadanDay) FontWeight.SemiBold else null
                )
            } else CalendarDayState()
        },
        legendItems = legendItems
    )
}

private const val MILLIS_PER_DAY = 24L * 60 * 60 * 1000

// ==================== PREVIEWS ====================

@Composable
private fun MakeupRowShowcase() {
    Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MakeupFastsRow(pendingCount = 3, fidyaPaid = 24.0, currency = "GBP", onClick = {})
        MakeupFastsRow(pendingCount = 0, fidyaPaid = 24.0, currency = "GBP", onClick = {})
        MakeupFastsRow(pendingCount = 0, fidyaPaid = 0.0, currency = "GBP", onClick = {})
    }
}

@Preview(showBackground = true, widthDp = 400, name = "Makeup row — Light")
@Composable
private fun MakeupFastsRowLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) { MakeupRowShowcase() }
}

@Preview(
    showBackground = true, widthDp = 400, name = "Makeup row — Dark",
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
@Composable
private fun MakeupFastsRowDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) { MakeupRowShowcase() }
}
