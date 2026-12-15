package com.arshadshah.nimaz.presentation.screens.prayer

import com.arshadshah.nimaz.core.monitoring.AppAnalytics
import androidx.compose.ui.text.style.TextOverflow
import com.arshadshah.nimaz.core.monitoring.CrashReporter
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.core.share.ContentShareManager
import com.arshadshah.nimaz.domain.calendar.HijriDateCalculator
import com.arshadshah.nimaz.domain.calendar.UserHijriCalendar
import com.arshadshah.nimaz.core.util.PrayerTimesPdfExporter
import com.arshadshah.nimaz.core.common.formatClockTime
import com.arshadshah.nimaz.core.common.nextPrayerIndexAt
import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.core.common.PrayerSlot
import com.arshadshah.nimaz.core.common.NextPrayerRules
import com.arshadshah.nimaz.core.common.formatFastLength
import com.arshadshah.nimaz.core.common.formatMonthYear
import com.arshadshah.nimaz.domain.model.DayPrayerTimes
import com.arshadshah.nimaz.domain.model.IslamicEvent
import com.arshadshah.nimaz.domain.model.IslamicEventType
import com.arshadshah.nimaz.domain.model.IslamicEvents
import com.arshadshah.nimaz.presentation.components.atoms.NavArrowDirection
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadge
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeDefaults
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeEmphasis
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardDefaults
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconVariant
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcons
import com.arshadshah.nimaz.presentation.components.atoms.NimazNavArrowButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.atoms.TickResolution
import com.arshadshah.nimaz.presentation.components.atoms.clockTimeText
import com.arshadshah.nimaz.presentation.components.atoms.rememberNow
import kotlin.time.Instant
import com.arshadshah.nimaz.presentation.components.molecules.NimazDropdownMenu
import com.arshadshah.nimaz.presentation.components.molecules.NimazDropdownRow
import com.arshadshah.nimaz.presentation.components.organisms.NimazBackTopAppBar
import com.arshadshah.nimaz.presentation.theme.LocalUse24HourFormat
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.theme.NimazCornerRadius
import com.arshadshah.nimaz.presentation.theme.NimazSpacing
import com.arshadshah.nimaz.presentation.viewmodel.prayer.MonthlyPrayerTimesEvent
import com.arshadshah.nimaz.presentation.viewmodel.prayer.MonthlyPrayerTimesUiState
import com.arshadshah.nimaz.presentation.viewmodel.prayer.MonthlyPrayerTimesViewModel
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox
import androidx.compose.foundation.lazy.rememberLazyListState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthlyPrayerTimesScreen(
    onNavigateBack: () -> Unit,
    viewModel: MonthlyPrayerTimesViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Captured from the composition so the (non-composable) PDF export can honour the preference.
    val use24HourForExport = LocalUse24HourFormat.current
    var exportMenuExpanded by remember { mutableStateOf(false) }
    // Resolved in composition because the PDF export is not a composable and cannot read
    // resources; the ViewModel deliberately does not hardcode a city name.
    val pdfLocationName = locationLabel(state)
    val canExport = !state.isLoading && state.dayPrayerTimes.isNotEmpty()

    fun shareRows(rows: List<DayPrayerTimes>) {
        if (rows.isEmpty()) return
        viewModel.onEvent(MonthlyPrayerTimesEvent.ExportStarted)
        val startedAt = System.nanoTime()
        runCatching {
            val pdfRows = rows.map {
                PrayerTimesPdfExporter.Row(
                    it.date,
                    listOf(it.fajr, it.sunrise, it.dhuhr, it.asr, it.maghrib, it.isha)
                        .map { t -> t?.let { i -> exportClock(i, use24HourForExport) } ?: "--:--" },
                    fastMinutes = it.fastMinutes,
                )
            }
            val file = PrayerTimesPdfExporter.export(
                context = context,
                locationName = pdfLocationName,
                methodLabel = state.methodLabel,
                rows = pdfRows,
                hijriDayOffset = state.hijriDayOffset,
                latitude = state.latitude,
                longitude = state.longitude,
            )
            ContentShareManager.shareFile(
                context,
                file,
                mimeType = "application/pdf",
            )
        }.onSuccess {
            viewModel.onEvent(
                MonthlyPrayerTimesEvent.ExportCompleted((System.nanoTime() - startedAt) / 1_000_000)
            )
        }.onFailure { viewModel.onEvent(MonthlyPrayerTimesEvent.ExportFailed(it)) }
    }

    // The Ramadan timetable is computed off the main thread and lands in state; take it, share
    // it, and tell the ViewModel it is consumed so a recomposition cannot fire the sheet twice.
    LaunchedEffect(state.ramadanExport) {
        state.ramadanExport?.let { rows ->
            shareRows(rows)
            viewModel.onEvent(MonthlyPrayerTimesEvent.RamadanExportConsumed)
        }
    }

    NimazScreenScaffold(
        topBar = {
            NimazBackTopAppBar(
                title = stringResource(R.string.monthly_prayer_times),
                onBackClick = onNavigateBack,
                actions = {
                    NimazIconButton(
                        icon = Icons.Default.Share,
                        onClick = { exportMenuExpanded = true },
                        contentDescription = stringResource(R.string.export_as_pdf),
                        enabled = canExport,
                    )
                    // Short export chooser → anchored dropdown menu (was a bottom sheet).
                    NimazDropdownMenu(
                        expanded = exportMenuExpanded,
                        onDismissRequest = { exportMenuExpanded = false },
                    ) {
                        NimazDropdownRow(
                            text = stringResource(R.string.monthly_this_month),
                            description = "${state.currentMonth?.formatMonthYear().orEmpty()} · ${
                                pluralStringResource(
                                    R.plurals.days_count_format,
                                    state.dayPrayerTimes.size,
                                    state.dayPrayerTimes.size
                                )
                            }",
                            leadingIcon = Icons.Default.CalendarMonth,
                            onClick = {
                                exportMenuExpanded = false
                                shareRows(state.dayPrayerTimes)
                            },
                        )
                        state.ramadanHijriYear?.let { ramadanYear ->
                            NimazDropdownRow(
                                text = stringResource(R.string.ramadan_year_format, ramadanYear),
                                description = stringResource(R.string.monthly_full_month_subtitle),
                                leadingIcon = Icons.Default.DarkMode,
                                onClick = {
                                    exportMenuExpanded = false
                                    viewModel.onEvent(
                                        MonthlyPrayerTimesEvent.PrepareRamadanExport
                                    )
                                },
                            )
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Pinned month-navigation header — stays put while the list scrolls.
            MonthNavigationHeader(
                monthYear = state.currentMonth?.formatMonthYear().orEmpty(),
                hijriLabel = state.currentMonth
                    ?.let { hijriRangeLabel(it, state.hijriDayOffset) }.orEmpty(),
                locationName = locationLabel(state),
                isRamadan = state.ramadanHijriYear != null,
                onPrevious = { viewModel.onEvent(MonthlyPrayerTimesEvent.PreviousMonth) },
                onNext = { viewModel.onEvent(MonthlyPrayerTimesEvent.NextMonth) }
            )

            val today = LocalDate.now()
            val scrollbarState = rememberLazyListState()
            // Today opens expanded, but the list opened at the 1st: on the 12th today's times were
            // eleven rows below the fold, and the screen read as a list of dates with no times
            // (#788). Bring today into view whenever the month on screen contains it.
            val todayIndex = state.dayPrayerTimes.indexOfFirst { it.date == today }
            LaunchedEffect(state.currentMonth, todayIndex) {
                if (todayIndex >= 0) scrollbarState.scrollToItem(todayIndex)
            }
            NimazScrollbarBox(
                state = scrollbarState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                LazyColumn(
                    state = scrollbarState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = NimazSpacing.Large,
                        vertical = NimazSpacing.Small
                    ),
                    verticalArrangement = Arrangement.spacedBy(NimazSpacing.Small)
                ) {
                    items(state.dayPrayerTimes, key = { it.date.toEpochDay() }) { dayTimes ->
                        DayPrayerCard(
                            dayTimes = dayTimes,
                            hijriDayOffset = state.hijriDayOffset,
                            isToday = dayTimes.date == today,
                            isExpanded = dayTimes.date == state.expandedDay,
                            onClick = {
                                viewModel.onEvent(
                                    MonthlyPrayerTimesEvent.ToggleDayExpanded(dayTimes.date)
                                )
                            }
                        )
                    }

                    item {
                        Spacer(modifier = Modifier.height(NimazSpacing.Large))
                    }
                }
            }
        }
    }
}

/**
 * The Hijri months a Gregorian month spans, by full name — "Jumada al-Thani – Rajab 1448". It
 * read "Jum – Rajab 1448", and "Jum" is both Jumadas. The same label as the calendar's header.
 */
internal fun hijriRangeLabel(month: YearMonth, hijriDayOffset: Int): String {
    val first = UserHijriCalendar.hijriOf(month.atDay(1), hijriDayOffset)
    val last = UserHijriCalendar.hijriOf(month.atEndOfMonth(), hijriDayOffset)
    return HijriDateCalculator.spanLabel(first.month, first.year, last.month, last.year)
}

@Composable
private fun MonthNavigationHeader(
    monthYear: String,
    hijriLabel: String,
    locationName: String,
    isRamadan: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = NimazSpacing.Large, vertical = NimazSpacing.Small)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NimazNavArrowButton(
                    direction = NavArrowDirection.PREVIOUS,
                    onClick = onPrevious,
                    contentDescription = stringResource(R.string.cd_previous_month),
                    size = 44.dp
                )

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = monthYear,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = hijriLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        // Full names can wrap at large text; a wrapped line stays centred.
                        textAlign = TextAlign.Center
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 1.dp)
                    ) {
                        NimazIcon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            variant = NimazIconVariant.MUTED,
                            size = NimazIconSize.EXTRA_SMALL
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = locationName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                NimazNavArrowButton(
                    direction = NavArrowDirection.NEXT,
                    onClick = onNext,
                    contentDescription = stringResource(R.string.cd_next_month),
                    size = 44.dp
                )
            }

            if (isRamadan) {
                NimazBadge(
                    text = stringResource(R.string.ramadan_month_label),
                    modifier = Modifier
                        .padding(top = NimazSpacing.Small)
                        .align(Alignment.CenterHorizontally),
                    size = NimazBadgeSize.SMALL,
                    colors = NimazBadgeDefaults.feature(
                        color = NimazColors.Secondary,
                        emphasis = NimazBadgeEmphasis.SOFT
                    )
                )
            }
        }
    }
}

private data class PrayerTimeEntry(
    val name: String,
    val time: String,
    val color: Color
)

/** The day's six instants in the card's order — Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha. */
private fun DayPrayerTimes.instants(): List<Instant?> =
    listOf(fajr, sunrise, dhuhr, asr, maghrib, isha)

/**
 * Which of [times] comes next at [now], as an index into [times], or -1 once every one has passed
 * (or none could be computed). A day that has no time for one prayer still names the next one it
 * does have. The choice itself is `nextPrayerIndexAt`, the clock Home's "next prayer" uses, but
 * with Sunrise left out: the row names the next *prayer*, and Sunrise is not one (owner decision,
 * 2026-12-15) — between Fajr and sunrise it says Dhuhr.
 */
internal fun nextPrayerIndexOf(times: List<Instant?>, now: Instant): Int {
    val known = times.withIndex()
        .mapNotNull { (index, time) -> time?.let { index to it } }
        .sortedBy { it.second }
    val slots = known.map { (index, at) ->
        PrayerSlot(at = at, type = if (index == SUNRISE_INDEX) PrayerType.SUNRISE else null)
    }
    val next = nextPrayerIndexAt(slots, now, PrayersOnly)
    return if (next < 0) -1 else known[next].first
}

/** Sunrise's place in [DayPrayerTimes.instants]. */
private const val SUNRISE_INDEX = 1

/** The five prayers, and nothing after Isha: today's row falls back to Fajr/Isha then. */
private val PrayersOnly = NextPrayerRules(countSunrise = false, rollToTomorrow = false)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayPrayerCard(
    dayTimes: DayPrayerTimes,
    hijriDayOffset: Int,
    isToday: Boolean,
    isExpanded: Boolean,
    onClick: () -> Unit
) {
    val prayers = listOf(
        PrayerTimeEntry(
            stringResource(R.string.prayer_fajr),
            dayTimes.fajr?.let { clockTimeText(it) } ?: "--:--",
            NimazColors.PrayerColors.Fajr
        ),
        PrayerTimeEntry(
            stringResource(R.string.prayer_sunrise),
            dayTimes.sunrise?.let { clockTimeText(it) } ?: "--:--",
            NimazColors.PrayerColors.Sunrise
        ),
        PrayerTimeEntry(
            stringResource(R.string.prayer_dhuhr),
            dayTimes.dhuhr?.let { clockTimeText(it) } ?: "--:--",
            NimazColors.PrayerColors.Dhuhr
        ),
        PrayerTimeEntry(
            stringResource(R.string.prayer_asr),
            dayTimes.asr?.let { clockTimeText(it) } ?: "--:--",
            NimazColors.PrayerColors.Asr
        ),
        PrayerTimeEntry(
            stringResource(R.string.prayer_maghrib),
            dayTimes.maghrib?.let { clockTimeText(it) } ?: "--:--",
            NimazColors.PrayerColors.Maghrib
        ),
        PrayerTimeEntry(
            stringResource(R.string.prayer_isha),
            dayTimes.isha?.let { clockTimeText(it) } ?: "--:--",
            NimazColors.PrayerColors.Isha
        )
    )

    // The subtitle says the times people look up without opening the row (#788): the day's
    // first and last prayer, or — on today's row — the next one, from the same clock Home uses.
    // The Hijri date it used to repeat stays in the date tile.
    val nextIndex = if (isToday) {
        val now by rememberNow(TickResolution.MINUTES)
        nextPrayerIndexOf(dayTimes.instants(), now)
    } else -1
    val subtitle = if (nextIndex >= 0) {
        val next = prayers[nextIndex]
        stringResource(R.string.monthly_day_next_prayer_format, next.name, next.time)
    } else {
        val fajr = prayers.first()
        val isha = prayers.last()
        stringResource(R.string.monthly_day_first_last_format, fajr.name, fajr.time, isha.name, isha.time)
    }

    val hijri = UserHijriCalendar.hijriOf(dayTimes.date, hijriDayOffset)
    val event = IslamicEvents.events
        .filter { it.hijriMonth == hijri.month && it.hijriDay == hijri.day }
        .maxByOrNull { it.priority }
    val fast = if (hijri.month == 9) dayTimes.fastMinutes?.let { formatFastLength(it) } else null

    NimazCard(
        onClick = onClick,
        // A day row sits directly on the page background: elevation carries the card
        // boundary (in light mode `surfaceContainer` on `background` is nearly invisible).
        // Today is an ordinary card too. Its header says so — the filled date tile and
        // "Today ·" — and nothing else does: a tint over the whole card (it used to carry a
        // primary-container gradient behind the six prayer tiles as well) marks nothing more
        // once it is open, because only one day can be open at a time.
        style = NimazCardStyle.ELEVATED,
        shape = RoundedCornerShape(NimazCornerRadius.Large),
        colors = NimazCardDefaults.colors(container = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            DayMetaRow(
                date = dayTimes.date,
                hijriDay = hijri.day,
                hijriMonth = hijri.month,
                subtitle = subtitle,
                event = event,
                fast = fast,
                isToday = isToday,
                isExpanded = isExpanded
            )

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                ExpandedPrayerGrid(prayers = prayers)
            }
        }
    }
}

@Composable
private fun DayMetaRow(
    date: LocalDate,
    hijriDay: Int,
    hijriMonth: Int,
    subtitle: String,
    event: IslamicEvent?,
    fast: String?,
    isToday: Boolean,
    isExpanded: Boolean
) {
    val locale = LocalLocale.current.platformLocale
    val onColor = MaterialTheme.colorScheme.onSurface
    val weekdayShort = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
    val monthName = date.month.getDisplayName(TextStyle.FULL, locale)
    val hijriShort = "$hijriDay ${HijriDateCalculator.getHijriMonthName(hijriMonth).take(3)}"

    val titleLine =
        (if (isToday) stringResource(R.string.today) + " · " else "") + "$weekdayShort, ${date.dayOfMonth} $monthName"
    val fastLabel = fast?.let { stringResource(R.string.monthly_fast_length_format, it) }.orEmpty()
    val subLine = buildString {
        append(subtitle)
        if (fast != null) append(" · " + fastLabel)
    }

    val rotation by animateFloatAsState(if (isExpanded) 180f else 0f, label = "chevron")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = NimazSpacing.Medium, vertical = NimazSpacing.Small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NimazSpacing.Medium)
    ) {
        DayBadge(
            dayNumber = date.dayOfMonth.toString(),
            dayOfWeek = weekdayShort,
            hijri = hijriShort,
            isToday = isToday
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = titleLine,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = onColor
            )
            Text(
                text = subLine,
                style = MaterialTheme.typography.labelMedium,
                color = onColor.copy(alpha = 0.7f)
            )
            if (event != null) {
                EventTag(event = event)
            }
        }

        NimazIcon(
            imageVector = NimazIcons.Expand,
            contentDescription = stringResource(if (isExpanded) R.string.cd_collapse else R.string.cd_expand),
            tint = onColor.copy(alpha = 0.6f),
            modifier = Modifier.rotate(rotation)
        )
    }
}

@Composable
private fun EventTag(event: IslamicEvent) {
    val color = eventAccent(event.eventType)
    // A Material star for holidays, not a "★" glyph in the text (U13).
    NimazBadge(
        text = event.nameEnglish,
        icon = if (event.eventType == IslamicEventType.HOLIDAY) Icons.Default.Star else null,
        modifier = Modifier.padding(top = 4.dp),
        size = NimazBadgeSize.SMALL,
        colors = NimazBadgeDefaults.feature(
            color = color,
            emphasis = NimazBadgeEmphasis.SOFT
        )
    )
}

private fun eventAccent(type: IslamicEventType): Color = when (type) {
    IslamicEventType.HOLIDAY -> NimazColors.Gold500
    IslamicEventType.NIGHT -> NimazColors.PrayerColors.Isha
    IslamicEventType.FAST -> NimazColors.Primary
    IslamicEventType.HISTORICAL -> NimazColors.PrayerColors.Fajr
}

@Composable
private fun DayBadge(
    dayNumber: String,
    dayOfWeek: String,
    hijri: String,
    isToday: Boolean
) {
    val textColor = if (isToday) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val hijriColor =
        if (isToday) textColor.copy(alpha = 0.85f) else MaterialTheme.colorScheme.primary

    // Nested inside the day card → outlined, no elevation. The primary fill is
    // reserved for the "today" selection.
    NimazCard(
        modifier = Modifier.width(52.dp),
        style = NimazCardStyle.OUTLINED,
        shape = RoundedCornerShape(NimazCornerRadius.Medium),
        selected = isToday,
        colors = NimazCardDefaults.selectable(
            container = MaterialTheme.colorScheme.surface,
            activeContainer = MaterialTheme.colorScheme.primary,
            activeBorder = MaterialTheme.colorScheme.primary,
        )
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = NimazSpacing.Small, horizontal = NimazSpacing.ExtraSmall)
        ) {
            Text(
                text = dayNumber,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = textColor
            )
            Text(
                text = dayOfWeek,
                style = MaterialTheme.typography.labelSmall,
                color = textColor.copy(alpha = 0.8f)
            )
            Text(
                text = hijri,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = hijriColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ExpandedPrayerGrid(prayers: List<PrayerTimeEntry>) {
    // The same on every day, today included: the tiles sit on the card's own surface.
    val textColor = MaterialTheme.colorScheme.onSurface
    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = NimazSpacing.Medium,
                end = NimazSpacing.Medium,
                bottom = NimazSpacing.Medium
            )
    ) {
        // Divider
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(dividerColor)
        )

        Spacer(modifier = Modifier.height(NimazSpacing.Medium))

        // 2-column grid of all 6 prayer times
        for (rowIndex in 0..2) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = NimazSpacing.ExtraSmall),
                horizontalArrangement = Arrangement.spacedBy(NimazSpacing.Medium)
            ) {
                val leftPrayer = prayers[rowIndex * 2]
                val rightPrayer = prayers[rowIndex * 2 + 1]

                PrayerTimeItem(
                    entry = leftPrayer,
                    textColor = textColor,
                    modifier = Modifier.weight(1f)
                )
                PrayerTimeItem(
                    entry = rightPrayer,
                    textColor = textColor,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PrayerTimeItem(
    entry: PrayerTimeEntry,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    // A cell nested inside the day card → outlined, no fill: it sits on the card's surface.
    // (A 5% tint was invisible in light mode.)
    NimazCard(
        modifier = modifier,
        style = NimazCardStyle.OUTLINED,
        shape = RoundedCornerShape(NimazCornerRadius.Small),
        colors = NimazCardDefaults.colors(
            container = Color.Transparent,
            content = textColor,
            border = textColor.copy(alpha = 0.25f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = NimazSpacing.Small, vertical = NimazSpacing.Small),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(NimazSpacing.Small)
        ) {
            // Color indicator bar
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(28.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(entry.color)
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = textColor.copy(alpha = 0.7f)
                )
                Text(
                    text = entry.time,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = textColor
                )
            }
        }
    }
}

// --- Previews ---

private val sampleDayPrayerTimes = DayPrayerTimes(
    date = LocalDate.of(2026, 1, 15),
    fajr = previewInstant(5, 45),
    sunrise = previewInstant(7, 12),
    dhuhr = previewInstant(12, 30),
    asr = previewInstant(15, 15),
    maghrib = previewInstant(17, 48),
    isha = previewInstant(19, 18)
)

private val sampleTodayPrayerTimes = DayPrayerTimes(
    date = LocalDate.now(),
    fajr = previewInstant(5, 42),
    sunrise = previewInstant(7, 10),
    dhuhr = previewInstant(12, 28),
    asr = previewInstant(15, 12),
    maghrib = previewInstant(17, 45),
    isha = previewInstant(19, 15)
)

@Preview(showBackground = true, name = "Month Navigation Header")
@Composable
private fun MonthNavigationHeaderPreview() {
    MaterialTheme {
        MonthNavigationHeader(
            monthYear = "March 2026",
            hijriLabel = "Sha'ban – Ramadan 1447",
            locationName = "Dublin, Ireland",
            isRamadan = true,
            onPrevious = {},
            onNext = {}
        )
    }
}

@Preview(showBackground = true, name = "Day Card - Regular")
@Composable
private fun DayPrayerCardPreview() {
    MaterialTheme {
        DayPrayerCard(
            dayTimes = sampleDayPrayerTimes,
            hijriDayOffset = 0,
            isToday = false,
            isExpanded = false,
            onClick = {}
        )
    }
}

@Preview(showBackground = true, name = "Day Card - Today")
@Composable
private fun DayPrayerCardTodayPreview() {
    MaterialTheme {
        DayPrayerCard(
            dayTimes = sampleTodayPrayerTimes,
            hijriDayOffset = 0,
            isToday = true,
            isExpanded = false,
            onClick = {}
        )
    }
}

@Preview(showBackground = true, name = "Day Card - Expanded")
@Composable
private fun DayPrayerCardExpandedPreview() {
    MaterialTheme {
        DayPrayerCard(
            dayTimes = sampleDayPrayerTimes,
            hijriDayOffset = 0,
            isToday = false,
            isExpanded = true,
            onClick = {}
        )
    }
}

@Preview(showBackground = true, name = "Day Card - Today Expanded")
@Composable
private fun DayPrayerCardTodayExpandedPreview() {
    MaterialTheme {
        DayPrayerCard(
            dayTimes = sampleTodayPrayerTimes,
            hijriDayOffset = 0,
            isToday = true,
            isExpanded = true,
            onClick = {}
        )
    }
}

/**
 * The PDF export runs outside composition, so it cannot read `LocalUse24HourFormat`; the caller
 * captures the flag and formats with it here.
 */
private fun exportClock(instant: kotlin.time.Instant, use24Hour: Boolean): String {
    val local = java.time.Instant.ofEpochMilli(instant.toEpochMilliseconds())
        .atZone(java.time.ZoneId.systemDefault()).toLocalDateTime()
    return formatClockTime(local.hour, local.minute, use24Hour)
}

/** Fixed wall-clock instants for previews. */
private fun previewInstant(hour: Int, minute: Int): kotlin.time.Instant =
    kotlin.time.Instant.fromEpochMilliseconds(
        LocalDate.now().atTime(hour, minute)
            .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    )

/**
 * What to call the place the timetable was computed for.
 *
 * The ViewModel used to write `if (name.isNotBlank()) name else "Dublin, Ireland"` — a hardcoded
 * English string, chosen independently of the coordinates `resolveLocation` had already picked. A
 * user with coordinates set and a blank display name got a correct timetable under a foreign
 * city's name. The state now carries the resolved name and whether it is the app's fallback, and
 * the copy is decided here, in the layer that can read resources.
 */
@Composable
private fun locationLabel(state: MonthlyPrayerTimesUiState): String = when {
    state.isUsingFallbackLocation -> stringResource(R.string.location_using_default)
    !state.locationName.isNullOrBlank() -> state.locationName
    else -> stringResource(R.string.location_not_set)
}
