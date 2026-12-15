package com.arshadshah.nimaz.presentation.viewmodel.tracker

import androidx.lifecycle.ViewModel
import com.arshadshah.nimaz.core.monitoring.Telemetry
import com.arshadshah.nimaz.core.monitoring.launchBestEffort
import com.arshadshah.nimaz.core.monitoring.launchSafely
import com.arshadshah.nimaz.domain.time.TodayProvider
import com.arshadshah.nimaz.domain.calendar.HijriDateCalculator
import com.arshadshah.nimaz.domain.calendar.UserHijriCalendar
import com.arshadshah.nimaz.core.common.toUtcMidnightMillis
import com.arshadshah.nimaz.domain.model.ExemptionReason
import com.arshadshah.nimaz.domain.model.FastRecord
import com.arshadshah.nimaz.domain.model.FastStatus
import com.arshadshah.nimaz.domain.model.FastType
import com.arshadshah.nimaz.domain.model.MakeupFast
import com.arshadshah.nimaz.domain.model.MakeupFastReason
import com.arshadshah.nimaz.domain.model.MakeupFastStatus
import com.arshadshah.nimaz.domain.model.PrayerCalculationSettings
import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.domain.repository.settings.HijriSettings
import com.arshadshah.nimaz.domain.repository.settings.ZakatSettings
import com.arshadshah.nimaz.domain.usecase.FastingUseCases
import com.arshadshah.nimaz.domain.usecase.PrayerUseCases
import com.arshadshah.nimaz.domain.usecase.fasting.CountUnloggedRamadanDaysUseCase
import com.arshadshah.nimaz.domain.usecase.fasting.GetDaysUntilAyyamAlBeedUseCase
import com.arshadshah.nimaz.domain.usecase.fasting.GetRamadanCountdownUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import com.arshadshah.nimaz.presentation.foundation.calendar.weekStripPage
import javax.inject.Inject
import com.arshadshah.nimaz.domain.time.SystemZoneClock
import java.time.Clock

enum class FastingStatsPeriod {
    THIS_MONTH, THIS_YEAR, ALL_TIME
}

@HiltViewModel
class FastingViewModel @Inject constructor(
    private val fastingUseCases: FastingUseCases,
    private val prayerUseCases: PrayerUseCases,
    private val todayProvider: TodayProvider,
    private val daysUntilAyyamAlBeed: GetDaysUntilAyyamAlBeedUseCase,
    private val ramadanCountdown: GetRamadanCountdownUseCase,
    private val countUnloggedRamadanDays: CountUnloggedRamadanDaysUseCase,
    // The offset the user set to match their local moon sighting. The seam, not the whole
    // SettingsRepository — the same argument ZakatSettings settled for the currency (#436).
    private val hijriSettings: HijriSettings,
    // Fidya is money, and the one currency setting the app has is the zakat one. The seam, not
    // the whole SettingsRepository (#436).
    private val zakatSettings: ZakatSettings,
    private val telemetry: Telemetry,
    /**
     * The wall clock, injected (`TimeModule` binds `SystemZoneClock`, which follows time-zone changes) so a test can fix
     * "now". Defaulted only so the existing constructor calls in tests keep compiling; Hilt always
     * passes the bound one.
     */
    private val clock: Clock = SystemZoneClock,
) : ViewModel() {

    private val _trackerState =
        MutableStateFlow(FastingTrackerUiState(selectedDate = todayProvider.today()))
    val trackerState: StateFlow<FastingTrackerUiState> = _trackerState.asStateFlow()

    private val _ramadanState = MutableStateFlow(RamadanTrackerUiState())
    val ramadanState: StateFlow<RamadanTrackerUiState> = _ramadanState.asStateFlow()

    private val _calendarState = MutableStateFlow(
        todayProvider.today().let {
            FastingCalendarUiState(selectedMonth = it.monthValue, selectedYear = it.year)
        }
    )
    val calendarState: StateFlow<FastingCalendarUiState> = _calendarState.asStateFlow()

    private val _makeupState = MutableStateFlow(MakeupFastsUiState())
    val makeupState: StateFlow<MakeupFastsUiState> = _makeupState.asStateFlow()

    private val _statsState = MutableStateFlow(FastingStatsUiState())
    val statsState: StateFlow<FastingStatsUiState> = _statsState.asStateFlow()

    private var calendarJob: Job? = null
    private var ramadanJob: Job? = null
    private var makeupPendingJob: Job? = null
    private var makeupAllJob: Job? = null
    private var weekJob: Job? = null

    /**
     * The selected day's record read, cancelled and replaced (§4.1). Without a handle, a read
     * for Monday that finished after the user had tapped Tuesday wrote Monday's record under
     * Tuesday's date.
     */
    private var selectedRecordJob: Job? = null
    private var statsJob: Job? = null
    private var fidyaJob: Job? = null

    /**
     * The most recent calculation settings, so a date change can compute that day's window
     * without re-collecting the settings flow. Written only by the settings observer.
     */
    private var latestCalculationSettings: PrayerCalculationSettings? = null

    // No `use24HourFormat` mirror: suhoor/iftar are instants, formatted at the leaf.

    private companion object {
        const val DOMAIN = "fasting"

        /** Ramadan's index in the Hijri year. Named because it is compared against in two places. */
        const val RAMADAN_HIJRI_MONTH = 9
    }

    init {
        loadToday()
        loadDays(weekStripPage(todayProvider.today(), 0))
        loadRamadan()
        observeLocationAndLoadPrayerTimes()
        loadCalendarMonth()
        loadMakeupFasts()
        observeCurrency()
        loadStats()
    }

    /**
     * Suhoor and iftar, recomputed whenever *any* calculation setting changes.
     *
     * This used to watch latitude, longitude and the clock format, and then call
     * `prayerTimeCalculator.getPrayerTimes(lat, lng)` — **taking all four calculation defaults**.
     * Fast Tracker therefore showed Muslim World League, Shafi, no high-latitude rule and no
     * adjustments no matter what the user had set, while Home honoured all four: the same Fajr,
     * two different times, in one app. Nothing in the type system objected, because every one of
     * those four arguments has a default.
     *
     * Observing the settings snapshot fixes both halves — the values are the user's, and a
     * change to any of them (not just to the location) now recomputes.
     */
    private fun observeLocationAndLoadPrayerTimes() {
        launchSafely(telemetry, DOMAIN, "observe_location_and_load_prayer_times") {
            prayerUseCases.observeCalculationSettings().collect { settings ->
                loadPrayerTimes(settings)
            }
        }
    }

    private fun loadPrayerTimes(settings: PrayerCalculationSettings) {
        try {
            val prayerTimes = prayerUseCases.getDaySchedule(todayProvider.today(), settings)

            val fajrPrayer = prayerTimes.find { it.type == PrayerType.FAJR }
            val maghribPrayer = prayerTimes.find { it.type == PrayerType.MAGHRIB }

            if (fajrPrayer != null && maghribPrayer != null) {
                _trackerState.update {
                    it.copy(
                        suhoorAt = fajrPrayer.time,
                        iftarAt = maghribPrayer.time,
                    )
                }
            }
        } catch (e: Exception) {
            telemetry.failure(DOMAIN, "load_prayer_times", e)
            // Keep default placeholder times
        }

        // The settings that produced today's window also produce the selected day's. Held so
        // `selectDate` can compute a window without re-collecting the settings flow, and
        // re-applied here so changing a calculation method updates *both* windows, not just
        // today's — which is the shape of the bug this observer was written to fix.
        latestCalculationSettings = settings
        loadScheduleForSelectedDate()
    }

    /**
     * The selected day's own Fajr and Maghrib.
     *
     * `getDaySchedule` always took a date. Only the hardcoded `todayProvider.today()` above kept
     * the screen showing today's window against another day's date — a mismatch nothing in the
     * type system objected to, because both are just instants.
     */
    private fun loadScheduleForSelectedDate() {
        val settings = latestCalculationSettings ?: return
        val date = _trackerState.value.selectedDate

        try {
            val schedule = prayerUseCases.getDaySchedule(date, settings)
            val fajr = schedule.find { it.type == PrayerType.FAJR }
            val maghrib = schedule.find { it.type == PrayerType.MAGHRIB }

            if (fajr != null && maghrib != null) {
                _trackerState.update {
                    it.copy(selectedSuhoorAt = fajr.time, selectedIftarAt = maghrib.time)
                }
            }
        } catch (e: Exception) {
            telemetry.failure(DOMAIN, "load_selected_day_schedule", e)
        }
    }

    fun onEvent(event: FastingEvent) {
        when (event) {
            is FastingEvent.SelectDate -> selectDate(event.date)
            is FastingEvent.SelectMonth -> selectMonth(event.month, event.year)
            is FastingEvent.ShowDays -> loadDays(event.days)
            is FastingEvent.CompleteMakeupFast -> {
                telemetry.featureUsed(DOMAIN, "complete_makeup")
                // Status/type only — never the user's exemption reason or note text.
                completeMakeupFast(event.makeupFastId)
            }

            is FastingEvent.PayFidya -> {
                telemetry.featureUsed(DOMAIN, "pay_fidya")
                payFidya(event.makeupFastId, event.amount)
            }

            is FastingEvent.SetStatsPeriod -> setStatsPeriod(event.period)
            FastingEvent.LoadToday -> loadToday()
            FastingEvent.LoadRamadan -> loadRamadan()
            FastingEvent.LoadMakeupFasts -> loadMakeupFasts()
            FastingEvent.LoadStats -> loadStats()
            is FastingEvent.UpdateMakeupFast -> updateMakeupFastRecord(event.makeupFast)

            is FastingEvent.SetFastStatus -> {
                telemetry.fastTracked("set_status", event.status.name)
                setFastStatus(event.date, event.status)
            }

            is FastingEvent.SaveExemption -> {
                // That a day was exempt is worth counting; *why* never is — it is health
                // information, and it stays on the device.
                telemetry.fastTracked("save_exemption")
                saveExemption(event.date, event.reason)
            }

            // Unlogged on purpose: the note is the user's own words, and there is nothing to
            // count here that set_status does not already say.
            is FastingEvent.SaveNote -> saveNote(event.date, event.note)
        }
    }

    private fun loadToday() {
        selectDate(todayProvider.today())
    }

    private fun selectDate(date: LocalDate) {
        _trackerState.update {
            it.copy(
                selectedDate = date,
                isSelectedToday = date == todayProvider.today(),
                isSelectedFuture = date.isAfter(todayProvider.today()),
                isLoading = true
            )
        }

        val dateEpoch = date.toUtcMidnightMillis()

        selectedRecordJob?.cancel()
        selectedRecordJob = launchSafely(
            telemetry,
            DOMAIN,
            "select_date",
            onFailure = { _trackerState.update { it.copy(isLoading = false) } },
        ) {
            val record = fastingUseCases.getFastRecordForDate(dateEpoch)
            // Cancellation stops a superseded read at its next suspension point; after the
            // last one there is none, so the captured date is checked against the live one.
            if (_trackerState.value.selectedDate != date) return@launchSafely
            _trackerState.update {
                it.copy(
                    todayRecord = record,
                    selectedRecord = record,
                    isFastingToday = record?.status == FastStatus.FASTED,
                    isLoading = false
                )
            }
        }

        loadScheduleForSelectedDate()
    }

    /**
     * The records for the days the week strip shows — its settled page, raised as
     * [FastingEvent.ShowDays] — so a cell can never be on screen without its record having been
     * asked for. Before the strip reports anything, the page that ends on today.
     *
     * A separate query from the calendar month's on purpose: a week that straddles a month
     * boundary is half missing from a single-month range, so the strip would silently drop the
     * markers on one side of the first of the month.
     */
    private fun loadDays(window: List<LocalDate>) {
        if (window.isEmpty()) return
        weekJob?.cancel()

        val startEpoch = window.first().toUtcMidnightMillis()
        val endEpoch = window.last().plusDays(1).toUtcMidnightMillis()

        weekJob = launchSafely(telemetry, DOMAIN, "load_week") {
            fastingUseCases.getFastRecordsInRange(startEpoch, endEpoch).collect { records ->
                _trackerState.update { it.copy(weekRecords = records) }
            }
        }
    }

    private fun selectMonth(month: Int, year: Int) {
        _calendarState.update {
            it.copy(
                selectedMonth = month,
                selectedYear = year,
                isLoading = true
            )
        }
        loadCalendarMonth()
    }

    private fun loadCalendarMonth() {
        calendarJob?.cancel()

        val month = _calendarState.value.selectedMonth
        val year = _calendarState.value.selectedYear

        val startDate = LocalDate.of(year, month, 1)
        val endDate = startDate.plusMonths(1).minusDays(1)

        val startEpoch = startDate.toUtcMidnightMillis()
        val endEpoch = endDate.plusDays(1).toUtcMidnightMillis()

        calendarJob = launchSafely(telemetry, DOMAIN, "load_calendar_month") {
            fastingUseCases.getFastRecordsInRange(startEpoch, endEpoch).collect { records ->
                _calendarState.update { it.copy(records = records, isLoading = false) }
            }
        }
    }

    private fun loadRamadan() {
        ramadanJob?.cancel()
        ramadanJob = launchSafely(telemetry, DOMAIN, "load_ramadan") {
            // The offset the user set to match their local moon sighting. Read once per load
            // rather than collected: this whole block re-runs when the day does.
            val offset = hijriSettings.hijriDayOffset.first()
            val ayyamDays = daysUntilAyyamAlBeed(offset)
            val countdown = ramadanCountdown(offset)
            _ramadanState.update {
                it.copy(
                    daysUntilAyyamAlBeed = ayyamDays,
                    daysUntilRamadan = countdown.daysAway,
                    ramadanStartsOn = countdown.startsOn,
                )
            }

            // By the user's calendar, not the tabular one: with an offset of +1, Home already
            // says "1 Ramadan" on the eve of the tabular first day, and this banner has to agree.
            val today = todayProvider.today()
            val hijriToday = UserHijriCalendar.hijriOf(today, offset)
            val isCurrentlyRamadan = hijriToday.month == RAMADAN_HIJRI_MONTH

            if (isCurrentlyRamadan) {
                val currentDay = hijriToday.day
                val daysInRamadan =
                    HijriDateCalculator.getDaysInHijriMonth(hijriToday.year, RAMADAN_HIJRI_MONTH)
                val ramadanDays = UserHijriCalendar.ramadanDays(hijriToday.year, offset)

                val startEpoch = ramadanDays.start.toUtcMidnightMillis()
                val endEpoch =
                    ramadanDays.endInclusive.plusDays(1).toUtcMidnightMillis()

                fastingUseCases.getFastRecordsInRange(startEpoch, endEpoch).collect { records ->
                    val fasted = records.count { it.status == FastStatus.FASTED }
                    val missed = records.count { it.status == FastStatus.NOT_FASTED }

                    _ramadanState.update {
                        it.copy(
                            ramadanRecords = records,
                            fastedDays = fasted,
                            missedDays = missed,
                            remainingDays = daysInRamadan - currentDay,
                            currentDay = currentDay,
                            unloggedDays = countUnloggedRamadanDays(currentDay, records),
                            isRamadan = true,
                            isLoading = false
                        )
                    }
                }
            } else {
                _ramadanState.update {
                    it.copy(
                        isRamadan = false,
                        isLoading = false
                    )
                }
            }
        }
    }

    private fun loadMakeupFasts() {
        makeupPendingJob?.cancel()
        makeupAllJob?.cancel()
        makeupPendingJob = launchSafely(telemetry, DOMAIN, "load_makeup_fasts") {
            fastingUseCases.getPendingMakeupFasts().collect { pending ->
                _makeupState.update {
                    it.copy(
                        pendingMakeupFasts = pending,
                        pendingCount = pending.size
                    )
                }
            }
        }
        makeupAllJob = launchSafely(telemetry, DOMAIN, "load_makeup_fasts") {
            fastingUseCases.getAllMakeupFasts().collect { all ->
                _makeupState.update { it.copy(allMakeupFasts = all) }
            }
        }
        fidyaJob?.cancel()
        fidyaJob = launchSafely(telemetry, DOMAIN, "load_makeup_fasts") {
            val totalFidya = fastingUseCases.getTotalFidyaPaid()
            _makeupState.update { it.copy(totalFidyaPaid = totalFidya, isLoading = false) }
        }
    }

    /**
     * Collected, not read once: the currency can change while this screen is on the back stack,
     * and a fidya figure labelled with the old symbol is worse than none.
     *
     * Started **once**, from init. It used to start inside [loadMakeupFasts], with no handle —
     * and that runs after every day logged, so a Ramadan's worth of logging left some thirty
     * identical currency collectors alive for the life of the screen.
     */
    private fun observeCurrency() {
        launchBestEffort(telemetry, DOMAIN, "observe_currency") {
            zakatSettings.zakatCurrency.collect { code ->
                _makeupState.update { it.copy(currency = code) }
            }
        }
    }

    private fun completeMakeupFast(makeupFastId: Long) {
        launchSafely(telemetry, DOMAIN, "complete_makeup_fast") {
            fastingUseCases.markMakeupFastCompleted(makeupFastId, clock.millis())
            loadMakeupFasts()
            loadStats()
        }
    }

    private fun payFidya(makeupFastId: Long, amount: Double) {
        launchSafely(telemetry, DOMAIN, "pay_fidya") {
            fastingUseCases.markFidyaPaid(makeupFastId, amount)
            loadMakeupFasts()
        }
    }

    private fun setStatsPeriod(period: FastingStatsPeriod) {
        _statsState.update { it.copy(period = period, isLoading = true) }
        loadStats()
    }

    private fun loadStats() {
        val period = _statsState.value.period
        val now = todayProvider.today()

        val (startDate, endDate) = when (period) {
            FastingStatsPeriod.THIS_MONTH -> now.withDayOfMonth(1) to now
            FastingStatsPeriod.THIS_YEAR -> now.withDayOfYear(1) to now
            FastingStatsPeriod.ALL_TIME -> now.minusYears(10) to now
        }

        val startEpoch = startDate.toUtcMidnightMillis()
        val endEpoch = endDate.plusDays(1).toUtcMidnightMillis()

        // Cancel-and-replace, with the captured period checked before the write — the same
        // shape as PrayerTrackerViewModel.loadStats. Without it, a slow ALL_TIME read that
        // finished after the user switched to THIS_MONTH overwrote the month's figures.
        statsJob?.cancel()
        statsJob = launchSafely(
            telemetry,
            DOMAIN,
            "load_stats",
            onFailure = { _statsState.update { it.copy(isLoading = false) } },
        ) {
            val stats = fastingUseCases.getFastingStats(startEpoch, endEpoch)
            val ramadanCount = fastingUseCases.getRamadanFastedCount()
            val voluntaryCount = fastingUseCases.getVoluntaryFastCount()

            if (_statsState.value.period != period) return@launchSafely

            _statsState.update {
                it.copy(
                    stats = stats,
                    ramadanFastedCount = ramadanCount,
                    voluntaryFastCount = voluntaryCount,
                    isLoading = false
                )
            }
        }
    }

    /**
     * Writes [status] for [date] from the day card's segmented control.
     *
     * Re-selecting the status a day already has **deletes** the record rather than rewriting it.
     * That is what makes the control tap-to-clear, and it is why an unlogged day and a day logged
     * as not-fasted stay distinguishable: without it, tapping "Not fasting" to undo a mistaken
     * "Fasted" would leave behind a claim the user never meant to make.
     */
    private fun setFastStatus(date: LocalDate, status: FastStatus) {
        // A day that has not happened cannot be logged. The screen already disables every way to
        // reach this for a future date; the guard is here too so no caller can write one.
        if (date.isAfter(todayProvider.today())) return
        val dateEpoch = date.toUtcMidnightMillis()

        launchSafely(telemetry, DOMAIN, "set_fast_status") {
            val existing = fastingUseCases.getFastRecordForDate(dateEpoch)

            if (existing?.status == status) {
                fastingUseCases.deleteFastRecordByDate(dateEpoch)
                // A cleared day owes nothing: whatever debt it created goes with it.
                fastingUseCases.deletePendingMakeupFastForDate(dateEpoch)
            } else {
                writeRecord(
                    date = date,
                    existing = existing,
                    status = status,
                    // A reason only survives while the day stays exempt; on any other status it
                    // no longer applies to what is being claimed.
                    exemptionReason = existing?.exemptionReason.takeIf {
                        status == FastStatus.EXEMPTED
                    },
                    note = existing?.note,
                )
            }

            refreshAfterWrite(date)
        }
    }

    private fun saveExemption(date: LocalDate, reason: ExemptionReason) {
        // A day that has not happened cannot be logged. The screen already disables every way to
        // reach this for a future date; the guard is here too so no caller can write one.
        if (date.isAfter(todayProvider.today())) return
        val dateEpoch = date.toUtcMidnightMillis()

        launchSafely(telemetry, DOMAIN, "save_exemption") {
            val existing = fastingUseCases.getFastRecordForDate(dateEpoch)
            writeRecord(
                date = date,
                existing = existing,
                status = FastStatus.EXEMPTED,
                exemptionReason = reason,
                note = existing?.note,
            )
            refreshAfterWrite(date)
        }
    }

    /**
     * Attaches [note] to [date] without disturbing its status.
     *
     * An unlogged day gets `NOT_FASTED` rather than `FASTED`: a note is not a claim to have
     * fasted, and inventing one would put a fast on the calendar the user never logged.
     */
    private fun saveNote(date: LocalDate, note: String) {
        // A day that has not happened cannot be logged. The screen already disables every way to
        // reach this for a future date; the guard is here too so no caller can write one.
        if (date.isAfter(todayProvider.today())) return
        val dateEpoch = date.toUtcMidnightMillis()

        launchSafely(telemetry, DOMAIN, "save_note") {
            val existing = fastingUseCases.getFastRecordForDate(dateEpoch)
            writeRecord(
                date = date,
                existing = existing,
                status = existing?.status ?: FastStatus.NOT_FASTED,
                exemptionReason = existing?.exemptionReason,
                note = note,
            )
            refreshAfterWrite(date)
        }
    }

    /**
     * Inserts or updates the record for [date], and auto-creates its make-up fast when a Ramadan
     * day ends up missed or exempted.
     *
     * Factored out of the old `saveFastForDate` rather than written afresh: that method carried
     * the make-up auto-creation, and a fresh constructor that forgot it would have quietly stopped
     * a missed Ramadan day from ever appearing as owed.
     *
     * The fast type is **inferred** — a Ramadan day is `RAMADAN`, anything else `VOLUNTARY` —
     * except that an existing record keeps the type it already has, so a record created when the
     * type was still user-pickable is not rewritten on an unrelated edit.
     */
    private suspend fun writeRecord(
        date: LocalDate,
        existing: FastRecord?,
        status: FastStatus,
        exemptionReason: ExemptionReason?,
        note: String?,
    ) {
        val dateEpoch = date.toUtcMidnightMillis()
        val now = clock.millis()
        // The user's Hijri date, offset applied — it decides RAMADAN vs VOLUNTARY and whether a
        // make-up fast is owed, so the tabular date would misfile the first or last day.
        val hijri = UserHijriCalendar.hijriOf(date, hijriSettings.hijriDayOffset.first())
        val fastType = existing?.fastType
            ?: if (hijri.month == RAMADAN_HIJRI_MONTH) FastType.RAMADAN else FastType.VOLUNTARY

        val record = FastRecord(
            id = existing?.id ?: 0,
            date = dateEpoch,
            hijriDate = hijri.formattedShort(),
            hijriMonth = hijri.month,
            hijriYear = hijri.year,
            fastType = fastType,
            status = status,
            exemptionReason = if (status == FastStatus.EXEMPTED) exemptionReason else null,
            suhoorTime = existing?.suhoorTime,
            iftarTime = existing?.iftarTime,
            note = note?.ifBlank { null },
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
        )

        if (existing != null) {
            fastingUseCases.updateFastRecord(record)
        } else {
            fastingUseCases.insertFastRecord(record)
        }

        val owesMakeup = status == FastStatus.NOT_FASTED || status == FastStatus.EXEMPTED
        if (!owesMakeup) {
            // Corrected to fasted: the qada the earlier "not fasted" created is no longer owed.
            // Only the pending one goes — a make-up already completed or paid stays history.
            fastingUseCases.deletePendingMakeupFastForDate(dateEpoch)
        } else if (fastType == FastType.RAMADAN) {
            val existingMakeupCount = fastingUseCases.getMakeupFastCountForDate(dateEpoch)
            if (existingMakeupCount == 0) {
                fastingUseCases.insertMakeupFast(
                    MakeupFast(
                        id = 0,
                        originalDate = dateEpoch,
                        originalHijriDate = hijri.formattedShort(),
                        // A key, never display text: it is resolved to a string resource at the
                        // leaf. Storing `displayName()` / "Missed Ramadan fast" put English into
                        // every user's database whatever their locale.
                        reason = MakeupFastReason.keyFor(exemptionReason),
                        status = MakeupFastStatus.PENDING,
                        completedDate = null,
                        fidyaAmount = null,
                        note = note?.ifBlank { null },
                        createdAt = now,
                        updatedAt = now,
                    )
                )
            }
        }
    }

    /** Everything a day's write can invalidate, in one place so no path forgets one. */
    private fun refreshAfterWrite(date: LocalDate) {
        selectDate(date)
        loadCalendarMonth()
        loadStats()
        loadRamadan()
        loadMakeupFasts()
    }

    private fun updateMakeupFastRecord(makeupFast: MakeupFast) {
        launchSafely(telemetry, DOMAIN, "update_makeup_fast_record") {
            fastingUseCases.updateMakeupFast(makeupFast)
            loadMakeupFasts()
        }
    }
}
