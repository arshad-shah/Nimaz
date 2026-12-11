package com.arshadshah.nimaz.presentation.viewmodel.home

import com.arshadshah.nimaz.core.monitoring.runCatchingCancellable
import androidx.lifecycle.ViewModel
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.core.monitoring.AppAnalytics
import com.arshadshah.nimaz.core.monitoring.Telemetry
import com.arshadshah.nimaz.core.monitoring.catchAndReport
import com.arshadshah.nimaz.core.monitoring.launchSafely
import com.arshadshah.nimaz.core.text.StringProvider
import com.arshadshah.nimaz.domain.time.TodayProvider
import com.arshadshah.nimaz.domain.calendar.HijriDateCalculator
import com.arshadshah.nimaz.core.common.MILLIS_PER_DAY
import com.arshadshah.nimaz.domain.worship.NextWorshipResolver
import com.arshadshah.nimaz.core.util.WorshipReminderContent
import com.arshadshah.nimaz.core.common.toUtcMidnightMillis
import com.arshadshah.nimaz.domain.model.Announcement
import com.arshadshah.nimaz.domain.model.AnnouncementAction
import com.arshadshah.nimaz.domain.model.AnnouncementType
import com.arshadshah.nimaz.domain.model.FastStatus
import com.arshadshah.nimaz.domain.model.HadithGrade
import com.arshadshah.nimaz.domain.model.PrayerCalculationSettings
import com.arshadshah.nimaz.domain.model.PrayerName
import com.arshadshah.nimaz.domain.model.PrayerStatus
import com.arshadshah.nimaz.domain.model.PrayerTime
import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.domain.model.WorshipReminderOccurrence
import com.arshadshah.nimaz.domain.repository.PermissionChecker
import com.arshadshah.nimaz.domain.repository.PowerSettings
import com.arshadshah.nimaz.domain.repository.WidgetRefresher
import com.arshadshah.nimaz.domain.repository.settings.HijriSettings
import com.arshadshah.nimaz.domain.usecase.AnnouncementUseCases
import com.arshadshah.nimaz.domain.usecase.DuaUseCases
import com.arshadshah.nimaz.domain.usecase.FastingUseCases
import com.arshadshah.nimaz.domain.usecase.HadithUseCases
import com.arshadshah.nimaz.domain.usecase.ObserveEventCardsUseCase
import com.arshadshah.nimaz.domain.usecase.PrayerUseCases
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorKind
import com.arshadshah.nimaz.presentation.components.organisms.WorshipCardUi
import com.arshadshah.nimaz.presentation.model.DailyDua
import com.arshadshah.nimaz.presentation.model.PrayerTimeDisplay
import com.arshadshah.nimaz.presentation.model.withClockState
import com.arshadshah.nimaz.presentation.viewmodel.UiError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import kotlin.time.Instant
import java.time.Clock

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val strings: StringProvider,
    private val permissions: PermissionChecker,
    private val powerSettings: PowerSettings,
    private val widgets: WidgetRefresher,
    private val telemetry: Telemetry,
    private val prayerUseCases: PrayerUseCases,
    private val fastingUseCases: FastingUseCases,
    private val hadithUseCases: HadithUseCases,
    private val duaUseCases: DuaUseCases,
    private val hijriSettings: HijriSettings,
    private val announcementUseCases: AnnouncementUseCases,
    private val observeEventCards: ObserveEventCardsUseCase,
    private val nextWorshipResolver: NextWorshipResolver,
    private val todayProvider: TodayProvider,
    /** The wall clock (`TimeModule` binds `SystemZoneClock`, which follows time-zone changes), so a test can fix "now". */
    private val clock: Clock,
) : ViewModel() {

    // ── Fields `init{}` reaches ─────────────────────────────────────────────
    // **All declared above `init{}`.** Kotlin runs property initializers in declaration order,
    // and the collectors started in `init{}` can emit synchronously on an unconfined dispatch
    // during construction: the prayer-record collector calls `publishPrayerDisplays()`, which
    // reads every field below. Declared after `init{}` they are still null at that moment, the
    // NPE is swallowed by `launchSafely`, and the collect job dies silently.

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    /** Today's tracker records — the Room flow's latest emission, merged into each display. */
    private var prayerRecords: Map<PrayerName, PrayerStatus> = emptyMap()

    // Last announcement ids logged as shown / as a route rejection — analytics fires once per id,
    // not on every re-emission of the announcement store.
    private var lastShownAnnouncementId: String? = null
    private var lastRejectedAnnouncementId: String? = null

    // Re-armable per rollover: each of these is scoped to a specific day, either because it
    // collects a Room flow bound to a fixed epoch range or because it reads the date once.
    private var fastingJob: Job? = null
    private var prayerRecordsJob: Job? = null
    private var dailyHadithJob: Job? = null
    private var dailyDuaJob: Job? = null
    private var celebrationCardsJob: Job? = null

    /** The hour the dua of the moment was last picked for — see [HomeEvent.RefreshDailyDua]. */
    private var dailyDuaHour: Int = -1

    /** The day the day-scoped collectors were last armed for. */
    private var armedForDate: LocalDate = todayProvider.today()

    // Today's prayer instants and tomorrow's Fajr. Recomputed only when their inputs change
    // (location, calculation settings, date rollover) — never on a countdown tick.
    private var dayTimes: List<PrayerTime> = emptyList()
    private var tomorrowFajr: Instant? = null

    /** The user's calculation settings, mirrored so the recompute never has to suspend for them. */
    private var calculationSettings: PrayerCalculationSettings? = null

    // Nearest upcoming worship reminder. Resolving one costs ~30 sequential DataStore reads, but
    // `eventAt` is a fixed instant and the card derives its countdown at the leaf — so it is
    // resolved rarely and cached in between.
    private var worshipOccurrence: WorshipReminderOccurrence? = null
    private var worshipStale: Boolean = true
    private var worshipJob: Job? = null

    init {
        checkPermissions()
        // Also observes the calculation settings and adjustments, and triggers the recompute.
        observeLocation()
        loadPrayerRecords()
        observeFastingStatus()
        loadDailyHadith()
        loadDailyDua()
        observeCelebrationCards()
        observeAnnouncement()
        scheduleWorshipRefresh()
        observeDateRollover()
        observeHijriDate()
    }

    fun onEvent(event: HomeEvent) {
        when (event) {
            // The error state's retry. A refresh that lands on a new day is a rollover (P1).
            HomeEvent.RefreshPrayerTimes -> {
                val today = todayProvider.today()
                if (today != armedForDate) rollOverTo(today) else calculatePrayerTimes()
            }
            HomeEvent.RefreshPermissions -> checkPermissions()
            is HomeEvent.RefreshDailyDua ->
                if (event.hourOfDay != dailyDuaHour) loadDailyDua(event.hourOfDay)
            is HomeEvent.SetPrayerStatus -> setPrayerStatus(event.prayerType, event.status)
            HomeEvent.DismissAnnouncement -> state.value.announcement?.let { dismiss(it.id) }
            // Its own event because the banner's announcement never holds a celebration.
            is HomeEvent.DismissCelebration -> dismiss(event.announcementId)
            // Navigation itself is the screen's job (the graph owns the controller); the VM only
            // records the click.
            HomeEvent.AnnouncementCtaClicked ->
                state.value.announcement?.let { telemetry.announcementCtaClicked(it.id, it.route) }
        }
    }

    /**
     * Today's Hijri date with the user's moon-sighting adjustment (P7), so Home names the same day
     * as the widget and the calendar.
     */
    private fun observeHijriDate() {
        launchSafely(telemetry, AppAnalytics.Feature.HOME, "observe_hijri_date") {
            combine(hijriSettings.hijriDayOffset, todayProvider.todayChanges) { offset, today ->
                HijriDateCalculator.toHijri(today.plusDays(offset.toLong())).formatted()
            }.collect { hijri -> _state.update { it.copy(hijriDate = hijri) } }
        }
    }

    /**
     * One place where the day changing re-arms everything scoped to it.
     *
     * The fasting collector binds a Room query to a fixed day range, the prayer-record flow
     * resolves "today" at call time, and the daily hadith and dua are picked from a day number —
     * so each is re-issued at midnight. `TodayProvider.todayChanges` re-emits at local midnight and
     * when `MainActivity` returns to the foreground (`recheck()`), so the screen needs no rollover
     * check of its own.
     */
    private fun observeDateRollover() {
        launchSafely(telemetry, AppAnalytics.Feature.HOME, "observe_date_rollover") {
            todayProvider.todayChanges.collect { today -> rollOverTo(today) }
        }
    }

    /** Re-arm everything scoped to a day, once per day. */
    private fun rollOverTo(today: LocalDate) {
        if (armedForDate == today) return
        armedForDate = today
        observeFastingStatus()
        loadPrayerRecords()
        loadDailyHadith()
        loadDailyDua()
        observeCelebrationCards()
        calculatePrayerTimes()
    }

    /**
     * Local calendar occasions merged with any pushed CELEBRATION announcement. Re-armed at
     * rollover: `ObserveLocalEventsUseCase` reads the date inside its `map`, so re-subscribing is
     * what re-reads it.
     */
    private fun observeCelebrationCards() {
        celebrationCardsJob?.cancel()
        celebrationCardsJob =
            launchSafely(telemetry, AppAnalytics.Feature.HOME, "observe_celebration_cards") {
                observeEventCards().collect { cards ->
                    _state.update { it.copy(celebrationCards = cards) }
                }
            }
    }

    /**
     * The FCM engagement banner (already dismissal/expiry/version-gated). CELEBRATION-typed
     * announcements are excluded — they render as occasion cards via [ObserveEventCardsUseCase],
     * and showing them in the banner too would double-render the same occasion.
     */
    private fun observeAnnouncement() {
        launchSafely(telemetry, AppAnalytics.Feature.HOME, "observe_announcement") {
            announcementUseCases.observeActiveAnnouncement()
                .map { it?.takeIf { a -> a.type != AnnouncementType.CELEBRATION } }
                // A banner is decoration: an announcement-store failure hides it, never the screen.
                .catchAndReport(telemetry, AppAnalytics.Feature.HOME, "observe_announcement") {
                    emit(null)
                }
                .collect { active ->
                    _state.update {
                        it.copy(announcement = active, showAnnouncementCta = showsCta(active))
                    }
                }
        }
    }

    /** Whether [active]'s CTA resolves anywhere, logging its shown/rejected analytics once per id. */
    private fun showsCta(active: Announcement?): Boolean {
        if (active == null) return false
        if (active.id != lastShownAnnouncementId) {
            lastShownAnnouncementId = active.id
            telemetry.announcementShown(active.id, active.type.key)
        }
        val resolves =
            announcementUseCases.resolveAnnouncementRoute(active.route) != AnnouncementAction.None
        if (!resolves && !active.route.isNullOrBlank() && active.id != lastRejectedAnnouncementId) {
            lastRejectedAnnouncementId = active.id
            telemetry.announcementRouteRejected(active.id, active.route)
        }
        return active.ctaLabel != null && resolves
    }

    private fun dismiss(announcementId: String) {
        launchSafely(telemetry, AppAnalytics.Feature.HOME, "dismiss_announcement") {
            announcementUseCases.dismissAnnouncement(announcementId)
            telemetry.announcementDismissed(announcementId)
        }
    }

    /**
     * Today's prayer records. The flow is bound to the day it was requested for, so it is
     * re-requested at rollover. Republishing on every emission is what makes the card reactive: a
     * record written here, on the tracker screen, by a widget or by the notification action
     * reaches Home through this one path.
     */
    private fun loadPrayerRecords() {
        prayerRecordsJob?.cancel()
        prayerRecordsJob =
            launchSafely(telemetry, AppAnalytics.Feature.HOME, "load_prayer_records") {
                prayerUseCases.getTodayPrayerRecords().collect { records ->
                    prayerRecords = records
                    publishPrayerDisplays()
                }
            }
    }

    private fun observeFastingStatus() {
        fastingJob?.cancel()
        fastingJob = launchSafely(telemetry, AppAnalytics.Feature.HOME, "observe_fasting_status") {
            val startOfDay = todayProvider.today().toUtcMidnightMillis()
            fastingUseCases.getFastRecordsInRange(startOfDay, startOfDay + MILLIS_PER_DAY - 1)
                .collect { records ->
                    _state.update {
                        it.copy(fastingToday = records.firstOrNull()?.status == FastStatus.FASTED)
                    }
                }
        }
    }

    /** A failure leaves the card absent; `launchSafely` reports it. */
    private fun loadDailyHadith() {
        dailyHadithJob?.cancel()
        dailyHadithJob = launchSafely(telemetry, AppAnalytics.Feature.HOME, "load_daily_hadith") {
            val hadith = hadithUseCases.getDailyHadith(todayProvider.today().toEpochDay())
                ?: return@launchSafely
            _state.update {
                it.copy(
                    dailyHadith = hadith.textEnglish.let { text ->
                        if (text.length > 150) text.take(150).trimEnd() + "…" else text
                    },
                    dailyHadithReference = hadith.reference?.takeIf { ref -> ref.isNotBlank() },
                    dailyHadithId = hadith.id,
                    dailyHadithGrade = shortGradeLabel(hadith.grade),
                )
            }
        }
    }

    /** Chip label for the hadith card; null for an unknown grade, so the card omits the chip. */
    private fun shortGradeLabel(grade: HadithGrade?): String? =
        when (grade) {
            HadithGrade.SAHIH -> strings.get(R.string.grade_sahih)
            HadithGrade.HASAN -> strings.get(R.string.grade_hasan)
            HadithGrade.DAIF -> strings.get(R.string.grade_daif)
            HadithGrade.MAWDU -> strings.get(R.string.grade_mawdu)
            else -> null
        }

    /**
     * A dua matching the time of day (morning / evening / before-sleep adhkar), rotated daily
     * within that category. A failure leaves the card absent; `launchSafely` reports it.
     */
    private fun loadDailyDua(hourOfDay: Int = LocalTime.now(clock).hour) {
        dailyDuaHour = hourOfDay
        dailyDuaJob?.cancel()
        dailyDuaJob = launchSafely(telemetry, AppAnalytics.Feature.HOME, "load_daily_dua") {
            val selection = duaUseCases.getDailyDua(
                hourOfDay = hourOfDay,
                dayOfYear = todayProvider.today().dayOfYear,
            ) ?: return@launchSafely
            val dua = selection.dua
            _state.update {
                it.copy(
                    dailyDua = DailyDua(
                        duaId = dua.id,
                        title = dua.titleEnglish,
                        arabic = dua.textArabic,
                        translation = dua.textEnglish,
                        source = dua.reference ?: "",
                        categoryLabel = selection.categoryName,
                        categoryIcon = selection.categoryIcon ?: "",
                    )
                )
            }
        }
    }

    private fun checkPermissions() {
        _state.update {
            it.copy(
                hasNotificationPermission = permissions.hasNotificationPermission(),
                hasLocationPermission = permissions.hasLocationPermission(),
                isBatteryOptimized = !powerSettings.isIgnoringBatteryOptimizations(),
            )
        }
    }

    /**
     * Writes [status] for today's [prayerType]. The card updates through the record flow
     * ([loadPrayerRecords]), not by patching state here — one path, whoever wrote the record.
     */
    private fun setPrayerStatus(prayerType: PrayerType, status: PrayerStatus) {
        // Sunrise is not a prayer and cannot be recorded.
        if (prayerType == PrayerType.SUNRISE) return
        launchSafely(telemetry, AppAnalytics.Feature.HOME, "set_prayer_status") {
            val prayerName = PrayerName.valueOf(prayerType.name)
            val todayEpoch = todayProvider.today().toUtcMidnightMillis()
            val prayedAt =
                if (status == PrayerStatus.PRAYED || status == PrayerStatus.LATE) clock.millis() else null
            prayerUseCases.updatePrayerStatus(todayEpoch, prayerName, status, prayedAt, false)
            // Recorded after the write, so a failed write is not counted.
            telemetry.prayerTracked(prayerName.name, status.name, isJamaah = false)
            widgets.refreshPrayerTracker()
        }
    }

    /**
     * The settings are parsed once in the data layer; this observes the result and recomputes.
     */
    private fun observeLocation() {
        launchSafely(telemetry, AppAnalytics.Feature.HOME, "observe_location") {
            prayerUseCases.observeCalculationSettings().collect { resolved ->
                calculationSettings = resolved
                // A real position the geocoder could not name stays blank, and the header shows
                // its own localized label (S16).
                _state.update { it.copy(locationName = resolved.location.name) }
                calculatePrayerTimes()
            }
        }
    }

    /**
     * Full recompute of the day's prayer instants — the *expensive* path, running the
     * astronomical calculation for today and tomorrow. Called only when its inputs change:
     * location, calculation settings, or the date rolling over.
     */
    private fun calculatePrayerTimes() {
        val settings = calculationSettings ?: return
        // `isLoading` means "nothing to show yet", not "busy": only the first load shows the
        // full-screen spinner; a refresh over existing data updates in place.
        if (dayTimes.isEmpty()) _state.update { it.copy(isLoading = true) }

        launchSafely(
            telemetry,
            AppAnalytics.Feature.HOME,
            "calculate_prayer_times",
            onFailure = { e ->
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = UiError(
                            message = R.string.home_prayer_times_failed,
                            kind = NimazErrorKind.LOCATION,
                            details = e.message,
                        ),
                    )
                }
            },
        ) {
            val today = todayProvider.today()
            val todayTimes = prayerUseCases.getDaySchedule(today, settings)
            // Tomorrow's Fajr, for the after-Isha wrap.
            tomorrowFajr = prayerUseCases.getDaySchedule(today.plusDays(1), settings)
                .find { it.type == PrayerType.FAJR }?.time
            dayTimes = todayTimes

            publishPrayerDisplays()
            _state.update { it.copy(isLoading = false, error = null) }

            // Location/calculation settings feed the worship reminders too, and move the current
            // occurrence's expiry — so re-arm, replacing the pending sleep.
            worshipStale = true
            scheduleWorshipRefresh()
        }
    }

    /**
     * Publish the day's prayer facts — instants, records, sunrise/sunset fractions and Friday's
     * Dhuhr. Deliberately **free of "now"**: everything that moves with the clock (which prayer is
     * next, every countdown, the timeline fill) is derived at the leaf from these instants plus
     * the shared ticker. See [withClockState]. A no-op until the day's times are known.
     */
    private fun publishPrayerDisplays() {
        val prayerTimes = dayTimes
        if (prayerTimes.isEmpty()) return

        val timeZone = TimeZone.currentSystemDefault()
        fun dayFraction(type: PrayerType, fallback: Float): Float =
            prayerTimes.find { it.type == type }?.time?.toLocalDateTime(timeZone)
                ?.let { (it.hour * 60 + it.minute) / 1440f } ?: fallback

        val displays = prayerTimes.sortedBy { it.time }.map { prayerTime ->
            PrayerTimeDisplay(
                type = prayerTime.type,
                name = prayerTime.type.displayName,
                timeAt = prayerTime.time,
                prayerStatus = prayerRecords[PrayerName.valueOf(prayerTime.type.name)]
                    ?: PrayerStatus.NOT_PRAYED,
            )
        }
        val isFriday = todayProvider.today().dayOfWeek == DayOfWeek.FRIDAY

        _state.update {
            it.copy(
                prayerTimes = displays,
                tomorrowFajrAt = tomorrowFajr,
                sunriseFraction = dayFraction(PrayerType.SUNRISE, 0.27f),
                sunsetFraction = dayFraction(PrayerType.MAGHRIB, 0.80f),
                isFriday = isFriday,
                jumuahAt = if (isFriday) prayerTimes.find { it.type == PrayerType.DHUHR }?.time else null,
            )
        }
    }

    /**
     * Re-resolve the "Next Worship" card exactly when it can change, instead of polling: resolve,
     * then sleep until the current occurrence's window closes (or a slow fallback when there is
     * nothing to show) and resolve again. Cancel-and-replace via [worshipJob] means a settings
     * change supersedes an in-flight wait rather than racing it. `delay` is cancellable, so
     * cancelling the job exits the loop.
     */
    private fun scheduleWorshipRefresh() {
        worshipJob?.cancel()
        worshipJob =
            launchSafely(telemetry, AppAnalytics.Feature.HOME, "schedule_worship_refresh") {
                while (true) {
                    refreshWorshipCard()
                    val expiry = worshipOccurrence?.let { it.windowEnd ?: it.eventAt }
                    delay(
                        if (expiry == null) {
                            FALLBACK_WORSHIP_RECHECK_MS
                        } else {
                            java.time.Duration.between(LocalDateTime.now(clock), expiry).toMillis()
                                .coerceIn(MIN_WORSHIP_RECHECK_MS, FALLBACK_WORSHIP_RECHECK_MS)
                        }
                    )
                }
            }
    }

    /**
     * Resolve + render the "Next Worship" card, re-resolving only when the cached occurrence is
     * missing, has closed, or its settings changed ([worshipStale]). The card is optional, so a
     * failure shows nothing rather than ending the refresh loop.
     */
    private suspend fun refreshWorshipCard() {
        val card = runCatchingCancellable {
            val now = LocalDateTime.now(clock)
            // Valid until its window closes (or its event, with no window) — not merely until
            // the event begins, which would drop an active occurrence the instant it started.
            val liveUntil = worshipOccurrence?.let { it.windowEnd ?: it.eventAt }
            if (worshipStale || liveUntil == null || !now.isBefore(liveUntil)) {
                worshipOccurrence = nextWorshipResolver.nearest(now)
                worshipStale = false
            }
            worshipOccurrence?.let { renderWorshipCard(it) }
        }.onFailure { telemetry.recordException(it) }.getOrNull()
        _state.update { it.copy(worshipCard = card) }
    }

    /**
     * Map a resolved worship occurrence into card data. The card carries **instants** and derives
     * its own countdown and 12/24-hour formatting at the leaf; this is the one place the
     * occurrence's wall-clock `LocalDateTime`s convert to instants (system zone).
     */
    private fun renderWorshipCard(occ: WorshipReminderOccurrence): WorshipCardUi {
        val zone = ZoneId.systemDefault()
        fun toInstant(ldt: LocalDateTime): Instant =
            Instant.fromEpochMilliseconds(ldt.atZone(zone).toInstant().toEpochMilli())
        return WorshipCardUi(
            type = occ.type,
            name = WorshipReminderContent.name(strings, occ.type),
            arabic = WorshipReminderContent.arabic(strings, occ.type),
            body = WorshipReminderContent.body(strings, occ.type, occ.subKey),
            eventAt = toInstant(occ.eventAt),
            windowStart = occ.windowStart?.let(::toInstant),
            windowEnd = occ.windowEnd?.let(::toInstant),
            subKey = occ.subKey,
        )
    }

    private companion object {
        /**
         * How long to wait before re-checking the worship card when there is nothing to surface.
         * Long enough that it is not polling, short enough that enabling a reminder in settings
         * shows up without a restart.
         */
        const val FALLBACK_WORSHIP_RECHECK_MS = 15 * 60 * 1000L

        /** Floor on the sleep, so a just-expired occurrence cannot spin the loop. */
        const val MIN_WORSHIP_RECHECK_MS = 1_000L
    }
}
