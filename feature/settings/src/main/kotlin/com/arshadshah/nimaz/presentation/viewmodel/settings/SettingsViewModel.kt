package com.arshadshah.nimaz.presentation.viewmodel.settings

import com.arshadshah.nimaz.core.ui.R
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.ExperimentalForInheritanceCoroutinesApi
import java.time.LocalDate
import java.time.LocalDateTime
import com.arshadshah.nimaz.domain.prayer.methodTwilight
import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.domain.model.PrayerCalculationSettings
import kotlinx.coroutines.flow.runningReduce
import kotlinx.coroutines.flow.map
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arshadshah.nimaz.core.monitoring.AppAnalytics
import com.arshadshah.nimaz.core.monitoring.Telemetry
import com.arshadshah.nimaz.core.monitoring.catchAndReport
import com.arshadshah.nimaz.core.monitoring.launchSafely
import com.arshadshah.nimaz.domain.repository.PrayerAlarmScheduler
import com.arshadshah.nimaz.domain.repository.AyahAudioItem
import com.arshadshah.nimaz.domain.repository.QuranPlayback
import com.arshadshah.nimaz.domain.repository.PrayerNotificationTester
import com.arshadshah.nimaz.data.audio.AdhanAudioManager
import com.arshadshah.nimaz.data.audio.AdhanSound
import com.arshadshah.nimaz.data.audio.DownloadState
import com.arshadshah.nimaz.domain.model.AsrCalculation
import com.arshadshah.nimaz.domain.model.CalculationMethod
import com.arshadshah.nimaz.domain.model.HighLatitudeRule
import com.arshadshah.nimaz.domain.model.Location
import com.arshadshah.nimaz.domain.model.MushafScript
import com.arshadshah.nimaz.domain.model.PrayerAlertStyle
import com.arshadshah.nimaz.domain.model.WorshipReminderType
import com.arshadshah.nimaz.domain.model.PrayerTimes
import com.arshadshah.nimaz.domain.model.UserPreferences
import com.arshadshah.nimaz.domain.prayer.PrayerTimeCalculator
import com.arshadshah.nimaz.domain.repository.AdhanDownloader
import com.arshadshah.nimaz.domain.repository.AppLocale
import com.arshadshah.nimaz.domain.repository.SettingsRepository
import com.arshadshah.nimaz.domain.time.TodayProvider
import com.arshadshah.nimaz.domain.usecase.ClearAllUserDataUseCase
import com.arshadshah.nimaz.domain.usecase.PrayerUseCases
import com.arshadshah.nimaz.domain.usecase.QuranUseCases
import com.arshadshah.nimaz.domain.usecase.notification.ChangeLocationUseCase
import com.arshadshah.nimaz.domain.usecase.notification.RescheduleNotificationsUseCase
import com.arshadshah.nimaz.presentation.theme.NimazPatternStyle
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** The prayer whose settings stand in for the set on summary rows. */
private const val FAJR = "fajr"

// Enums for settings options
enum class AppTheme {
    SYSTEM, LIGHT, DARK
}

enum class AppLanguage(
    val code: String,
    val displayName: String,
    val nativeName: String,
) {
    ENGLISH("en", "English", "English"),
    TURKISH("tr", "Turkish", "Türkçe"),
    INDONESIAN("id", "Indonesian", "Bahasa Indonesia"),
    MALAY("ms", "Malay", "Bahasa Melayu"),
    FRENCH("fr", "French", "Français"),
    GERMAN("de", "German", "Deutsch");

    /**
     * The badge beside the name: the *language's* code. It was a country's — "GB" for English,
     * "MY" for Malay — and a language is not a country: Malay is read in Brunei and Singapore
     * too, English almost everywhere (#792).
     */
    val badge: String get() = code.uppercase()
}

/**
 * A small, read-only rollup of the notification settings that other screens (e.g. Prayer
 * Settings) show as summary subtitles. Sourced reactively from DataStore so it stays in sync
 * no matter which screen changed the underlying value — see [SettingsViewModel.notificationSummary].
 */
data class NotificationSummary(
    val notificationsMasterEnabled: Boolean = true,
    val enabledPrayerCount: Int = TOTAL_PRAYER_COUNT,
    /** Fajr's reminder — it stands for the set where one line has to speak for five. */
    val reminderEnabled: Boolean = true,
    val reminderMinutes: Int = PrayerAlertStyle.DEFAULT_REMINDER_MINUTES,
    val fajrAlertStyle: PrayerAlertStyle = PrayerAlertStyle.NOTIFICATION,
    // What the notifications hub's other rows report. They were read from `notificationState`,
    // a snapshot this instance took at construction, so a change made on the Weekly, Sound or
    // Worship screen — each its own instance — never reached the hub (S8).
    val fridayReminderEnabled: Boolean = false,
    val khatamReminderEnabled: Boolean = false,
    val worshipRemindersOn: Int = 0,
    val respectDnd: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val selectedAdhanSound: String = "MISHARY",
) {
    companion object {
        /** The five obligatory prayers the notification screen exposes toggles for. */
        const val TOTAL_PRAYER_COUNT = 5
    }
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    // The one remaining site that constructed a PrayerTimeCalculator directly was
    // WidgetsScreen's preview builder; it takes this now, injected like everywhere else
    // (CLEAN_ARCHITECTURE_CHECKLIST — the pattern already removed from five ViewModels).
    val prayerTimeCalculator: PrayerTimeCalculator,
    private val appLocale: AppLocale,
    private val adhanDownloader: AdhanDownloader,
    private val prayerUseCases: PrayerUseCases,
    private val settingsRepository: SettingsRepository,
    private val quranUseCases: QuranUseCases,
    private val prayerAlarmScheduler: PrayerAlarmScheduler,
    private val prayerNotificationTester: PrayerNotificationTester,
    private val rescheduleNotificationsUseCase: RescheduleNotificationsUseCase,
    private val changeLocation: ChangeLocationUseCase,
    // Only the new failure paths report through this so far. The ~40 existing AppAnalytics
    // calls in this file are the analytics catalog's job (#355), not this layer's.
    private val telemetry: Telemetry,
    private val adhanAudioManager: AdhanAudioManager,
    private val quranPlayback: QuranPlayback,
    private val clearAllUserData: ClearAllUserDataUseCase,
    private val todayProvider: TodayProvider,
) : ViewModel() {

    private val _generalState = MutableStateFlow(GeneralSettingsUiState())
    val generalState: StateFlow<GeneralSettingsUiState> = _generalState.asStateFlow()

    private val _prayerState = MutableStateFlow(PrayerSettingsUiState())
    val prayerState: StateFlow<PrayerSettingsUiState> = _prayerState.asStateFlow()

    /**
     * The prayer settings' live preview: today's times under the settings as they stand, recomputed
     * whenever any of them — method, Asr rule, high-latitude rule, an adjustment, the location — or
     * the date changes. It reads [PrayerUseCases.observeCalculationSettings], the stream reminders
     * and the Prayer Times screen already use, so a preview can never disagree with them.
     */
    val prayerPreview: StateFlow<PrayerPreviewUiState> =
        combine(prayerUseCases.observeCalculationSettings(), todayProvider.todayChanges) { settings, today ->
            settings to today
        }
            // DataStore re-emits every key on any write, so one change arrives as several equal
            // emissions; recomputing for each would clear the highlight a moment after it appeared.
            .distinctUntilChanged()
            .map { (settings, today) ->
                fun timesUnder(s: PrayerCalculationSettings) =
                    prayerUseCases.getPrayerTimesForDate(today, s).byType()
                val byMethod = CalculationMethod.entries.associateWith { method ->
                    prayerUseCases.getPrayerTimesForDate(today, settings.copy(calculationMethod = method))
                }
                // The longest day where the reader is — the day the high-latitude rule is for.
                val longestDay = if (settings.location.latitude >= 0) {
                    LocalDate.of(today.year, 6, 21)
                } else {
                    LocalDate.of(today.year, 12, 21)
                }
                PrayerPreviewUiState(
                    date = today,
                    times = timesUnder(settings),
                    methodFajr = byMethod.mapValues { it.value.fajr },
                    methodIsha = byMethod.mapValues { it.value.isha },
                    highLatitudeDate = longestDay,
                    highLatitudeTimes = HighLatitudeRule.entries.associateWith { rule ->
                        prayerUseCases.getPrayerTimesForDate(longestDay, settings.copy(highLatitudeRule = rule))
                            .let { it.fajr to it.isha }
                    },
                    asrTimes = AsrCalculation.entries.associateWith { rule ->
                        prayerUseCases.getPrayerTimesForDate(today, settings.copy(asrCalculation = rule)).asr
                    },
                    locationName = settings.location.name.takeUnless { settings.location.isFallback },
                    latitude = settings.location.latitude,
                    isFallbackLocation = settings.location.isFallback,
                    seasonalLimits = methodTwilight(settings.calculationMethod).seasonalLimits,
                )
            }
            // Mark what the latest change moved. The first emission has nothing to compare with,
            // and neither does a new day: across midnight every time is about 1,440 minutes later
            // because the date turned, not because a setting moved it, so that is a fresh start.
            .runningReduce { previous, next ->
                if (next.date != previous.date) return@runningReduce next
                val moves = next.times.mapNotNull { (type, at) ->
                    val before = previous.times[type] ?: return@mapNotNull null
                    val minutes = java.time.Duration.between(before, at).toMinutes().toInt()
                    if (minutes == 0 && before == at) null else type to minutes
                }.toMap()
                // Something that moved no time (a location rename, say) keeps the last highlight.
                if (moves.isEmpty()) {
                    next.copy(changed = previous.changed, moves = previous.moves)
                } else {
                    next.copy(changed = moves.keys, moves = moves)
                }
            }
            .catchAndReport(telemetry, AppAnalytics.Feature.SETTINGS, "prayer_preview") { emit(PrayerPreviewUiState()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PrayerPreviewUiState())

    private val _notificationState = MutableStateFlow(NotificationSettingsUiState())
    val notificationState: StateFlow<NotificationSettingsUiState> = _notificationState.asStateFlow()

    private val _quranState = MutableStateFlow(QuranSettingsUiState())

    /**
     * Starts its DataStore observer and the translation-preview query on the **first collector**
     * rather than at construction (S12). Every settings screen gets its own instance, so the
     * Language page used to run the Quran preview's translation query it never shows.
     */
    val quranState: StateFlow<QuranSettingsUiState> = _quranState.startingOnCollect {
        observeQuranSettings()
        observeQuranPreviewTranslation()
    }

    private val _previewingReciterId = MutableStateFlow<String?>(null)

    /**
     * Which reciter is previewing, and whether its sample is actually playing yet.
     *
     * Two sources: the id this ViewModel last started, and the player's own state. The screen used
     * to hold the id in `remember` and read the state off a second ViewModel; both live here now,
     * which is what makes the pair consistent — the id alone cannot tell a card whether audio has
     * started, and `audioState` alone cannot tell it *whose*.
     */
    val reciterPreview: StateFlow<ReciterPreviewUiState> =
        combine(_previewingReciterId, quranPlayback.audioState) { id, audio ->
            ReciterPreviewUiState(
                reciterId = id,
                isPlaying = id != null && audio.isPlaying,
                isDownloading = id != null && audio.isDownloading,
            )
        }.catchAndReport(telemetry, AppAnalytics.Feature.SETTINGS, "reciter_preview") { emit(ReciterPreviewUiState()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReciterPreviewUiState())

    private val _duaState = MutableStateFlow(DuaSettingsUiState())
    val duaState: StateFlow<DuaSettingsUiState> = _duaState.asStateFlow()

    private val _hadithState = MutableStateFlow(HadithSettingsUiState())
    val hadithState: StateFlow<HadithSettingsUiState> = _hadithState.asStateFlow()

    private val _locationState = MutableStateFlow(LocationSettingsUiState())

    /** Its three location queries start on the first collector, not at construction (S12). */
    val locationState: StateFlow<LocationSettingsUiState> =
        _locationState.startingOnCollect { loadLocations() }

    /**
     * The stored preferences the widget previews are rendered against.
     *
     * Exposed as state because `WidgetsScreen` used to read them by constructing
     * `PreferencesDataStore(context)` inside a composable helper — a *second* instance of a
     * `@Singleton`, built outside Hilt, reading the same file the injected one owns. It worked,
     * and it was one screen away from two writers disagreeing.
     *
     * Since #559 it is also a module-graph violation: `PreferencesDataStore` lives in
     * `:core:datastore`, and a screen reaching for it is a feature depending on a data
     * *implementation* rather than on the `LocationSettings` seam that exists for exactly this.
     *
     * `WhileSubscribed` rather than `Eagerly`: the previews are one screen, and this reads a file.
     */
    val widgetPreviewPreferences: StateFlow<UserPreferences?> =
        settingsRepository.userPreferences
            .catchAndReport<UserPreferences?>(telemetry, AppAnalytics.Feature.SETTINGS, "widget_preview_preferences") { emit(null) }
            .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    /** Reset-to-defaults or delete-all-data finished: the host relaunches the process. */
    private val _shouldRestart = MutableStateFlow(false)
    val shouldRestart: StateFlow<Boolean> = _shouldRestart.asStateFlow()

    /**
     * A new language was stored and applied, and the host has not yet shown it. A one-shot: the
     * screen dispatches [SettingsEvent.LanguageAppliedHandled] before it calls the host, so the
     * ViewModel — which survives the `Activity.recreate()` the host does below API 33 — comes
     * back with `false` and the recreated screen does not recreate again (#694).
     *
     * Kept apart from [shouldRestart]: on a tablet the Settings list and the language pane share
     * one ViewModel, and the list answers [shouldRestart] with a process restart, so a language
     * change raising that flag killed the process instead of recreating in place.
     */
    private val _languageApplied = MutableStateFlow(false)
    val languageApplied: StateFlow<Boolean> = _languageApplied.asStateFlow()

    /** A string resource, never raw exception text (S16). */
    private val _adhanPreviewError = MutableStateFlow<Int?>(null)
    val adhanPreviewError: StateFlow<Int?> = _adhanPreviewError.asStateFlow()

    // The adhan engine's live playback and download state, named and re-exposed rather than
    // reached through the manager itself. `ARCHITECTURE.md` §9 sanctions a playback ViewModel
    // forwarding the engine's `StateFlow` for live progress; it does not sanction handing the
    // screen the whole manager, which also gave it `play`, `stop` and `downloadAdhan`.
    val adhanDownloadState: StateFlow<Map<AdhanSound, DownloadState>> =
        adhanAudioManager.downloadState
    val isAdhanPlaying: StateFlow<Boolean> = adhanAudioManager.isPlaying
    val currentlyPlayingAdhan: StateFlow<AdhanSound?> = adhanAudioManager.currentlyPlaying

    /**
     * Reactive rollup of the notification settings for summary subtitles on other screens.
     *
     * Like [notificationState] (observed by [observeNotificationSettings]), this collects
     * DataStore directly, so it reflects edits made from *any* screen — including the
     * Notification Settings screen, which runs on a separate [SettingsViewModel] instance.
     * DataStore is a singleton, so every collector across every instance sees the same live value.
     */
    val notificationSummary: StateFlow<NotificationSummary> = combine(
        combine(
            settingsRepository.fajrNotificationEnabled,
            settingsRepository.dhuhrNotificationEnabled,
            settingsRepository.asrNotificationEnabled,
            settingsRepository.maghribNotificationEnabled,
            settingsRepository.ishaNotificationEnabled
        ) { flags -> flags.count { it } },
        settingsRepository.prayerNotificationsEnabled,
        // Fajr stands for the set on the hub: it is the prayer people set most deliberately,
        // and a row cannot show five different offsets in one line.
        settingsRepository.prayerReminderEnabled(FAJR),
        settingsRepository.prayerReminderMinutes(FAJR),
        settingsRepository.prayerAlertStyle(FAJR)
    ) { enabledPrayerCount, masterEnabled, reminderEnabled, reminderMinutes, alertStyle ->
        NotificationSummary(
            notificationsMasterEnabled = masterEnabled,
            enabledPrayerCount = enabledPrayerCount,
            reminderEnabled = reminderEnabled,
            reminderMinutes = reminderMinutes,
            fajrAlertStyle = alertStyle
        )
    }.combine(
        combine(
            settingsRepository.fridayReminderEnabled,
            settingsRepository.khatamReminderEnabled,
            combine(
                WorshipReminderType.entries.map { settingsRepository.worshipReminderEnabled(it.key) }
            ) { flags -> flags.count { it } },
            combine(
                settingsRepository.adhanRespectDnd,
                settingsRepository.notificationVibration,
                settingsRepository.selectedAdhanSound,
                ::Triple,
            ),
        ) { friday, khatam, worshipOn, (dnd, vibration, sound) ->
            NotificationSummary(
                fridayReminderEnabled = friday,
                khatamReminderEnabled = khatam,
                worshipRemindersOn = worshipOn,
                respectDnd = dnd,
                vibrationEnabled = vibration,
                selectedAdhanSound = sound,
            )
        }
    ) { prayers, others ->
        prayers.copy(
            fridayReminderEnabled = others.fridayReminderEnabled,
            khatamReminderEnabled = others.khatamReminderEnabled,
            worshipRemindersOn = others.worshipRemindersOn,
            respectDnd = others.respectDnd,
            vibrationEnabled = others.vibrationEnabled,
            selectedAdhanSound = others.selectedAdhanSound,
        )
    }.catchAndReport(telemetry, AppAnalytics.Feature.SETTINGS, "notification_summary") { emit(NotificationSummary()) }
        .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NotificationSummary()
    )

    /**
     * Today's prayer times for the current location, or null until a location is known.
     *
     * The prayer notification rows show each prayer's time in their header, so the setting
     * reads against the thing it governs rather than as an abstraction.
     */
    /**
     * Today's times for the notification rows — re-derived when the **day** changes, not only
     * when the location does.
     *
     * `LocalDate.now()` was read inside the `map`, so the date was fixed at whatever it was when
     * `getCurrentLocation()` last emitted. A settings screen left open across midnight went on
     * showing yesterday's prayer times next to each notification row. Combining with
     * `todayChanges` makes the day an input rather than an ambient read.
     */
    val todayPrayerTimes: StateFlow<PrayerTimes?> = combine(
        // The calculation settings, not `getCurrentLocation()`. That reads the `locations`
        // table, which is written only by searching for a place and picking it — a user who
        // detected their location by GPS or set it in onboarding has one in preferences and no
        // row, so these rows showed no time at all next to a notification they had enabled.
        prayerUseCases.observeCalculationSettings(),
        todayProvider.todayChanges,
    ) { settings, today ->
        runCatching {
            prayerUseCases.getPrayerTimesForDate(today, settings)
        }.getOrNull()
    }
        .catchAndReport(telemetry, AppAnalytics.Feature.SETTINGS, "today_prayer_times") { emit(null) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    /**
     * The place prayer times are worked out for, as the Settings list shows it (S18), or null
     * while none is set. Read from the calculation settings rather than the `locations` table,
     * which a GPS-located user has no row in — see [todayPrayerTimes].
     */
    val calculationLocationName: StateFlow<String?> = prayerUseCases.observeCalculationSettings()
        .map { settings -> settings.location.takeUnless { it.isFallback }?.name?.takeIf { it.isNotBlank() } }
        .catchAndReport(telemetry, "settings", "location_name") { emit(null) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    init {
        // The Quran observers and the three location queries start only when something collects
        // [quranState] / [locationState] — see [startingOnCollect] (S12).
        observeSettings()
    }

    /**
     * Keeps [quranState] collecting DataStore rather than holding a snapshot
     * read once at construction.
     *
     * `hiltViewModel()` scopes a ViewModel to the *nav back-stack entry*, so the Quran Settings
     * screen and the reciter/translation pickers it opens each run their own [SettingsViewModel].
     * The picker wrote the new reciter to DataStore and updated **its own** `_quranState`; the
     * settings screen behind it kept the snapshot it took at construction, so coming back showed
     * the old reciter (and the old translator) until the screen was destroyed and rebuilt.
     *
     * DataStore is a singleton, so collecting it here means every instance sees the same live
     * value whichever screen changed it — the same fix [notificationSummary] applies to the
     * notification rollup. The optimistic `_quranState.update` in [onEvent] stays: it paints the
     * change on the frame of the tap, and this observer reconciles right behind it.
     */
    private fun observeQuranSettings() {
        val content = combine(
            settingsRepository.quranTranslatorId,
            settingsRepository.quranArabicFont,
            settingsRepository.selectedReciterId,
            settingsRepository.quranMushafScript
        ) { translatorId, arabicFontId, reciterId, script ->
            QuranContentPrefs(translatorId, arabicFontId, reciterId, MushafScript.fromName(script))
        }
        val display = combine(
            settingsRepository.showTranslation,
            settingsRepository.showTransliteration,
            settingsRepository.quranArabicFontSize,
            settingsRepository.quranTranslationFontSize
        ) { showTranslation, showTransliteration, arabicFontSize, translationFontSize ->
            QuranDisplayPrefs(
                showTranslation,
                showTransliteration,
                arabicFontSize,
                translationFontSize
            )
        }
        val behaviour = combine(
            settingsRepository.continuousReading,
            settingsRepository.keepScreenOn,
            settingsRepository.showTajweed,
            settingsRepository.tajweedUnderline
        ) { continuousReading, keepScreenOn, showTajweed, tajweedUnderline ->
            QuranBehaviourPrefs(continuousReading, keepScreenOn, showTajweed, tajweedUnderline)
        }

        combine(content, display, behaviour) { c, d, b -> Triple(c, d, b) }
            .distinctUntilChanged()
            .onEach { (c, d, b) ->
                _quranState.update {
                    it.copy(
                        selectedTranslatorId = c.translatorId,
                        selectedArabicFontId = c.arabicFontId,
                        selectedReciterId = c.reciterId,
                        mushafScript = c.mushafScript,
                        showTranslation = d.showTranslation,
                        showTransliteration = d.showTransliteration,
                        arabicFontSize = d.arabicFontSize,
                        translationFontSize = d.translationFontSize,
                        continuousReading = b.continuousReading,
                        keepScreenOn = b.keepScreenOn,
                        showTajweed = b.showTajweed,
                        tajweedUnderline = b.tajweedUnderline
                    )
                }
            }
            // A DataStore read can throw; a bare launchIn sends that to viewModelScope's
            // handler, which crashes the app. Reported instead, and the screen keeps its state.
            .catchAndReport(telemetry, AppAnalytics.Feature.SETTINGS, "observe_quran_settings")
            .launchIn(viewModelScope)
    }

    /**
     * Keeps [QuranSettingsUiState.previewTranslation] in step with the selected translation
     * so the settings preview card renders the real text of whatever the user just picked.
     *
     * Driven off the persisted preference rather than the picker callback, so it is correct
     * however the value changed. `flatMapLatest` means rapidly switching translations never
     * lets a slow earlier load overwrite a newer one — the first read of a translation also
     * seeds its 6,236 rows, so an earlier one can genuinely still be in flight.
     */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private fun observeQuranPreviewTranslation() {
        settingsRepository.quranTranslatorId
            .distinctUntilChanged()
            .flatMapLatest { translatorId ->
                flow { emit(quranUseCases.getAyahTranslation(PREVIEW_AYAH_ID, translatorId)) }
                    // Inside the flatMapLatest, deliberately. Applied outside, the first
                    // failed read would end the whole chain — `quranTranslatorId` never
                    // completes on its own, but a caught upstream throw completes it anyway —
                    // and the preview would be frozen on the previous translation for the
                    // ViewModel's entire life, with every later change silently doing nothing.
                    .catchAndReport(telemetry, "settings", "preview_translation") { emit(null) }
            }
            .onEach { text ->
                // Keep the previous text on a null (missing/failed) result rather than
                // blanking the card.
                if (text != null) _quranState.update { it.copy(previewTranslation = text) }
            }
            // The inner catch covers the translation read; this one covers the *upstream* —
            // `quranTranslatorId` itself throwing — which nothing caught.
            .catchAndReport(telemetry, AppAnalytics.Feature.SETTINGS, "observe_translator_id")
            .launchIn(viewModelScope)
    }

    /** The adhan preview is a singleton player; it must not outlive the screens that started it. */
    override fun onCleared() {
        adhanAudioManager.stopPreview()
        super.onCleared()
    }

    fun onEvent(event: SettingsEvent) {
        // Every settings-shaped event reports itself, from one table rather than a line in
        // each of 78 branches — which is how 56 of them came to report nothing at all. See
        // `asSettingChange`. The events that are not setting changes return null and are
        // logged where they happen.
        event.asSettingChange()?.let { (setting, value) ->
            telemetry.settingChanged(setting, value)
        }
        when (event) {
            // General
            is SettingsEvent.SetTheme -> {
                _generalState.update { it.copy(theme = event.theme) }
                launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "on_event") {
                    val modeString = when (event.theme) {
                        AppTheme.SYSTEM -> "system"
                        AppTheme.LIGHT -> "light"
                        AppTheme.DARK -> "dark"
                    }
                    settingsRepository.setThemeMode(modeString)
                }
            }

            is SettingsEvent.SetLanguage -> {
                _generalState.update { it.copy(language = event.language) }
                // AppAnalytics.UserProperty.APP_LANGUAGE has been declared and never set, so
                // every segmentation by language has been empty since it was added.
                telemetry.userProperty(
                    AppAnalytics.UserProperty.APP_LANGUAGE,
                    event.language.code
                )
                launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "on_event") {
                    // The language already in use: nothing to store, apply or restart for (S10).
                    // Read from the store, not this instance's state, which may be a snapshot.
                    if (settingsRepository.appLanguage.first() == event.language.code) {
                        return@launchSafely
                    }
                    settingsRepository.setAppLanguage(event.language.code)
                    appLocale.apply(event.language.code)
                    _languageApplied.value = true
                }
            }

            is SettingsEvent.SetHijriPrimary -> {
                _generalState.update { it.copy(useHijriPrimary = event.enabled) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setUseHijriPrimary(event.enabled) }
            }

            is SettingsEvent.SetHijriDayOffset -> {
                _generalState.update { it.copy(hijriDayOffset = event.days) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) {
                    settingsRepository.setHijriDayOffset(event.days)
                    // The offset decides which day is Ramadan, Arafah, Ashura or a white day,
                    // and the worship reminders are armed with it baked in (#738).
                    rescheduleNotifications()
                }
            }

            is SettingsEvent.Set24HourFormat -> {
                _generalState.update { it.copy(use24HourFormat = event.enabled) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setUse24HourFormat(event.enabled) }
            }

            is SettingsEvent.SetHapticFeedback -> {
                _generalState.update { it.copy(hapticFeedback = event.enabled) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setHapticFeedback(event.enabled) }
            }

            is SettingsEvent.SetShowIslamicPatterns -> {
                _generalState.update { it.copy(showIslamicPatterns = event.enabled) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setShowIslamicPatterns(event.enabled) }
            }

            is SettingsEvent.SetPatternStyle -> {
                // The style is the single source of truth for the ornament: NONE is
                // "off". We also keep the legacy boolean in sync so import/export and
                // any remaining reader of showIslamicPatterns stay correct.
                val enabled = event.style != NimazPatternStyle.NONE
                _generalState.update {
                    it.copy(patternStyle = event.style, showIslamicPatterns = enabled)
                }
                launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "on_event") {
                    settingsRepository.setPatternStyle(event.style.name)
                    settingsRepository.setShowIslamicPatterns(enabled)
                }
            }

            is SettingsEvent.SetAnimationsEnabled -> {
                _generalState.update { it.copy(animationsEnabled = event.enabled) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setAnimationsEnabled(event.enabled) }
            }

            is SettingsEvent.SetShowCountdown -> {
                _generalState.update { it.copy(showCountdown = event.enabled) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setShowCountdown(event.enabled) }
            }

            is SettingsEvent.SetShowQuickActions -> {
                _generalState.update { it.copy(showQuickActions = event.enabled) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setShowQuickActions(event.enabled) }
            }

            // Prayer
            is SettingsEvent.SetCalculationMethod -> {
                _prayerState.update { it.copy(calculationMethod = event.method) }
                telemetry.userProperty(
                    AppAnalytics.UserProperty.CALC_METHOD,
                    event.method.name
                )
                launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "on_event") {
                    settingsRepository.setCalculationMethod(event.method.name)
                    rescheduleNotifications()
                }
            }

            is SettingsEvent.SetAsrMethod -> {
                _prayerState.update { it.copy(asrMethod = event.method) }
                launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "on_event") {
                    settingsRepository.setAsrCalculation(event.method.name.lowercase())
                    rescheduleNotifications()
                }
            }

            is SettingsEvent.SetHighLatitudeRule -> {
                _prayerState.update { it.copy(highLatitudeRule = event.rule) }
                launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "on_event") {
                    settingsRepository.setHighLatitudeRule(event.rule.name)
                    rescheduleNotifications()
                }
            }

            is SettingsEvent.SetPrayerAdjustment -> {
                updatePrayerAdjustment(event.prayer, event.minutes)
                launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "on_event") {
                    settingsRepository.setPrayerAdjustment(event.prayer, event.minutes)
                    rescheduleNotifications()
                }
            }

            // Notifications
            is SettingsEvent.SetNotificationsEnabled -> {
                _notificationState.update { it.copy(notificationsEnabled = event.enabled) }
                telemetry.userProperty(
                    AppAnalytics.UserProperty.NOTIFICATIONS_ENABLED,
                    event.enabled.toString()
                )
                launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "on_event") {
                    settingsRepository.setPrayerNotificationsEnabled(event.enabled)
                    rescheduleNotifications()
                }
            }

            is SettingsEvent.SetPrayerNotification -> {
                updatePrayerNotification(event.prayer, event.enabled)
                launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "on_event") {
                    settingsRepository.setPrayerNotificationEnabled(event.prayer, event.enabled)
                    rescheduleNotifications()
                }
            }

            is SettingsEvent.SetAdhanEnabled -> {
                _notificationState.update { it.copy(adhanEnabled = event.enabled) }
                launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "on_event") {
                    settingsRepository.setAdhanEnabled(event.enabled)
                    rescheduleNotifications()
                }
            }

            is SettingsEvent.SetPrayerAlertStyle -> {
                val prayer = event.prayer.lowercase()
                _notificationState.update {
                    it.copy(alertStyles = it.alertStyles + (prayer to event.style))
                }
                // The style is read at fire time, so there is nothing to reschedule.
                launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "on_event") {
                    settingsRepository.setPrayerAlertStyle(prayer, event.style)
                }
            }

            is SettingsEvent.SetPrayerReminderEnabled -> {
                val prayer = event.prayer.lowercase()
                _notificationState.update {
                    it.copy(reminderEnabled = it.reminderEnabled + (prayer to event.enabled))
                }
                launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "on_event") {
                    settingsRepository.setPrayerReminderEnabled(prayer, event.enabled)
                    // The lead time is baked into the alarm, so this one does need rearming.
                    rescheduleNotifications()
                }
            }

            is SettingsEvent.SetPrayerReminderMinutes -> {
                val prayer = event.prayer.lowercase()
                _notificationState.update {
                    it.copy(reminderOffsets = it.reminderOffsets + (prayer to event.minutes))
                }
                launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "on_event") {
                    settingsRepository.setPrayerReminderMinutes(prayer, event.minutes)
                    rescheduleNotifications()
                }
            }

            is SettingsEvent.SetVibrationEnabled -> {
                _notificationState.update { it.copy(vibrationEnabled = event.enabled) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setNotificationVibration(event.enabled) }
            }

            is SettingsEvent.SetRespectDnd -> {
                _notificationState.update { it.copy(respectDnd = event.enabled) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setAdhanRespectDnd(event.enabled) }
            }

            is SettingsEvent.SetReminderMinutes -> {
                _notificationState.update { it.copy(reminderMinutes = event.minutes) }
                launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "on_event") {
                    settingsRepository.setNotificationReminderMinutes(event.minutes)
                    rescheduleNotifications()
                }
            }

            is SettingsEvent.SetReminderForAllPrayers -> {
                val prayers = PrayerAlertStyle.PRAYER_KEYS
                _notificationState.update { state ->
                    state.copy(
                        showReminderBefore = event.enabled,
                        reminderMinutes = event.minutes,
                        reminderEnabled = state.reminderEnabled + prayers.associateWith { event.enabled },
                        reminderOffsets = if (event.enabled) {
                            state.reminderOffsets + prayers.associateWith { event.minutes }
                        } else {
                            state.reminderOffsets
                        },
                    )
                }
                launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "on_event") {
                    // The app-wide pair is what a new prayer's reminder falls back to; the five
                    // per-prayer values are what the alarms are armed from. The lead time is kept
                    // when turning off, so switching back on restores it.
                    settingsRepository.setShowReminderBefore(event.enabled)
                    settingsRepository.setNotificationReminderMinutes(event.minutes)
                    prayers.forEach { prayer ->
                        settingsRepository.setPrayerReminderEnabled(prayer, event.enabled)
                        if (event.enabled) settingsRepository.setPrayerReminderMinutes(prayer, event.minutes)
                    }
                    rescheduleNotifications()
                }
            }

            is SettingsEvent.SetShowReminderBefore -> {
                _notificationState.update { it.copy(showReminderBefore = event.enabled) }
                launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "on_event") {
                    settingsRepository.setShowReminderBefore(event.enabled)
                    rescheduleNotifications()
                }
            }

            is SettingsEvent.SetPersistentNotification -> {
                _notificationState.update { it.copy(persistentNotification = event.enabled) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setPersistentNotification(event.enabled) }
            }

            is SettingsEvent.SetFridayReminderEnabled -> {
                _notificationState.update { it.copy(fridayReminderEnabled = event.enabled) }
                launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "on_event") {
                    settingsRepository.setFridayReminderEnabled(event.enabled)
                    rescheduleNotifications()
                }
            }

            is SettingsEvent.SetFridayReminderMinutes -> {
                _notificationState.update { it.copy(fridayReminderMinutes = event.minutes) }
                launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "on_event") {
                    settingsRepository.setFridayReminderMinutes(event.minutes)
                    rescheduleNotifications()
                }
            }

            is SettingsEvent.SetKhatamReminderEnabled -> {
                _notificationState.update { it.copy(khatamReminderEnabled = event.enabled) }
                launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "on_event") {
                    settingsRepository.setKhatamReminderEnabled(event.enabled)
                    rescheduleNotifications()
                }
            }

            is SettingsEvent.SetKhatamReminderTime -> {
                _notificationState.update { it.copy(khatamReminderTime = event.time) }
                launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "on_event") {
                    settingsRepository.setKhatamReminderTime(event.time)
                    rescheduleNotifications()
                }
            }

            is SettingsEvent.SetWorshipReminderEnabled -> {
                _notificationState.update {
                    it.copy(worshipReminders = it.worshipReminders + (event.key to event.enabled))
                }
                launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "on_event") {
                    settingsRepository.setWorshipReminderEnabled(event.key, event.enabled)
                    rescheduleNotifications()
                }
            }

            is SettingsEvent.SetWorshipReminderOffset -> {
                _notificationState.update {
                    it.copy(worshipOffsets = it.worshipOffsets + (event.key to event.minutes))
                }
                launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "on_event") {
                    settingsRepository.setWorshipReminderOffset(event.key, event.minutes)
                    rescheduleNotifications()
                }
            }

            is SettingsEvent.SetWorshipReminderMode -> {
                _notificationState.update {
                    it.copy(worshipModes = it.worshipModes + (event.key to event.mode))
                }
                launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "on_event") {
                    settingsRepository.setWorshipReminderMode(event.key, event.mode)
                    rescheduleNotifications()
                }
            }

            is SettingsEvent.SetAdhanSound -> {
                _notificationState.update { it.copy(selectedAdhanSound = event.sound) }
                launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "on_event") {
                    settingsRepository.setSelectedAdhanSound(event.sound)
                    // Download the selected adhan if not already downloaded
                    val sound = AdhanSound.fromName(event.sound)
                    if (!adhanAudioManager.isFullyDownloaded(sound)) {
                        adhanDownloader.download(sound.name)
                    }
                }
            }

            is SettingsEvent.PreviewAdhanSound -> {
                // The voice the button belongs to, not the stored one: a preview never selects.
                val sound = AdhanSound.fromName(event.sound)
                launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "on_event") {
                    try {
                        // Ensure both variants are downloaded
                        if (!adhanAudioManager.isFullyDownloaded(sound)) {
                            val success = adhanAudioManager.downloadAdhanWithFajr(sound)
                            if (!success) {
                                _adhanPreviewError.value = R.string.error_adhan_download_failed
                                return@launchSafely
                            }
                        }
                        // Now play the preview
                        adhanAudioManager.preview(sound, false)
                    } catch (e: Exception) {
                        telemetry.failure(AppAnalytics.Feature.SETTINGS, "adhan_preview", e)
                        _adhanPreviewError.value = R.string.error_adhan_preview_failed
                    }
                }
            }

            SettingsEvent.ClearAdhanPreviewError -> _adhanPreviewError.value = null

            SettingsEvent.StopAdhanPreview -> {
                adhanAudioManager.stopPreview()
            }

            // Quran
            is SettingsEvent.SetTranslator -> {
                _quranState.update { it.copy(selectedTranslatorId = event.translatorId) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setQuranTranslatorId(event.translatorId) }
            }

            is SettingsEvent.SetArabicFont -> {
                _quranState.update { it.copy(selectedArabicFontId = event.fontId) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setQuranArabicFont(event.fontId) }
            }

            is SettingsEvent.SetShowTranslation -> {
                _quranState.update { it.copy(showTranslation = event.enabled) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setShowTranslation(event.enabled) }
            }

            is SettingsEvent.SetShowTransliteration -> {
                _quranState.update { it.copy(showTransliteration = event.enabled) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setShowTransliteration(event.enabled) }
            }

            is SettingsEvent.SetArabicFontSize -> {
                _quranState.update { it.copy(arabicFontSize = event.size) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setQuranArabicFontSize(event.size) }
            }

            is SettingsEvent.SetTranslationFontSize -> {
                _quranState.update { it.copy(translationFontSize = event.size) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setQuranTranslationFontSize(event.size) }
            }

            is SettingsEvent.SetContinuousReading -> {
                _quranState.update { it.copy(continuousReading = event.enabled) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setContinuousReading(event.enabled) }
            }

            is SettingsEvent.SetKeepScreenOn -> {
                _quranState.update { it.copy(keepScreenOn = event.enabled) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setKeepScreenOn(event.enabled) }
            }

            is SettingsEvent.PreviewReciter -> {
                telemetry.featureUsed(AppAnalytics.Feature.SETTINGS, "preview_reciter")
                _previewingReciterId.value = event.reciterId
                quranPlayback.setReciter(event.reciterId, restartIfPlaying = false)
                // An explicit one-ayah playlist. The old path handed `playFromAyah` whatever the
                // reader happened to have loaded, which on this destination was nothing at all.
                quranPlayback.setContinuousPlayback(false)
                quranPlayback.playFromAyah(
                    ayahGlobalId = PREVIEW_AYAH.ayahGlobalId,
                    allAyahs = listOf(PREVIEW_AYAH),
                    title = PREVIEW_TITLE,
                )
            }

            SettingsEvent.StopReciterPreview -> {
                _previewingReciterId.value = null
                quranPlayback.stop()
            }

            is SettingsEvent.SetReciter -> {
                _quranState.update { it.copy(selectedReciterId = event.reciterId) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setSelectedReciterId(event.reciterId) }
            }

            is SettingsEvent.SetShowTajweed -> {
                _quranState.update { it.copy(showTajweed = event.enabled) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setShowTajweed(event.enabled) }
            }

            is SettingsEvent.SetTajweedUnderline -> {
                _quranState.update { it.copy(tajweedUnderline = event.enabled) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setTajweedUnderline(event.enabled) }
            }

            is SettingsEvent.SetMushafScript -> {
                _quranState.update { it.copy(mushafScript = event.script) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setQuranMushafScript(event.script.name) }
            }

            // Dua
            is SettingsEvent.SetDuaArabicFont -> {
                _duaState.update { it.copy(selectedArabicFontId = event.fontId) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setDuaArabicFont(event.fontId) }
            }

            is SettingsEvent.SetDuaArabicFontSize -> {
                _duaState.update { it.copy(arabicFontSize = event.size) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setDuaArabicFontSize(event.size) }
            }

            is SettingsEvent.SetDuaTranslationFontSize -> {
                _duaState.update { it.copy(translationFontSize = event.size) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setDuaTranslationFontSize(event.size) }
            }

            is SettingsEvent.SetDuaShowArabic -> {
                _duaState.update { it.copy(showArabic = event.enabled) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setDuaShowArabic(event.enabled) }
            }

            is SettingsEvent.SetDuaShowTransliteration -> {
                _duaState.update { it.copy(showTransliteration = event.enabled) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setDuaShowTransliteration(event.enabled) }
            }

            is SettingsEvent.SetDuaShowTranslation -> {
                _duaState.update { it.copy(showTranslation = event.enabled) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setDuaShowTranslation(event.enabled) }
            }

            // Hadith
            is SettingsEvent.SetHadithArabicFont -> {
                _hadithState.update { it.copy(selectedArabicFontId = event.fontId) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setHadithArabicFont(event.fontId) }
            }

            is SettingsEvent.SetHadithArabicFontSize -> {
                _hadithState.update { it.copy(arabicFontSize = event.size) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setHadithArabicFontSize(event.size) }
            }

            is SettingsEvent.SetHadithTranslationFontSize -> {
                _hadithState.update { it.copy(translationFontSize = event.size) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setHadithTranslationFontSize(event.size) }
            }

            is SettingsEvent.SetHadithShowArabic -> {
                _hadithState.update { it.copy(showArabic = event.enabled) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setHadithShowArabic(event.enabled) }
            }

            is SettingsEvent.SetHadithShowTranslation -> {
                _hadithState.update { it.copy(showTranslation = event.enabled) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setHadithShowTranslation(event.enabled) }
            }

            is SettingsEvent.SetHadithShowGrade -> {
                _hadithState.update { it.copy(showGrade = event.enabled) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setHadithShowGrade(event.enabled) }
            }

            is SettingsEvent.SetHadithShowChain -> {
                _hadithState.update { it.copy(showChain = event.enabled) }
                launchSafely(
                    telemetry,
                    AppAnalytics.Feature.SETTINGS,
                    "on_event"
                ) { settingsRepository.setHadithShowChain(event.enabled) }
            }

            // Location
            is SettingsEvent.SetCurrentLocation -> setCurrentLocation(event.location)
            is SettingsEvent.AddLocation -> addLocation(event.location)
            is SettingsEvent.RemoveLocation -> removeLocation(event.location)
            is SettingsEvent.ToggleLocationFavorite -> toggleLocationFavorite(event.locationId)
            // Actions
            SettingsEvent.ResetToDefaults -> resetToDefaults()
            SettingsEvent.TestNotification -> {
                // AppAnalytics.logTestNotification exists for exactly this and was never
                // called, so "did the user try a test notification before reporting that
                // notifications do not work" has been unanswerable.
                telemetry.featureUsed(AppAnalytics.Feature.SETTINGS, "test_notification")
                telemetry.testNotification(allPrayers = false)
                prayerNotificationTester.sendTestNotification()
            }

            SettingsEvent.TestAllNotifications -> {
                telemetry.featureUsed(AppAnalytics.Feature.SETTINGS, "test_all_notifications")
                telemetry.testNotification(allPrayers = true)
                prayerNotificationTester.sendAllPrayerTestNotifications()
            }

            SettingsEvent.ResetNotifications -> {
                telemetry.featureUsed(AppAnalytics.Feature.SETTINGS, "reset_notifications")
                launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "on_event") {
                    prayerAlarmScheduler.cancelAllPrayerNotifications()
                    rescheduleNotifications()
                }
            }

            SettingsEvent.DeleteAllData -> deleteAllData()

            SettingsEvent.LanguageAppliedHandled -> { _languageApplied.value = false }
        }
    }

    /**
     * Keeps the general, prayer, notification, Dua and Hadith states **collecting** DataStore,
     * the way [observeQuranSettings] already did for the Qur'an block.
     *
     * This was `loadSettings()`: fifty-odd `.first()` reads at construction. Every settings screen
     * gets its own [SettingsViewModel] (`hiltViewModel()` is scoped to the back-stack entry), so
     * changing the theme, the calculation method or a notification on a sub-screen wrote DataStore
     * and that sub-screen's own state — and the Settings hub behind it went on showing the value
     * it had read when it opened. Observing makes every instance follow the one singleton store.
     *
     * The optimistic `_xState.update` calls in [onEvent] stay: they paint the change on the frame
     * of the tap, and these observers reconcile right behind them. Each group is caught on its
     * own, so one unreadable preference cannot stop the others from loading.
     */
    private fun observeSettings() {
        observeGeneralSettings()
        observePrayerSettings()
        observeNotificationSettings()
        observeDuaSettings()
        observeHadithSettings()
    }

    private fun observeGeneralSettings() {
        val appearance = combine(
            settingsRepository.themeMode,
            settingsRepository.appLanguage,
            settingsRepository.showIslamicPatterns,
            settingsRepository.patternStyle,
        ) { theme, language, showPatterns, patternStyle ->
            GeneralAppearancePrefs(theme, language, showPatterns, patternStyle)
        }
        val behaviour = combine(
            settingsRepository.animationsEnabled,
            settingsRepository.showCountdown,
            settingsRepository.showQuickActions,
            settingsRepository.hapticFeedback,
        ) { animations, countdown, quickActions, haptics ->
            GeneralBehaviourPrefs(animations, countdown, quickActions, haptics)
        }
        val dates = combine(
            settingsRepository.use24HourFormat,
            settingsRepository.useHijriPrimary,
            settingsRepository.hijriDayOffset,
        ) { use24Hour, useHijri, hijriOffset -> GeneralDatePrefs(use24Hour, useHijri, hijriOffset) }

        combine(appearance, behaviour, dates) { a, b, d -> Triple(a, b, d) }
            .distinctUntilChanged()
            .onEach { (a, b, d) ->
                val theme = when (a.theme) {
                    "light" -> AppTheme.LIGHT
                    "dark" -> AppTheme.DARK
                    else -> AppTheme.SYSTEM
                }
                val language =
                    AppLanguage.entries.find { it.code == a.language } ?: AppLanguage.ENGLISH
                val patternStyle = NimazPatternStyle.fromKey(a.patternStyle)
                    .let { if (a.showIslamicPatterns) it else NimazPatternStyle.NONE }
                _generalState.update {
                    it.copy(
                        theme = theme,
                        language = language,
                        showIslamicPatterns = a.showIslamicPatterns,
                        animationsEnabled = b.animationsEnabled,
                        showCountdown = b.showCountdown,
                        showQuickActions = b.showQuickActions,
                        hapticFeedback = b.hapticFeedback,
                        use24HourFormat = d.use24HourFormat,
                        useHijriPrimary = d.useHijriPrimary,
                        hijriDayOffset = d.hijriDayOffset,
                        patternStyle = patternStyle
                    )
                }
            }
            .catchAndReport(telemetry, AppAnalytics.Feature.SETTINGS, "observe_general_settings")
            .launchIn(viewModelScope)
    }

    private fun observePrayerSettings() {
        val methods = combine(
            settingsRepository.calculationMethod,
            settingsRepository.asrCalculation,
            settingsRepository.highLatitudeRule,
        ) { method, asr, highLat -> Triple(method, asr, highLat) }
            .distinctUntilChanged()
        val adjustments = combine(
            listOf(
                settingsRepository.fajrAdjustment,
                settingsRepository.sunriseAdjustment,
                settingsRepository.dhuhrAdjustment,
                settingsRepository.asrAdjustment,
                settingsRepository.maghribAdjustment,
                settingsRepository.ishaAdjustment,
            )
        ) { it.toList() }

        combine(methods, adjustments) { m, adj -> m to adj }
            .distinctUntilChanged()
            .onEach { (m, adj) ->
                val (calcMethodStr, asrStr, highLatStr) = m
                // `valueOf` inside `catch (_: Exception)`, falling back to MWL. Two things were
                // wrong with that: the exception carried the only evidence that a persisted
                // method could not be read and it was dropped on the floor, and `valueOf` is
                // stricter than what the app persists — `CalculationMethod.fromString` accepts
                // "MWL" and "ISNA" style aliases, so a legitimately stored value could be
                // silently reset to MWL. Prayer times are the app's core output; a settings
                // screen quietly showing a method the user did not choose is not a small bug.
                val calcMethod = CalculationMethod.parseOrNull(calcMethodStr)
                    ?: run {
                        telemetry.error(
                            AppAnalytics.Feature.SETTINGS,
                            "unreadable_calculation_method",
                        )
                        CalculationMethod.MUSLIM_WORLD_LEAGUE
                    }
                // Routed through the domain parser rather than a hand-written comparison, so a
                // rename of AsrCalculation.HANAFI cannot compile and silently mean STANDARD.
                val asrMethod = AsrCalculation.fromString(asrStr)
                // The domain parser accepts both the old and the new spelling, so a value
                // persisted by the deleted presentation enum still reads back correctly.
                val highLat = HighLatitudeRule.fromString(highLatStr)
                    ?: run {
                        // Same rule as the calculation method above: fall back, but say so.
                        telemetry.error(
                            AppAnalytics.Feature.SETTINGS,
                            "unreadable_high_latitude_rule",
                        )
                        HighLatitudeRule.MIDDLE_OF_THE_NIGHT
                    }
                _prayerState.update {
                    it.copy(
                        calculationMethod = calcMethod,
                        asrMethod = asrMethod,
                        highLatitudeRule = highLat,
                        fajrAdjustment = adj[0],
                        sunriseAdjustment = adj[1],
                        dhuhrAdjustment = adj[2],
                        asrAdjustment = adj[3],
                        maghribAdjustment = adj[4],
                        ishaAdjustment = adj[5]
                    )
                }
            }
            .catchAndReport(telemetry, AppAnalytics.Feature.SETTINGS, "observe_prayer_settings")
            .launchIn(viewModelScope)
    }

    private fun observeNotificationSettings() {
        val core = combine(
            settingsRepository.prayerNotificationsEnabled,
            settingsRepository.adhanEnabled,
            settingsRepository.notificationVibration,
            settingsRepository.notificationReminderMinutes,
            settingsRepository.showReminderBefore,
        ) { enabled, adhan, vibration, reminderMinutes, showReminder ->
            NotificationCorePrefs(enabled, adhan, vibration, reminderMinutes, showReminder)
        }
        val extras = combine(
            settingsRepository.persistentNotification,
            settingsRepository.fridayReminderEnabled,
            settingsRepository.fridayReminderMinutes,
            settingsRepository.khatamReminderEnabled,
            settingsRepository.khatamReminderTime,
        ) { persistent, friday, fridayMinutes, khatam, khatamAt ->
            NotificationExtraPrefs(persistent, friday, fridayMinutes, khatam, khatamAt)
        }
        val sound = combine(
            settingsRepository.adhanRespectDnd,
            settingsRepository.selectedAdhanSound,
        ) { respectDnd, adhanSound -> respectDnd to adhanSound }
        val perPrayer = combine(
            listOf(
                settingsRepository.fajrNotificationEnabled,
                settingsRepository.sunriseNotificationEnabled,
                settingsRepository.dhuhrNotificationEnabled,
                settingsRepository.asrNotificationEnabled,
                settingsRepository.maghribNotificationEnabled,
                settingsRepository.ishaNotificationEnabled,
            )
        ) { it.toList() }
        val base = combine(core, extras, sound, perPrayer) { c, e, s, p ->
            NotificationBasePrefs(c, e, s.first, s.second, p)
        }

        // Per-prayer alert style and reminder. The migration in AppInitializer has already
        // carried an existing install onto these, so they are the truth here.
        val prayerKeys = PrayerAlertStyle.PRAYER_KEYS
        val alerts = combine(
            keyed(prayerKeys) { settingsRepository.prayerAlertStyle(it) },
            keyed(prayerKeys) { settingsRepository.prayerReminderEnabled(it) },
            keyed(prayerKeys) { settingsRepository.prayerReminderMinutes(it) },
        ) { styles, enabled, offsets -> Triple(styles, enabled, offsets) }

        // Extended worship reminders — enabled flags + offsets keyed by type.
        val worshipTypes = com.arshadshah.nimaz.domain.model.WorshipReminderType.entries
        val witr = com.arshadshah.nimaz.domain.model.WorshipReminderType.WITR.key
        val worship = combine(
            keyed(worshipTypes.map { it.key }) { settingsRepository.worshipReminderEnabled(it) },
            keyed(worshipTypes.map { it.key }) { key ->
                settingsRepository.worshipReminderOffset(
                    key,
                    worshipTypes.first { it.key == key }.defaultOffsetMinutes
                )
            },
            settingsRepository.worshipReminderMode(
                witr,
                com.arshadshah.nimaz.domain.worship.WorshipReminderCalculator.WITR_MODE_AFTER_ISHA
            ).map { mapOf(witr to it) },
        ) { enabled, offsets, modes -> Triple(enabled, offsets, modes) }

        combine(base, alerts, worship) { b, a, w -> Triple(b, a, w) }
            .distinctUntilChanged()
            .onEach { (b, a, w) ->
                _notificationState.update {
                    it.copy(
                        notificationsEnabled = b.core.notificationsEnabled,
                        adhanEnabled = b.core.adhanEnabled,
                        alertStyles = a.first,
                        reminderEnabled = a.second,
                        reminderOffsets = a.third,
                        vibrationEnabled = b.core.vibrationEnabled,
                        reminderMinutes = b.core.reminderMinutes,
                        showReminderBefore = b.core.showReminderBefore,
                        persistentNotification = b.extras.persistentNotification,
                        fridayReminderEnabled = b.extras.fridayReminderEnabled,
                        fridayReminderMinutes = b.extras.fridayReminderMinutes,
                        khatamReminderEnabled = b.extras.khatamReminderEnabled,
                        khatamReminderTime = b.extras.khatamReminderTime,
                        respectDnd = b.respectDnd,
                        selectedAdhanSound = b.selectedAdhanSound,
                        fajrNotification = b.perPrayer[0],
                        sunriseNotification = b.perPrayer[1],
                        dhuhrNotification = b.perPrayer[2],
                        asrNotification = b.perPrayer[3],
                        maghribNotification = b.perPrayer[4],
                        ishaNotification = b.perPrayer[5],
                        worshipReminders = w.first,
                        worshipOffsets = w.second,
                        worshipModes = w.third
                    )
                }
            }
            .catchAndReport(
                telemetry,
                AppAnalytics.Feature.SETTINGS,
                "observe_notification_settings"
            )
            .launchIn(viewModelScope)
    }

    // Quran settings are not observed here: [observeQuranSettings] starts with the first
    // collector of [quranState] (S12).

    private fun observeDuaSettings() {
        combine(
            combine(
                settingsRepository.duaArabicFont,
                settingsRepository.duaArabicFontSize,
                settingsRepository.duaTranslationFontSize,
            ) { font, arabicSize, translationSize -> Triple(font, arabicSize, translationSize) },
            combine(
                settingsRepository.duaShowArabic,
                settingsRepository.duaShowTransliteration,
                settingsRepository.duaShowTranslation,
            ) { arabic, transliteration, translation -> Triple(arabic, transliteration, translation) },
        ) { fonts, shows -> fonts to shows }
            .distinctUntilChanged()
            .onEach { (fonts, shows) ->
                _duaState.update {
                    it.copy(
                        selectedArabicFontId = fonts.first,
                        arabicFontSize = fonts.second,
                        translationFontSize = fonts.third,
                        showArabic = shows.first,
                        showTransliteration = shows.second,
                        showTranslation = shows.third
                    )
                }
            }
            .catchAndReport(telemetry, AppAnalytics.Feature.SETTINGS, "observe_dua_settings")
            .launchIn(viewModelScope)
    }

    private fun observeHadithSettings() {
        combine(
            combine(
                settingsRepository.hadithArabicFont,
                settingsRepository.hadithArabicFontSize,
                settingsRepository.hadithTranslationFontSize,
            ) { font, arabicSize, translationSize -> Triple(font, arabicSize, translationSize) },
            combine(
                listOf(
                    settingsRepository.hadithShowArabic,
                    settingsRepository.hadithShowTranslation,
                    settingsRepository.hadithShowGrade,
                    settingsRepository.hadithShowChain,
                )
            ) { it.toList() },
        ) { fonts, shows -> fonts to shows }
            .distinctUntilChanged()
            .onEach { (fonts, shows) ->
                _hadithState.update {
                    it.copy(
                        selectedArabicFontId = fonts.first,
                        arabicFontSize = fonts.second,
                        translationFontSize = fonts.third,
                        showArabic = shows[0],
                        showTranslation = shows[1],
                        showGrade = shows[2],
                        showChain = shows[3]
                    )
                }
            }
            .catchAndReport(telemetry, AppAnalytics.Feature.SETTINGS, "observe_hadith_settings")
            .launchIn(viewModelScope)
    }

    /** One flow per key, combined into a map keyed by the key each was read for. */
    private inline fun <reified T> keyed(keys: List<String>, read: (String) -> Flow<T>): Flow<Map<String, T>> =
        combine(keys.map { key -> read(key).map { key to it } }) { pairs -> pairs.toMap() }

    private fun loadLocations() {
        launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "load_locations") {
            prayerUseCases.getCurrentLocation().collect { location ->
                _locationState.update { it.copy(currentLocation = location) }
            }
        }

        launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "load_locations") {
            prayerUseCases.getAllLocations().collect { locations ->
                _locationState.update { it.copy(savedLocations = locations, isLoading = false) }
            }
        }

        launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "load_locations") {
            prayerUseCases.getFavoriteLocations().collect { favorites ->
                _locationState.update { it.copy(favoriteLocations = favorites) }
            }
        }
    }

    /**
     * Delegates to [RescheduleNotificationsUseCase], which reads the persisted values —
     * serialized and coalesced: at most one rebuild runs at a time, and any number of requests
     * made meanwhile become one more.
     *
     * This used to build the alarm set from `_notificationState.value` and `_prayerState.value`
     * — construction-time snapshots. Since `hiltViewModel()` gives each settings screen its own
     * instance, one screen's snapshot went stale as soon as another wrote, and a prayer the
     * user had switched off in Notification Settings was re-armed by an unrelated change in
     * Prayer Settings. See the use case's KDoc.
     */
    private fun rescheduleNotifications() {
        reschedulePending = true
        if (rescheduleJob?.isActive == true) return
        rescheduleJob = launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "reschedule") {
            // Requests that arrive while one runs fold into one more pass, run after it — never
            // a second rebuild racing the first (S11). Confined to viewModelScope's thread, so
            // the flag needs no lock; the scheduling itself runs off it (the use case).
            while (reschedulePending) {
                reschedulePending = false
                rescheduleNotificationsUseCase()
            }
        }
    }

    private var rescheduleJob: Job? = null
    private var reschedulePending = false

    private fun updatePrayerAdjustment(prayer: String, minutes: Int) {
        _prayerState.update { state ->
            when (prayer.lowercase()) {
                "fajr" -> state.copy(fajrAdjustment = minutes)
                "sunrise" -> state.copy(sunriseAdjustment = minutes)
                "dhuhr" -> state.copy(dhuhrAdjustment = minutes)
                "asr" -> state.copy(asrAdjustment = minutes)
                "maghrib" -> state.copy(maghribAdjustment = minutes)
                "isha" -> state.copy(ishaAdjustment = minutes)
                else -> state
            }
        }
    }

    private fun updatePrayerNotification(prayer: String, enabled: Boolean) {
        _notificationState.update { state ->
            when (prayer.lowercase()) {
                "fajr" -> state.copy(fajrNotification = enabled)
                "sunrise" -> state.copy(sunriseNotification = enabled)
                "dhuhr" -> state.copy(dhuhrNotification = enabled)
                "asr" -> state.copy(asrNotification = enabled)
                "maghrib" -> state.copy(maghribNotification = enabled)
                "isha" -> state.copy(ishaNotification = enabled)
                else -> state
            }
        }
    }

    private fun setCurrentLocation(location: Location) {
        launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "set_current_location") {
            val id = prayerUseCases.insertLocation(location)
            prayerUseCases.setCurrentLocation(id)
            // The database flag is what the location list shows; the stored coordinates are
            // what prayer times and alarms are computed from. This set only the first, so the
            // alerts stayed on the previous city (S2). The name follows LocationViewModel's
            // "City, Country" form.
            changeLocation(
                latitude = location.latitude,
                longitude = location.longitude,
                name = listOfNotNull(location.name, location.country?.takeIf { it.isNotBlank() })
                    .joinToString(", "),
            )
        }
    }

    private fun addLocation(location: Location) {
        launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "add_location") {
            prayerUseCases.insertLocation(location)
        }
    }

    private fun removeLocation(location: Location) {
        launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "remove_location") {
            prayerUseCases.deleteLocation(location)
        }
    }

    private fun toggleLocationFavorite(locationId: Long) {
        launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "toggle_location_favorite") {
            prayerUseCases.toggleFavorite(locationId)
        }
    }

    /**
     * The three destructive actions were the least instrumented in the app, which is exactly
     * backwards: a wipe is the event you most want to see in a funnel, because it is either
     * someone tidying up or someone about to uninstall, and the two look nothing alike in
     * context. Logged before the work, so an action that fails part-way is still visible.
     */
    private fun resetToDefaults() {
        telemetry.featureUsed(AppAnalytics.Feature.SETTINGS, "reset_to_defaults")
        launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "reset_to_defaults") {
            settingsRepository.clearAllData()
            resetAllUiState()
            _shouldRestart.value = true
        }
    }

    /**
     * Every settings surface back to its defaults, in one place.
     *
     * The two reset paths disagreed about what "reset everything" means: `resetToDefaults`
     * cleared general, prayer, notification and Quran; `deleteAllData` cleared those plus
     * location; **neither** cleared Dua or Hadith. So after "reset to defaults" the Dua and
     * Hadith settings screens went on showing pre-reset font sizes. `_shouldRestart` papered
     * over it — the app restarts and reloads — but two functions that disagree about the same
     * word are a trap for the next person to add a state holder to only one of them.
     */
    private fun resetAllUiState() {
        _generalState.update { GeneralSettingsUiState() }
        _prayerState.update { PrayerSettingsUiState() }
        _notificationState.update { NotificationSettingsUiState() }
        _quranState.update { QuranSettingsUiState() }
        _duaState.update { DuaSettingsUiState() }
        _hadithState.update { HadithSettingsUiState() }
        _locationState.update { LocationSettingsUiState() }
    }

    private fun deleteAllData() {
        telemetry.featureUsed(AppAnalytics.Feature.SETTINGS, "delete_all_data")
        launchSafely(telemetry, AppAnalytics.Feature.SETTINGS, "delete_all_data") {
            // Everything the person made lives in the user database now, so "delete all my
            // data" clears that one — and it is a much more honest operation for it: the
            // content database is not touched at all, so there is no way for this to reach
            // the corpus, and no way for it to miss a table by forgetting a DAO.
            clearAllUserData()

            // The content database is deliberately not touched. Content is not user data: the
            // corpus, and the presets we ship, are ours to replace and never theirs to lose.

            // Clear DataStore preferences
            settingsRepository.clearAllData()

            // Reset UI state to defaults
            resetAllUiState()
            _shouldRestart.value = true
        }
    }

    /** Grouping types for [observeGeneralSettings] — `combine` takes at most five typed flows. */
    private data class GeneralAppearancePrefs(
        val theme: String,
        val language: String,
        val showIslamicPatterns: Boolean,
        val patternStyle: String
    )

    private data class GeneralBehaviourPrefs(
        val animationsEnabled: Boolean,
        val showCountdown: Boolean,
        val showQuickActions: Boolean,
        val hapticFeedback: Boolean
    )

    private data class GeneralDatePrefs(
        val use24HourFormat: Boolean,
        val useHijriPrimary: Boolean,
        val hijriDayOffset: Int
    )

    /** Grouping types for [observeNotificationSettings]. */
    private data class NotificationCorePrefs(
        val notificationsEnabled: Boolean,
        val adhanEnabled: Boolean,
        val vibrationEnabled: Boolean,
        val reminderMinutes: Int,
        val showReminderBefore: Boolean
    )

    private data class NotificationExtraPrefs(
        val persistentNotification: Boolean,
        val fridayReminderEnabled: Boolean,
        val fridayReminderMinutes: Int,
        val khatamReminderEnabled: Boolean,
        val khatamReminderTime: String
    )

    private data class NotificationBasePrefs(
        val core: NotificationCorePrefs,
        val extras: NotificationExtraPrefs,
        val respectDnd: Boolean,
        val selectedAdhanSound: String,
        val perPrayer: List<Boolean>
    )

    /** Grouping types for [observeQuranSettings] — `combine` takes at most five typed flows. */
    private data class QuranContentPrefs(
        val translatorId: String,
        val arabicFontId: String,
        val reciterId: String?,
        val mushafScript: MushafScript
    )

    private data class QuranDisplayPrefs(
        val showTranslation: Boolean,
        val showTransliteration: Boolean,
        val arabicFontSize: Float,
        val translationFontSize: Float
    )

    private data class QuranBehaviourPrefs(
        val continuousReading: Boolean,
        val keepScreenOn: Boolean,
        val showTajweed: Boolean,
        val tajweedUnderline: Boolean
    )

    private companion object {
        /**
         * Global ayah id of the verse the Quran settings preview card renders — Al-Fatihah
         * 1:1, the Bismillah. Kept next to the loader so the preview's Arabic and its
         * translation can never drift apart.
         */
        const val PREVIEW_AYAH_ID = 1

        /**
         * The same verse, as the one-item playlist a reciter preview plays.
         *
         * A fixed ayah rather than "whatever is loaded": `SelectReciterScreen` loads no surah,
         * which is exactly how the previous preview came to hand `playFromAyah` an empty list.
         */
        val PREVIEW_AYAH = AyahAudioItem(ayahGlobalId = 1, surahNumber = 1, ayahNumber = 1)

        /** Shown in the media notification while a preview plays. */
        const val PREVIEW_TITLE = "Al-Fatiha"
    }
}

private fun PrayerTimes.byType(): Map<PrayerType, LocalDateTime> = mapOf(
    PrayerType.FAJR to fajr,
    PrayerType.SUNRISE to sunrise,
    PrayerType.DHUHR to dhuhr,
    PrayerType.ASR to asr,
    PrayerType.MAGHRIB to maghrib,
    PrayerType.ISHA to isha,
)

/**
 * A [StateFlow] that reads exactly like [this] — same `value`, same emissions — but runs [start]
 * once, the first time anything collects it (S12).
 *
 * Event handlers keep writing the backing `MutableStateFlow` directly, so `value` is right with
 * or without a collector; only the *observers* — DataStore reconciliation, a database query —
 * wait until a screen actually shows the state.
 */
@OptIn(ExperimentalForInheritanceCoroutinesApi::class)
private fun <T> MutableStateFlow<T>.startingOnCollect(start: () -> Unit): StateFlow<T> {
    val source = this
    val started = AtomicBoolean(false)
    return object : StateFlow<T> by source {
        override suspend fun collect(collector: FlowCollector<T>): Nothing {
            if (started.compareAndSet(false, true)) start()
            source.collect(collector)
        }
    }
}
