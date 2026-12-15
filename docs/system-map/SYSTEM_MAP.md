# Nimaz — System map (generated)

> **GENERATED — do not edit; run `python3 scripts/system_map/generate.py`.**
> Every fact here is parsed from the build files, manifests and Kotlin sources.
> `python3 scripts/system_map/generate.py --check` fails CI when this file is stale.
> Model schema version 1 · 23 Gradle modules · machine-readable form: [`system-map.json`](system-map.json) · viewer: `index.html`.

## Modules

| Module | Kind | Plugins | .kt files | Lines | Line floor | Branch floor | Manifest components |
|---|---|---|---:|---:|---:|---:|---:|
| `:app` | app | `nimaz.android.application`, `nimaz.android.compose`, `nimaz.android.hilt`, `org.jetbrains.kotlin.plugin.serialization`, `kotlin-parcelize`, `com.mikepenz.aboutlibraries.plugin.android`, `androidx.baselineprofile`, `jacoco` (+ conditional `com.google.firebase.crashlytics`, `com.google.firebase.firebase-perf`, `com.google.gms.google-services`) | 33 | 6855 | 0.80 | — | 8 |
| `:baselineprofile` | test | `com.android.test`, `androidx.baselineprofile` | 1 | 185 | — | — | — |
| `:core:common` | core | `nimaz.android.library`, `jacoco` | 18 | 2216 | 0.80 | 0.80 | 0 |
| `:core:data` | core | `nimaz.android.library`, `nimaz.android.hilt`, `org.jetbrains.kotlin.plugin.serialization`, `jacoco` | 48 | 9019 | 0.80 | 0.80 | 0 |
| `:core:database` | core | `nimaz.android.library`, `nimaz.android.hilt`, `jacoco` | 51 | 7013 | 0.80 | 0.80 | — |
| `:core:datastore` | core | `nimaz.android.library`, `nimaz.android.hilt`, `org.jetbrains.kotlin.plugin.serialization`, `jacoco` | 7 | 1618 | 0.80 | 0.80 | — |
| `:core:domain` | core | `nimaz.jvm.library`, `com.google.devtools.ksp`, `java-test-fixtures`, `jacoco` | 148 | 14048 | 0.80 | 0.80 | — |
| `:core:navigation` | core | `nimaz.android.library`, `nimaz.android.compose`, `org.jetbrains.kotlin.plugin.serialization`, `jacoco` | 9 | 1078 | 0.80 | 0.80 | — |
| `:core:rail` | core | `nimaz.android.library`, `nimaz.android.compose` | 7 | 1139 | — | — | 0 |
| `:core:ui` | core | `nimaz.android.library`, `nimaz.android.compose`, `org.jetbrains.kotlin.plugin.serialization`, `jacoco` | 168 | 33953 | 0.80 | 0.80 | — |
| `:feature:about` | feature | `nimaz.android.feature`, `jacoco` | 27 | 4379 | 0.80 | 0.80 | — |
| `:feature:calendar` | feature | `nimaz.android.feature`, `jacoco` | 6 | 808 | 0.80 | 0.80 | — |
| `:feature:content` | feature | `nimaz.android.feature`, `kotlin-parcelize`, `jacoco` | 74 | 11018 | 0.80 | 0.79 | — |
| `:feature:home` | feature | `nimaz.android.feature`, `jacoco` | 16 | 3427 | 0.80 | 0.80 | — |
| `:feature:onboarding` | feature | `nimaz.android.feature`, `jacoco` | 6 | 755 | 0.80 | 0.80 | — |
| `:feature:prayer` | feature | `nimaz.android.feature`, `jacoco` | 28 | 5660 | 0.80 | 0.60 | — |
| `:feature:quran` | feature | `nimaz.android.feature`, `kotlin-parcelize`, `org.jetbrains.kotlin.plugin.serialization`, `jacoco` | 94 | 24732 | 0.80 | 0.60 | — |
| `:feature:search` | feature | `nimaz.android.feature`, `jacoco` | 9 | 2413 | 0.80 | 0.80 | — |
| `:feature:settings` | feature | `nimaz.android.feature`, `kotlin-parcelize`, `jacoco` | 43 | 13285 | 0.80 | 0.80 | — |
| `:feature:stats` | feature | `nimaz.android.feature`, `jacoco` | 4 | 919 | 0.80 | 0.60 | — |
| `:feature:tools` | feature | `nimaz.android.feature`, `jacoco` | 6 | 2090 | 0.80 | 0.75 | — |
| `:feature:tracker` | feature | `nimaz.android.feature`, `jacoco` | 35 | 10260 | 0.80 | 0.80 | — |
| `:feature:widget` | feature | `nimaz.android.feature`, `org.jetbrains.kotlin.plugin.serialization`, `jacoco` | 38 | 3783 | 0.80 | 0.80 | 7 |

## Module dependencies

Main scope (`api` / `implementation` / `compileOnly` / `runtimeOnly`):

- `:app` → `:core:common`, `:core:data`, `:core:database`, `:core:datastore`, `:core:domain`, `:core:navigation`, `:core:ui`, `:feature:about`, `:feature:calendar`, `:feature:content`, `:feature:home`, `:feature:onboarding`, `:feature:prayer`, `:feature:quran`, `:feature:search`, `:feature:settings`, `:feature:stats`, `:feature:tools`, `:feature:tracker`, `:feature:widget`
- `:core:common` → `:core:domain` (api)
- `:core:data` → `:core:common`, `:core:database`, `:core:datastore`, `:core:domain` (api)
- `:core:database` → `:core:common`, `:core:domain` (api)
- `:core:datastore` → `:core:domain` (api)
- `:core:navigation` → `:core:domain` (api)
- `:core:ui` → `:core:common`, `:core:domain` (api), `:core:rail`
- `:feature:about` → `:core:common`, `:core:domain`, `:core:navigation`, `:core:ui`
- `:feature:calendar` → `:core:common`, `:core:domain`, `:core:navigation`, `:core:ui`
- `:feature:content` → `:core:common`, `:core:domain`, `:core:navigation`, `:core:ui`
- `:feature:home` → `:core:common`, `:core:domain`, `:core:navigation`, `:core:ui`
- `:feature:onboarding` → `:core:common`, `:core:domain`, `:core:navigation`, `:core:ui`
- `:feature:prayer` → `:core:common`, `:core:domain`, `:core:navigation`, `:core:ui`
- `:feature:quran` → `:core:common`, `:core:domain`, `:core:navigation`, `:core:ui`
- `:feature:search` → `:core:common`, `:core:domain`, `:core:navigation`, `:core:ui`
- `:feature:settings` → `:core:common`, `:core:data`, `:core:domain`, `:core:navigation`, `:core:ui`
- `:feature:stats` → `:core:common`, `:core:domain`, `:core:navigation`, `:core:ui`
- `:feature:tools` → `:core:common`, `:core:domain`, `:core:navigation`, `:core:ui`
- `:feature:tracker` → `:core:common`, `:core:domain`, `:core:navigation`, `:core:ui`
- `:feature:widget` → `:core:common`, `:core:domain`, `:core:ui`

Test and tooling scope:

- `:app` → `:baselineprofile` (baselineProfile), `:core:common` (testFixtures, testImplementation), `:core:domain` (testFixtures, testImplementation), `:core:ui` (testFixtures, testImplementation)
- `:baselineprofile` → `:app` (targetProjectPath)
- `:core:data` → `:core:domain` (testFixtures, testImplementation)
- `:feature:about` → `:core:common` (testFixtures, testImplementation), `:core:domain` (testFixtures, testImplementation), `:core:ui` (testFixtures, testImplementation)
- `:feature:calendar` → `:core:common` (testFixtures, testImplementation), `:core:domain` (testFixtures, testImplementation), `:core:ui` (testFixtures, testImplementation)
- `:feature:content` → `:core:common` (testFixtures, testImplementation), `:core:domain` (testFixtures, testImplementation), `:core:ui` (testFixtures, testImplementation)
- `:feature:home` → `:core:common` (testFixtures, testImplementation), `:core:domain` (testFixtures, testImplementation), `:core:ui` (testFixtures, testImplementation)
- `:feature:onboarding` → `:core:common` (testFixtures, testImplementation), `:core:domain` (testFixtures, testImplementation), `:core:ui` (testFixtures, testImplementation)
- `:feature:prayer` → `:core:common` (testFixtures, testImplementation), `:core:domain` (testFixtures, testImplementation), `:core:ui` (testFixtures, testImplementation)
- `:feature:quran` → `:core:common` (testFixtures, testImplementation), `:core:domain` (testFixtures, testImplementation), `:core:ui` (testFixtures, testImplementation)
- `:feature:search` → `:core:common` (testFixtures, testImplementation), `:core:domain` (testFixtures, testImplementation), `:core:ui` (testFixtures, testImplementation)
- `:feature:settings` → `:core:common` (testFixtures, testImplementation), `:core:domain` (testFixtures, testImplementation), `:core:ui` (testFixtures, testImplementation)
- `:feature:stats` → `:core:common` (testFixtures, testImplementation), `:core:domain` (testFixtures, testImplementation), `:core:ui` (testFixtures, testImplementation)
- `:feature:tools` → `:core:common` (testFixtures, testImplementation), `:core:domain` (testFixtures, testImplementation), `:core:ui` (testFixtures, testImplementation)
- `:feature:tracker` → `:core:common` (testFixtures, testImplementation), `:core:domain` (testFixtures, testImplementation), `:core:ui` (testFixtures, testImplementation)

## Health

Rule mirrored from `build-logic/convention/src/main/kotlin/com/arshadshah/nimaz/buildlogic/Conventions.kt` (`isForbiddenModuleDependency`): `:core:*` never depends on `:app` or `:feature:*`; `:feature:*` never depends on `:app`, another `:feature:*`, or `:core:data`, `:core:database`, `:core:datastore`, `:core:rail` — except the documented pairs in `DATA_LAYER_EXCEPTIONS`.

- **Violations (0):** none
- **Documented exceptions (1):** `:feature:settings` → `:core:data` (implementation)
- **Main-scope edges with no import evidence (0):** none
- **Modules missing a coverage floor (2):** `:app` (branchFloor), `:core:rail` (lineFloor, branchFloor)

An edge with no import evidence is not proof the edge is unneeded — a module can need one for Hilt aggregation or resources alone. It is the list to look at first.

## Entry points

| Kind | Class | Declared in | Source module |
|---|---|---|---|
| activity | `com.arshadshah.nimaz.MainActivity` | `:app` | `:app` |
| application | `com.arshadshah.nimaz.NimazApp` | `:app` | `:app` |
| glance-widget | `com.arshadshah.nimaz.widget.hijricalendar.HijriCalendarWidget` | `:feature:widget` | `:feature:widget` |
| glance-widget | `com.arshadshah.nimaz.widget.hijridate.HijriDateWidget` | `:feature:widget` | `:feature:widget` |
| glance-widget | `com.arshadshah.nimaz.widget.khatam.KhatamWidget` | `:feature:widget` | `:feature:widget` |
| glance-widget | `com.arshadshah.nimaz.widget.nextprayer.NextPrayerWidget` | `:feature:widget` | `:feature:widget` |
| glance-widget | `com.arshadshah.nimaz.widget.prayertimes.PrayerTimesWidget` | `:feature:widget` | `:feature:widget` |
| glance-widget | `com.arshadshah.nimaz.widget.prayertracker.PrayerTrackerWidget` | `:feature:widget` | `:feature:widget` |
| provider | `androidx.core.content.FileProvider` | `:app` | library |
| provider | `androidx.startup.InitializationProvider` | `:app` | library |
| receiver | `com.arshadshah.nimaz.core.util.BootReceiver` | `:app` | `:app` |
| receiver | `com.arshadshah.nimaz.widget.WidgetTickReceiver` | `:feature:widget` | `:feature:widget` |
| receiver | `com.arshadshah.nimaz.widget.hijricalendar.HijriCalendarWidgetReceiver` | `:feature:widget` | `:feature:widget` |
| receiver | `com.arshadshah.nimaz.widget.hijridate.HijriDateWidgetReceiver` | `:feature:widget` | `:feature:widget` |
| receiver | `com.arshadshah.nimaz.widget.khatam.KhatamWidgetReceiver` | `:feature:widget` | `:feature:widget` |
| receiver | `com.arshadshah.nimaz.widget.nextprayer.NextPrayerWidgetReceiver` | `:feature:widget` | `:feature:widget` |
| receiver | `com.arshadshah.nimaz.widget.prayertimes.PrayerTimesWidgetReceiver` | `:feature:widget` | `:feature:widget` |
| receiver | `com.arshadshah.nimaz.widget.prayertracker.PrayerTrackerWidgetReceiver` | `:feature:widget` | `:feature:widget` |
| service | `com.arshadshah.nimaz.data.announcement.NimazMessagingService` | `:app` | `:app` |
| service | `com.arshadshah.nimaz.data.audio.AdhanDownloadService` | `:app` | `:app` |
| service | `com.arshadshah.nimaz.data.audio.AdhanPlaybackService` | `:app` | `:app` |
| service | `com.arshadshah.nimaz.data.audio.QuranAudioService` | `:app` | `:app` |
| worker | `com.arshadshah.nimaz.data.audio.AdhanDownloadWorker` | `:app` | `:app` |
| worker | `com.arshadshah.nimaz.widget.hijricalendar.HijriCalendarWorker` | `:feature:widget` | `:feature:widget` |
| worker | `com.arshadshah.nimaz.widget.hijridate.HijriDateWorker` | `:feature:widget` | `:feature:widget` |
| worker | `com.arshadshah.nimaz.widget.khatam.KhatamWorker` | `:feature:widget` | `:feature:widget` |
| worker | `com.arshadshah.nimaz.widget.nextprayer.NextPrayerWorker` | `:feature:widget` | `:feature:widget` |
| worker | `com.arshadshah.nimaz.widget.prayertimes.PrayerTimesWorker` | `:feature:widget` | `:feature:widget` |
| worker | `com.arshadshah.nimaz.widget.prayertracker.PrayerTrackerWorker` | `:feature:widget` | `:feature:widget` |

## Navigation

97 `Route` declarations in `core/navigation/src/main/kotlin/com/arshadshah/nimaz/core/navigation/Routes.kt`; 97 `taggedComposable` registrations:

- `:feature:about` · `aboutGraph` — 7
- `:feature:calendar` · `calendarGraph` — 2
- `:feature:content` · `contentGraph` — 20
- `:feature:home` · `homeGraph` — 1
- `:feature:onboarding` · `onboardingGraph` — 1
- `:feature:prayer` · `prayerGraph` — 5
- `:feature:quran` · `quranGraph` — 19
- `:feature:search` · `searchGraph` — 4
- `:feature:settings` · `settingsGraph` — 21
- `:feature:stats` · `statsGraph` — 1
- `:feature:tools` · `toolsGraph` — 2
- `:feature:tracker` · `trackerGraph` — 14

## Storage

- Room `NimazDatabase` (`:core:database`) — version 25, 36 entities, 1 views
- Room `NimazUserDatabase` (`:core:database`) — version 3, 17 entities, 0 views
- DataStore `nimaz_announcements` (`:core:datastore`, `AnnouncementLocalDataSource.kt`)
- DataStore `nimaz_preferences` (`:core:datastore`, `PreferencesDataStore.kt`)

## Dependency injection

120 `@Binds`/`@Provides` bindings. Interface → implementation:

- `LibraryRepository` → `LibraryRepositoryImpl` (binds, `:app` `LicensesModule`)
- `AdhanDownloader` → `ServiceAdhanDownloader` (binds, `:app` `RepositoryModule`)
- `NextSurahPlaylistSource` → `QuranNextSurahPlaylistSource` (binds, `:app` `RepositoryModule`)
- `PrayerAlarmScheduler` → `PrayerNotificationScheduler` (binds, `:app` `RepositoryModule`)
- `PrayerNotificationTester` → `PrayerNotificationScheduler` (binds, `:app` `RepositoryModule`)
- `QuranPlayback` → `QuranAudioManager` (binds, `:app` `RepositoryModule`)
- `RecitationMediaSources` → `CachedRecitationMediaSources` (binds, `:app` `RepositoryModule`)
- `WidgetRefresher` → `WorkManagerWidgetRefresher` (binds, `:app` `RepositoryModule`)
- `AiRepository` → `AiRepositoryImpl` (binds, `:core:data` `DataBindingsModule`)
- `AnnouncementRepository` → `AnnouncementRepositoryImpl` (binds, `:core:data` `DataBindingsModule`)
- `AppLocale` → `AndroidAppLocale` (binds, `:core:data` `DataBindingsModule`)
- `AsmaUlHusnaRepository` → `AsmaUlHusnaRepositoryImpl` (binds, `:core:data` `DataBindingsModule`)
- `AsmaUnNabiRepository` → `AsmaUnNabiRepositoryImpl` (binds, `:core:data` `DataBindingsModule`)
- `CompassSensors` → `AndroidCompassSensors` (binds, `:core:data` `DataBindingsModule`)
- `DeviceLocationRepository` → `AndroidDeviceLocationRepository` (binds, `:core:data` `DataBindingsModule`)
- `DuaRepository` → `DuaRepositoryImpl` (binds, `:core:data` `DataBindingsModule`)
- `FastingRepository` → `FastingRepositoryImpl` (binds, `:core:data` `DataBindingsModule`)
- `HadithRepository` → `HadithRepositoryImpl` (binds, `:core:data` `DataBindingsModule`)
- `Haptics` → `AndroidHaptics` (binds, `:core:data` `DataBindingsModule`)
- `HelpRepository` → `HelpRepositoryImpl` (binds, `:core:data` `DataBindingsModule`)
- `IslamicEventRepository` → `IslamicEventRepositoryImpl` (binds, `:core:data` `DataBindingsModule`)
- `KhatamRepository` → `KhatamRepositoryImpl` (binds, `:core:data` `DataBindingsModule`)
- `PermissionChecker` → `AndroidPermissionChecker` (binds, `:core:data` `DataBindingsModule`)
- `PowerSettings` → `AndroidPowerSettings` (binds, `:core:data` `DataBindingsModule`)
- `PrayerRepository` → `PrayerRepositoryImpl` (binds, `:core:data` `DataBindingsModule`)
- `ProphetRepository` → `ProphetRepositoryImpl` (binds, `:core:data` `DataBindingsModule`)
- `QaidaRepository` → `QaidaRepositoryImpl` (binds, `:core:data` `DataBindingsModule`)
- `QuranReadingRepository` → `QuranReadingRepositoryImpl` (binds, `:core:data` `DataBindingsModule`)
- `QuranRepository` → `QuranRepositoryImpl` (binds, `:core:data` `DataBindingsModule`)
- `StatisticsRepository` → `StatisticsRepositoryImpl` (binds, `:core:data` `DataBindingsModule`)
- `StringProvider` → `AndroidStringProvider` (binds, `:core:data` `DataBindingsModule`)
- `TafseerRepository` → `TafseerRepositoryImpl` (binds, `:core:data` `DataBindingsModule`)
- `TasbihRepository` → `TasbihRepositoryImpl` (binds, `:core:data` `DataBindingsModule`)
- `UserDataRepository` → `UserDataRepositoryImpl` (binds, `:core:data` `DataBindingsModule`)
- `ZakatRepository` → `ZakatRepositoryImpl` (binds, `:core:data` `DataBindingsModule`)
- `CounterFeedback` → `AndroidCounterFeedback` (binds, `:core:data` `MonitoringModule`)
- `Telemetry` → `FirebaseTelemetry` (binds, `:core:data` `MonitoringModule`)
- `ContentArtifactStore` → `SharedPreferencesContentArtifactStore` (provides, `:core:database` `DatabaseModule`)
- `AiSettings` → `PreferencesDataStore` (binds, `:core:datastore` `SettingsBindingsModule`)
- `AppChromeSettings` → `PreferencesDataStore` (binds, `:core:datastore` `SettingsBindingsModule`)
- `AppSettings` → `PreferencesDataStore` (binds, `:core:datastore` `SettingsBindingsModule`)
- `DuaDisplaySettings` → `PreferencesDataStore` (binds, `:core:datastore` `SettingsBindingsModule`)
- `HadithDisplaySettings` → `PreferencesDataStore` (binds, `:core:datastore` `SettingsBindingsModule`)
- `HijriSettings` → `PreferencesDataStore` (binds, `:core:datastore` `SettingsBindingsModule`)
- `KhatamReminderSettings` → `PreferencesDataStore` (binds, `:core:datastore` `SettingsBindingsModule`)
- `LocationPickerSettings` → `PreferencesDataStore` (binds, `:core:datastore` `SettingsBindingsModule`)
- `LocationSettings` → `PreferencesDataStore` (binds, `:core:datastore` `SettingsBindingsModule`)
- `MoreSettings` → `PreferencesDataStore` (binds, `:core:datastore` `SettingsBindingsModule`)
- `QuranPreferences` → `PreferencesDataStore` (binds, `:core:datastore` `SettingsBindingsModule`)
- `SearchSettings` → `PreferencesDataStore` (binds, `:core:datastore` `SettingsBindingsModule`)
- `SettingsRepository` → `PreferencesDataStore` (binds, `:core:datastore` `SettingsBindingsModule`)
- `TasbihSettings` → `PreferencesDataStore` (binds, `:core:datastore` `SettingsBindingsModule`)
- `ZakatSettings` → `PreferencesDataStore` (binds, `:core:datastore` `SettingsBindingsModule`)
- `TodayProvider` → `SystemTodayProvider` (binds, `:core:domain` `TimeBindingsModule`)
- `PrayerAudioPlayback` → `PrayerAudioManager` (binds, `:feature:content` `ContentAudioModule`)
- `QaidaJourneyRepository` → `QaidaJourneyStore` (binds, `:feature:content` `ContentAudioModule`)
- `QaidaLessonAudioRepository` → `QaidaLessonAudioStore` (binds, `:feature:content` `ContentAudioModule`)
- `QaidaPlayback` → `QaidaAudioManager` (binds, `:feature:content` `ContentAudioModule`)

Use-case bundles and what each is built from:

- `AnnouncementUseCases` ← `AnnouncementRepository` — `AnnouncementModule.provideAnnouncementUseCases`
- `AsmaUlHusnaUseCases` ← `AsmaUlHusnaRepository` — `UseCaseModule.provideAsmaUlHusnaUseCases`
- `AsmaUnNabiUseCases` ← `AsmaUnNabiRepository` — `UseCaseModule.provideAsmaUnNabiUseCases`
- `DuaUseCases` ← `DuaRepository` — `UseCaseModule.provideDuaUseCases`
- `FastingUseCases` ← `FastingRepository` — `UseCaseModule.provideFastingUseCases`
- `HadithUseCases` ← `HadithRepository` — `UseCaseModule.provideHadithUseCases`
- `HelpUseCases` ← `HelpRepository` — `UseCaseModule.provideHelpUseCases`
- `IslamicEventUseCases` ← `IslamicEventRepository` — `UseCaseModule.provideIslamicEventUseCases`
- `KhatamUseCases` ← `KhatamRepository` — `UseCaseModule.provideKhatamUseCases`
- `MoreUseCases` ← `PrayerRepository`, `FastingRepository`, `NextWorshipResolver`, `KhatamRepository`, `QaidaRepository`, `ZakatRepository`, `ZakatSettings`, `SettingsRepository` — `MoreModule.provideMoreUseCases`
- `PrayerUseCases` ← `PrayerRepository` — `UseCaseModule.providePrayerUseCases`
- `ProphetUseCases` ← `ProphetRepository` — `UseCaseModule.provideProphetUseCases`
- `QaidaUseCases` ← `QaidaRepository` — `UseCaseModule.provideQaidaUseCases`
- `QuranReadingUseCases` ← `QuranReadingRepository` — `UseCaseModule.provideQuranReadingUseCases`
- `QuranUseCases` ← `QuranRepository` — `UseCaseModule.provideQuranUseCases`
- `StatisticsUseCases` ← `StatisticsRepository`, `ZakatRepository`, `ZakatSettings` — `UseCaseModule.provideStatisticsUseCases`
- `TafseerUseCases` ← `TafseerRepository`, `QuranRepository` — `UseCaseModule.provideTafseerUseCases`
- `TasbihUseCases` ← `TasbihRepository` — `UseCaseModule.provideTasbihUseCases`
- `ZakatUseCases` ← `ZakatRepository` — `UseCaseModule.provideZakatUseCases`
- `CalendarUseCases` ← nothing — `UseCaseModule.provideCalendarUseCases`
- `KhatamReminderUseCases` ← `KhatamReminderSettings`, `RescheduleNotificationsUseCase` — `@Inject constructor`
- `LicensesUseCases` ← `LibraryRepository` — `LicensesModule.provideLicensesUseCases`

## Data flows

Per `@HiltViewModel`: the screens that name it, then its constructor dependencies down to storage. `[kind · module]` after each node; a node already expanded above is marked `↑`.

### `:app`

- **`MainViewModel`** — screens: none name it
  - `AppChromeSettings` [port · :core:domain]
    - `PreferencesDataStore` [datastore · :core:datastore]
  - `AppSettings` [port · :core:domain]
    - `PreferencesDataStore` [datastore · :core:datastore] ↑

### `:feature:about`

- **`HelpGuideViewModel`** — screens: `HelpGuideScreen`
  - `AppSettings` [port · :core:domain]
    - `PreferencesDataStore` [datastore · :core:datastore]
  - `HelpUseCases` [usecase · :core:domain]
    - `HelpRepository` [port · :core:domain]
      - `HelpRepositoryImpl` [impl · :core:data]
        - `HelpDao` [room · :core:database]
- **`HelpTopicViewModel`** — screens: `HelpTopicDetailScreen`
  - `AppSettings` [port · :core:domain]
    - `PreferencesDataStore` [datastore · :core:datastore]
  - `HelpUseCases` [usecase · :core:domain]
    - `HelpRepository` [port · :core:domain]
      - `HelpRepositoryImpl` [impl · :core:data]
        - `HelpDao` [room · :core:database]
- **`HelpViewModel`** — screens: `HelpScreen`
  - `AppSettings` [port · :core:domain]
    - `PreferencesDataStore` [datastore · :core:datastore]
  - `HelpUseCases` [usecase · :core:domain]
    - `HelpRepository` [port · :core:domain]
      - `HelpRepositoryImpl` [impl · :core:data]
        - `HelpDao` [room · :core:database]
- **`LicenseDetailViewModel`** — screens: `LicenseDetailScreen`
  - `LicensesUseCases` [usecase · :core:domain]
    - `LibraryRepository` [port · :core:domain]
      - `LibraryRepositoryImpl` [impl · :app]
- **`LicensesViewModel`** — screens: `LicensesScreen`
  - `LicensesUseCases` [usecase · :core:domain]
    - `LibraryRepository` [port · :core:domain]
      - `LibraryRepositoryImpl` [impl · :app]
- **`MoreViewModel`** — screens: `MoreMenuScreen`
  - `MoreSettings` [port · :core:domain]
    - `PreferencesDataStore` [datastore · :core:datastore]
  - `MoreUseCases` [usecase · :core:domain]
    - `FastingRepository` [port · :core:domain]
      - `FastingRepositoryImpl` [impl · :core:data]
        - `FastingDao` [room · :core:database]
    - `KhatamRepository` [port · :core:domain]
      - `KhatamRepositoryImpl` [impl · :core:data]
        - `KhatamDao` [room · :core:database]
        - `QuranDao` [room · :core:database]
    - `NextWorshipResolver` [engine · :core:domain]
      - `PrayerRepository` [port · :core:domain]
        - `PrayerRepositoryImpl` [impl · :core:data]
          - `LocationDao` [room · :core:database]
          - `PrayerDao` [room · :core:database]
          - `PrayerTimeCalculator` [engine · :core:domain]
          - `SettingsRepository` [port · :core:domain]
            - `PreferencesDataStore` [datastore · :core:datastore] ↑
          - `TodayProvider` [port · :core:domain]
            - `SystemTodayProvider` [impl · :core:domain]
      - `SettingsRepository` [port · :core:domain] ↑
    - `PrayerRepository` [port · :core:domain] ↑
    - `QaidaRepository` [port · :core:domain]
      - `QaidaRepositoryImpl` [impl · :core:data]
        - `ProgressDao` [room · :core:database]
        - `QaidaDao` [room · :core:database]
    - `SettingsRepository` [port · :core:domain] ↑
    - `ZakatRepository` [port · :core:domain]
      - `ZakatRepositoryImpl` [impl · :core:data]
        - `ZakatDao` [room · :core:database]
    - `ZakatSettings` [port · :core:domain]
      - `PreferencesDataStore` [datastore · :core:datastore] ↑
  - `TodayProvider` [port · :core:domain] ↑

### `:feature:calendar`

- **`CalendarViewModel`** — screens: `IslamicCalendarScreen`
  - `CalendarUseCases` [usecase · :core:domain]
  - `HijriSettings` [port · :core:domain]
    - `PreferencesDataStore` [datastore · :core:datastore]
  - `IslamicEventUseCases` [usecase · :core:domain]
    - `IslamicEventRepository` [port · :core:domain]
      - `IslamicEventRepositoryImpl` [impl · :core:data]
        - `IslamicEventDao` [room · :core:database]
  - `TodayProvider` [port · :core:domain]
    - `SystemTodayProvider` [impl · :core:domain]

### `:feature:content`

- **`AsmaUlHusnaViewModel`** — screens: `AsmaUlHusnaDetailScreen`, `FavouritesScreen`, `NamesScreen`
  - `AsmaUlHusnaUseCases` [usecase · :core:domain]
    - `AsmaUlHusnaRepository` [port · :core:domain]
      - `AsmaUlHusnaRepositoryImpl` [impl · :core:data]
        - `AsmaUlHusnaDao` [room · :core:database]
        - `BookmarkDao` [room · :core:database]
- **`AsmaUnNabiViewModel`** — screens: `AsmaUnNabiDetailScreen`, `FavouritesScreen`, `NamesScreen`
  - `AsmaUnNabiUseCases` [usecase · :core:domain]
    - `AsmaUnNabiRepository` [port · :core:domain]
      - `AsmaUnNabiRepositoryImpl` [impl · :core:data]
        - `AsmaUnNabiDao` [room · :core:database]
        - `BookmarkDao` [room · :core:database]
- **`DuaCollectionViewModel`** — screens: `DuasCollectionScreen`
  - `DuaDisplaySettings` [port · :core:domain]
    - `PreferencesDataStore` [datastore · :core:datastore]
  - `DuaUseCases` [usecase · :core:domain]
    - `DuaRepository` [port · :core:domain]
      - `DuaRepositoryImpl` [impl · :core:data]
        - `BookmarkDao` [room · :core:database]
        - `ContentSearchIndex` [engine · :core:database]
          - `SearchIndexDao` [room · :core:database]
        - `DuaDao` [room · :core:database]
        - `ProgressDao` [room · :core:database]
- **`DuaListViewModel`** — screens: `DuaCategoryScreen`, `DuaOccasionScreen`
  - `DuaUseCases` [usecase · :core:domain]
    - `DuaRepository` [port · :core:domain]
      - `DuaRepositoryImpl` [impl · :core:data]
        - `BookmarkDao` [room · :core:database]
        - `ContentSearchIndex` [engine · :core:database]
          - `SearchIndexDao` [room · :core:database]
        - `DuaDao` [room · :core:database]
        - `ProgressDao` [room · :core:database]
- **`DuaReaderViewModel`** — screens: `DuaReaderScreen`
  - `DuaDisplaySettings` [port · :core:domain]
    - `PreferencesDataStore` [datastore · :core:datastore]
  - `DuaUseCases` [usecase · :core:domain]
    - `DuaRepository` [port · :core:domain]
      - `DuaRepositoryImpl` [impl · :core:data]
        - `BookmarkDao` [room · :core:database]
        - `ContentSearchIndex` [engine · :core:database]
          - `SearchIndexDao` [room · :core:database]
        - `DuaDao` [room · :core:database]
        - `ProgressDao` [room · :core:database]
  - `TasbihUseCases` [usecase · :core:domain]
    - `TasbihRepository` [port · :core:domain]
      - `TasbihRepositoryImpl` [impl · :core:data]
        - `CustomPresetDao` [room · :core:database]
        - `TasbihDao` [room · :core:database]
        - `TasbihSessionDao` [room · :core:database]
- **`HadithChaptersViewModel`** — screens: `HadithChaptersScreen`
  - `HadithUseCases` [usecase · :core:domain]
    - `HadithRepository` [port · :core:domain]
      - `HadithRepositoryImpl` [impl · :core:data]
        - `BookmarkDao` [room · :core:database]
        - `ContentSearchIndex` [engine · :core:database]
          - `SearchIndexDao` [room · :core:database]
        - `HadithDao` [room · :core:database]
- **`HadithCollectionViewModel`** — screens: `HadithCollectionScreen`
  - `HadithUseCases` [usecase · :core:domain]
    - `HadithRepository` [port · :core:domain]
      - `HadithRepositoryImpl` [impl · :core:data]
        - `BookmarkDao` [room · :core:database]
        - `ContentSearchIndex` [engine · :core:database]
          - `SearchIndexDao` [room · :core:database]
        - `HadithDao` [room · :core:database]
- **`HadithReaderViewModel`** — screens: `HadithReaderScreen`
  - `HadithDisplaySettings` [port · :core:domain]
    - `PreferencesDataStore` [datastore · :core:datastore]
  - `HadithUseCases` [usecase · :core:domain]
    - `HadithRepository` [port · :core:domain]
      - `HadithRepositoryImpl` [impl · :core:data]
        - `BookmarkDao` [room · :core:database]
        - `ContentSearchIndex` [engine · :core:database]
          - `SearchIndexDao` [room · :core:database]
        - `HadithDao` [room · :core:database]
- **`LearnPrayViewModel`** — screens: `LearnToPrayScreen`
  - `PrayerAudioPlayback` [port · :core:domain]
    - `PrayerAudioManager` [impl · :feature:content]
- **`ProphetViewModel`** — screens: `FavouritesScreen`, `NamesScreen`, `ProphetDetailScreen`
  - `ProphetUseCases` [usecase · :core:domain]
    - `ProphetRepository` [port · :core:domain]
      - `ProphetRepositoryImpl` [impl · :core:data]
        - `BookmarkDao` [room · :core:database]
        - `ProphetDao` [room · :core:database]
- **`QaidaReaderViewModel`** — screens: `QaidaHomeScreen`, `QaidaLettersScreen`, `QaidaReaderScreen`, `QaidaSettingsSheet`
  - `QaidaJourneyRepository` [port · :core:domain]
    - `QaidaJourneyStore` [impl · :feature:content]
  - `QaidaLessonAudioRepository` [port · :core:domain]
    - `QaidaLessonAudioStore` [network · :feature:content]
  - `QaidaPlayback` [port · :core:domain]
    - `QaidaAudioManager` [impl · :feature:content]
      - `QaidaLessonAudioStore` [network · :feature:content] ↑
  - `QaidaUseCases` [usecase · :core:domain]
    - `QaidaRepository` [port · :core:domain]
      - `QaidaRepositoryImpl` [impl · :core:data]
        - `ProgressDao` [room · :core:database]
        - `QaidaDao` [room · :core:database]

### `:feature:home`

- **`HomeViewModel`** — screens: `HomeScreen`
  - `AnnouncementUseCases` [usecase · :core:domain]
    - `AnnouncementRepository` [port · :core:domain]
      - `AnnouncementRepositoryImpl` [impl · :core:data]
        - `AnnouncementLocalDataSource` [datastore · :core:datastore]
  - `DuaUseCases` [usecase · :core:domain]
    - `DuaRepository` [port · :core:domain]
      - `DuaRepositoryImpl` [impl · :core:data]
        - `BookmarkDao` [room · :core:database]
        - `ContentSearchIndex` [engine · :core:database]
          - `SearchIndexDao` [room · :core:database]
        - `DuaDao` [room · :core:database]
        - `ProgressDao` [room · :core:database]
  - `FastingUseCases` [usecase · :core:domain]
    - `FastingRepository` [port · :core:domain]
      - `FastingRepositoryImpl` [impl · :core:data]
        - `FastingDao` [room · :core:database]
  - `HadithUseCases` [usecase · :core:domain]
    - `HadithRepository` [port · :core:domain]
      - `HadithRepositoryImpl` [impl · :core:data]
        - `BookmarkDao` [room · :core:database] ↑
        - `ContentSearchIndex` [engine · :core:database] ↑
        - `HadithDao` [room · :core:database]
  - `HijriSettings` [port · :core:domain]
    - `PreferencesDataStore` [datastore · :core:datastore]
  - `NextWorshipResolver` [engine · :core:domain]
    - `PrayerRepository` [port · :core:domain]
      - `PrayerRepositoryImpl` [impl · :core:data]
        - `LocationDao` [room · :core:database]
        - `PrayerDao` [room · :core:database]
        - `PrayerTimeCalculator` [engine · :core:domain]
        - `SettingsRepository` [port · :core:domain]
          - `PreferencesDataStore` [datastore · :core:datastore] ↑
        - `TodayProvider` [port · :core:domain]
          - `SystemTodayProvider` [impl · :core:domain]
    - `SettingsRepository` [port · :core:domain] ↑
  - `ObserveEventCardsUseCase` [usecase · :core:domain]
  - `PermissionChecker` [port · :core:domain]
    - `AndroidPermissionChecker` [impl · :core:data]
  - `PowerSettings` [port · :core:domain]
    - `AndroidPowerSettings` [impl · :core:data]
  - `PrayerUseCases` [usecase · :core:domain]
    - `PrayerRepository` [port · :core:domain] ↑
  - `TodayProvider` [port · :core:domain] ↑

### `:feature:onboarding`

- **`OnboardingViewModel`** — screens: `OnboardingScreen`
  - `AppSettings` [port · :core:domain]
    - `PreferencesDataStore` [datastore · :core:datastore]
  - `ChangeLocationUseCase` [usecase · :core:domain]
    - `LocationSettings` [port · :core:domain]
      - `PreferencesDataStore` [datastore · :core:datastore] ↑
    - `RescheduleNotificationsUseCase` [usecase · :core:domain]
      - `PrayerAlarmScheduler` [port · :core:domain]
        - `PrayerNotificationScheduler` [impl · :app]
          - `PrayerRepository` [port · :core:domain]
            - `PrayerRepositoryImpl` [impl · :core:data]
              - `LocationDao` [room · :core:database]
              - `PrayerDao` [room · :core:database]
              - `PrayerTimeCalculator` [engine · :core:domain]
              - `SettingsRepository` [port · :core:domain]
                - `PreferencesDataStore` [datastore · :core:datastore] ↑
              - `TodayProvider` [port · :core:domain]
                - `SystemTodayProvider` [impl · :core:domain]
          - `SettingsRepository` [port · :core:domain] ↑
      - `PrayerRepository` [port · :core:domain] ↑
      - `SettingsRepository` [port · :core:domain] ↑
  - `DeviceLocationRepository` [port · :core:domain]
    - `AndroidDeviceLocationRepository` [impl · :core:data]
  - `PermissionChecker` [port · :core:domain]
    - `AndroidPermissionChecker` [impl · :core:data]
  - `PowerSettings` [port · :core:domain]
    - `AndroidPowerSettings` [impl · :core:data]

### `:feature:prayer`

- **`MonthlyPrayerTimesViewModel`** — screens: `MonthlyPrayerTimesScreen`
  - `HijriSettings` [port · :core:domain]
    - `PreferencesDataStore` [datastore · :core:datastore]
  - `PrayerUseCases` [usecase · :core:domain]
    - `PrayerRepository` [port · :core:domain]
      - `PrayerRepositoryImpl` [impl · :core:data]
        - `LocationDao` [room · :core:database]
        - `PrayerDao` [room · :core:database]
        - `PrayerTimeCalculator` [engine · :core:domain]
        - `SettingsRepository` [port · :core:domain]
          - `PreferencesDataStore` [datastore · :core:datastore] ↑
        - `TodayProvider` [port · :core:domain]
          - `SystemTodayProvider` [impl · :core:domain]
  - `TodayProvider` [port · :core:domain] ↑
- **`NightWorshipViewModel`** — screens: `NightWorshipScreen`
  - `PrayerUseCases` [usecase · :core:domain]
    - `PrayerRepository` [port · :core:domain]
      - `PrayerRepositoryImpl` [impl · :core:data]
        - `LocationDao` [room · :core:database]
        - `PrayerDao` [room · :core:database]
        - `PrayerTimeCalculator` [engine · :core:domain]
        - `SettingsRepository` [port · :core:domain]
          - `PreferencesDataStore` [datastore · :core:datastore]
        - `TodayProvider` [port · :core:domain]
          - `SystemTodayProvider` [impl · :core:domain]
  - `TodayProvider` [port · :core:domain] ↑
- **`PrayerTimesViewModel`** — screens: `PrayerTimesScreen`
  - `PrayerUseCases` [usecase · :core:domain]
    - `PrayerRepository` [port · :core:domain]
      - `PrayerRepositoryImpl` [impl · :core:data]
        - `LocationDao` [room · :core:database]
        - `PrayerDao` [room · :core:database]
        - `PrayerTimeCalculator` [engine · :core:domain]
        - `SettingsRepository` [port · :core:domain]
          - `PreferencesDataStore` [datastore · :core:datastore]
        - `TodayProvider` [port · :core:domain]
          - `SystemTodayProvider` [impl · :core:domain]
  - `TodayProvider` [port · :core:domain] ↑
- **`QiblaViewModel`** — screens: `QiblaScreen`
  - `CompassSensors` [port · :core:domain]
    - `AndroidCompassSensors` [impl · :core:data]
  - `Haptics` [port · :core:domain]
    - `AndroidHaptics` [impl · :core:data]
  - `LocationSettings` [port · :core:domain]
    - `PreferencesDataStore` [datastore · :core:datastore]

### `:feature:quran`

- **`BookmarksViewModel`** — screens: `SavedScreen`
  - `DuaUseCases` [usecase · :core:domain]
    - `DuaRepository` [port · :core:domain]
      - `DuaRepositoryImpl` [impl · :core:data]
        - `BookmarkDao` [room · :core:database]
        - `ContentSearchIndex` [engine · :core:database]
          - `SearchIndexDao` [room · :core:database]
        - `DuaDao` [room · :core:database]
        - `ProgressDao` [room · :core:database]
  - `HadithUseCases` [usecase · :core:domain]
    - `HadithRepository` [port · :core:domain]
      - `HadithRepositoryImpl` [impl · :core:data]
        - `BookmarkDao` [room · :core:database] ↑
        - `ContentSearchIndex` [engine · :core:database] ↑
        - `HadithDao` [room · :core:database]
  - `QuranUseCases` [usecase · :core:domain]
    - `QuranRepository` [port · :core:domain]
      - `QuranRepositoryImpl` [impl · :core:data]
        - `BookmarkDao` [room · :core:database] ↑
        - `ContentSearchIndex` [engine · :core:database] ↑
        - `QuranDao` [room · :core:database]
        - `ReadingProgressDao` [room · :core:database]
- **`KhatamViewModel`** — screens: `KhatamDetailScreen`, `KhatamFormScreen`, `KhatamListScreen`, `KhatamReadingDayEffect`
  - `GetTodaysPortion` [engine · :core:domain]
  - `KhatamReminderUseCases` [usecase · :core:domain]
    - `KhatamReminderSettings` [port · :core:domain]
      - `PreferencesDataStore` [datastore · :core:datastore]
    - `RescheduleNotificationsUseCase` [usecase · :core:domain]
      - `PrayerAlarmScheduler` [port · :core:domain]
        - `PrayerNotificationScheduler` [impl · :app]
          - `PrayerRepository` [port · :core:domain]
            - `PrayerRepositoryImpl` [impl · :core:data]
              - `LocationDao` [room · :core:database]
              - `PrayerDao` [room · :core:database]
              - `PrayerTimeCalculator` [engine · :core:domain]
              - `SettingsRepository` [port · :core:domain]
                - `PreferencesDataStore` [datastore · :core:datastore] ↑
              - `TodayProvider` [port · :core:domain]
                - `SystemTodayProvider` [impl · :core:domain]
          - `SettingsRepository` [port · :core:domain] ↑
      - `PrayerRepository` [port · :core:domain] ↑
      - `SettingsRepository` [port · :core:domain] ↑
  - `KhatamUseCases` [usecase · :core:domain]
    - `KhatamRepository` [port · :core:domain]
      - `KhatamRepositoryImpl` [impl · :core:data]
        - `KhatamDao` [room · :core:database]
        - `QuranDao` [room · :core:database]
  - `QuranUseCases` [usecase · :core:domain]
    - `QuranRepository` [port · :core:domain]
      - `QuranRepositoryImpl` [impl · :core:data]
        - `BookmarkDao` [room · :core:database]
        - `ContentSearchIndex` [engine · :core:database]
          - `SearchIndexDao` [room · :core:database]
        - `QuranDao` [room · :core:database] ↑
        - `ReadingProgressDao` [room · :core:database]
- **`QuranBrowseViewModel`** — screens: `QuranBrowseScreen`
  - `QuranPreferences` [port · :core:domain]
    - `PreferencesDataStore` [datastore · :core:datastore]
  - `QuranUseCases` [usecase · :core:domain]
    - `QuranRepository` [port · :core:domain]
      - `QuranRepositoryImpl` [impl · :core:data]
        - `BookmarkDao` [room · :core:database]
        - `ContentSearchIndex` [engine · :core:database]
          - `SearchIndexDao` [room · :core:database]
        - `QuranDao` [room · :core:database]
        - `ReadingProgressDao` [room · :core:database]
- **`QuranHomeViewModel`** — screens: `QuranHomeScreen`
  - `KhatamUseCases` [usecase · :core:domain]
    - `KhatamRepository` [port · :core:domain]
      - `KhatamRepositoryImpl` [impl · :core:data]
        - `KhatamDao` [room · :core:database]
        - `QuranDao` [room · :core:database]
  - `QuranPreferences` [port · :core:domain]
    - `PreferencesDataStore` [datastore · :core:datastore]
  - `QuranUseCases` [usecase · :core:domain]
    - `QuranRepository` [port · :core:domain]
      - `QuranRepositoryImpl` [impl · :core:data]
        - `BookmarkDao` [room · :core:database]
        - `ContentSearchIndex` [engine · :core:database]
          - `SearchIndexDao` [room · :core:database]
        - `QuranDao` [room · :core:database] ↑
        - `ReadingProgressDao` [room · :core:database]
  - `TodayProvider` [port · :core:domain]
    - `SystemTodayProvider` [impl · :core:domain]
- **`QuranReaderViewModel`** — screens: `QuranReaderScreen`
  - `KhatamUseCases` [usecase · :core:domain]
    - `KhatamRepository` [port · :core:domain]
      - `KhatamRepositoryImpl` [impl · :core:data]
        - `KhatamDao` [room · :core:database]
        - `QuranDao` [room · :core:database]
  - `QuranPlayback` [port · :core:domain]
    - `QuranAudioManager` [impl · :app]
      - `NextSurahPlaylistSource` [port · :app]
        - `QuranNextSurahPlaylistSource` [impl · :app]
          - `QuranRepository` [port · :core:domain]
            - `QuranRepositoryImpl` [impl · :core:data]
              - `BookmarkDao` [room · :core:database]
              - `ContentSearchIndex` [engine · :core:database]
                - `SearchIndexDao` [room · :core:database]
              - `QuranDao` [room · :core:database] ↑
              - `ReadingProgressDao` [room · :core:database]
      - `RecitationMediaSources` [port · :app]
        - `CachedRecitationMediaSources` [impl · :app]
  - `QuranPreferences` [port · :core:domain]
    - `PreferencesDataStore` [datastore · :core:datastore]
  - `QuranReadingUseCases` [usecase · :core:domain]
    - `QuranReadingRepository` [port · :core:domain]
      - `QuranReadingRepositoryImpl` [impl · :core:data]
        - `QuranReadingDao` [room · :core:database]
  - `QuranUseCases` [usecase · :core:domain]
    - `QuranRepository` [port · :core:domain] ↑
- **`QuranRecitationViewModel`** — screens: `BrowseRecitationPlayer`, `QuranBrowseScreen`
  - `QuranPlayback` [port · :core:domain]
    - `QuranAudioManager` [impl · :app]
      - `NextSurahPlaylistSource` [port · :app]
        - `QuranNextSurahPlaylistSource` [impl · :app]
          - `QuranRepository` [port · :core:domain]
            - `QuranRepositoryImpl` [impl · :core:data]
              - `BookmarkDao` [room · :core:database]
              - `ContentSearchIndex` [engine · :core:database]
                - `SearchIndexDao` [room · :core:database]
              - `QuranDao` [room · :core:database]
              - `ReadingProgressDao` [room · :core:database]
      - `RecitationMediaSources` [port · :app]
        - `CachedRecitationMediaSources` [impl · :app]
- **`QuranTopicsViewModel`** — screens: `QuranTopicDetailScreen`, `QuranTopicsScreen`, `SurahSubjectsScreen`
  - `QuranPreferences` [port · :core:domain]
    - `PreferencesDataStore` [datastore · :core:datastore]
  - `QuranUseCases` [usecase · :core:domain]
    - `QuranRepository` [port · :core:domain]
      - `QuranRepositoryImpl` [impl · :core:data]
        - `BookmarkDao` [room · :core:database]
        - `ContentSearchIndex` [engine · :core:database]
          - `SearchIndexDao` [room · :core:database]
        - `QuranDao` [room · :core:database]
        - `ReadingProgressDao` [room · :core:database]
- **`SurahInfoViewModel`** — screens: `SurahInfoSheetHost`
  - `QuranPlayback` [port · :core:domain]
    - `QuranAudioManager` [impl · :app]
      - `NextSurahPlaylistSource` [port · :app]
        - `QuranNextSurahPlaylistSource` [impl · :app]
          - `QuranRepository` [port · :core:domain]
            - `QuranRepositoryImpl` [impl · :core:data]
              - `BookmarkDao` [room · :core:database]
              - `ContentSearchIndex` [engine · :core:database]
                - `SearchIndexDao` [room · :core:database]
              - `QuranDao` [room · :core:database]
              - `ReadingProgressDao` [room · :core:database]
      - `RecitationMediaSources` [port · :app]
        - `CachedRecitationMediaSources` [impl · :app]
  - `QuranPreferences` [port · :core:domain]
    - `PreferencesDataStore` [datastore · :core:datastore]
  - `QuranUseCases` [usecase · :core:domain]
    - `QuranRepository` [port · :core:domain] ↑
- **`SurahThematicViewModel`** — screens: `SurahBackgroundScreen`, `SurahInfoSheetHost`, `SurahPassagesScreen`
  - `QuranPreferences` [port · :core:domain]
    - `PreferencesDataStore` [datastore · :core:datastore]
  - `QuranUseCases` [usecase · :core:domain]
    - `QuranRepository` [port · :core:domain]
      - `QuranRepositoryImpl` [impl · :core:data]
        - `BookmarkDao` [room · :core:database]
        - `ContentSearchIndex` [engine · :core:database]
          - `SearchIndexDao` [room · :core:database]
        - `QuranDao` [room · :core:database]
        - `ReadingProgressDao` [room · :core:database]
- **`TafseerChaptersViewModel`** — screens: `TafseerChaptersScreen`, `TafseerNotes`
  - `QuranUseCases` [usecase · :core:domain]
    - `QuranRepository` [port · :core:domain]
      - `QuranRepositoryImpl` [impl · :core:data]
        - `BookmarkDao` [room · :core:database]
        - `ContentSearchIndex` [engine · :core:database]
          - `SearchIndexDao` [room · :core:database]
        - `QuranDao` [room · :core:database]
        - `ReadingProgressDao` [room · :core:database]
  - `TafseerNoteActions` [engine · :core:domain]
    - `TafseerRepository` [port · :core:domain]
      - `TafseerRepositoryImpl` [impl · :core:data]
        - `QuranDao` [room · :core:database] ↑
        - `TafseerDao` [room · :core:database]
        - `TafseerUserDao` [room · :core:database]
  - `TafseerUseCases` [usecase · :core:domain]
    - `QuranRepository` [port · :core:domain] ↑
    - `TafseerRepository` [port · :core:domain] ↑
- **`TafseerViewModel`** — screens: `TafseerScreen`
  - `QuranPreferences` [port · :core:domain]
    - `PreferencesDataStore` [datastore · :core:datastore]
  - `QuranUseCases` [usecase · :core:domain]
    - `QuranRepository` [port · :core:domain]
      - `QuranRepositoryImpl` [impl · :core:data]
        - `BookmarkDao` [room · :core:database]
        - `ContentSearchIndex` [engine · :core:database]
          - `SearchIndexDao` [room · :core:database]
        - `QuranDao` [room · :core:database]
        - `ReadingProgressDao` [room · :core:database]
  - `TafseerUseCases` [usecase · :core:domain]
    - `QuranRepository` [port · :core:domain] ↑
    - `TafseerRepository` [port · :core:domain]
      - `TafseerRepositoryImpl` [impl · :core:data]
        - `QuranDao` [room · :core:database] ↑
        - `TafseerDao` [room · :core:database]
        - `TafseerUserDao` [room · :core:database]

### `:feature:search`

- **`AskViewModel`** — screens: `SearchScreen`
  - `AiSettings` [port · :core:domain]
    - `PreferencesDataStore` [datastore · :core:datastore]
  - `AskWithProofUseCase` [usecase · :core:domain]
    - `AiRepository` [port · :core:domain]
      - `AiRepositoryImpl` [impl · :core:data]
        - `AiApiClient` [network · :core:data]
        - `IntegrityTokenProvider` [network · :core:data]
    - `HadithUseCases` [usecase · :core:domain]
      - `HadithRepository` [port · :core:domain]
        - `HadithRepositoryImpl` [impl · :core:data]
          - `BookmarkDao` [room · :core:database]
          - `ContentSearchIndex` [engine · :core:database]
            - `SearchIndexDao` [room · :core:database]
          - `HadithDao` [room · :core:database]
    - `QuranUseCases` [usecase · :core:domain]
      - `QuranRepository` [port · :core:domain]
        - `QuranRepositoryImpl` [impl · :core:data]
          - `BookmarkDao` [room · :core:database] ↑
          - `ContentSearchIndex` [engine · :core:database] ↑
          - `QuranDao` [room · :core:database]
          - `ReadingProgressDao` [room · :core:database]
    - `SettingsRepository` [port · :core:domain]
      - `PreferencesDataStore` [datastore · :core:datastore] ↑
- **`SearchViewModel`** — screens: `SearchScreen`
  - `ObserveSearchPreferencesUseCase` [usecase · :core:domain]
    - `SearchSettings` [port · :core:domain]
      - `PreferencesDataStore` [datastore · :core:datastore]
  - `SearchLibraryUseCase` [usecase · :core:domain]
    - `DuaUseCases` [usecase · :core:domain]
      - `DuaRepository` [port · :core:domain]
        - `DuaRepositoryImpl` [impl · :core:data]
          - `BookmarkDao` [room · :core:database]
          - `ContentSearchIndex` [engine · :core:database]
            - `SearchIndexDao` [room · :core:database]
          - `DuaDao` [room · :core:database]
          - `ProgressDao` [room · :core:database]
    - `HadithUseCases` [usecase · :core:domain]
      - `HadithRepository` [port · :core:domain]
        - `HadithRepositoryImpl` [impl · :core:data]
          - `BookmarkDao` [room · :core:database] ↑
          - `ContentSearchIndex` [engine · :core:database] ↑
          - `HadithDao` [room · :core:database]
    - `ObserveSearchPreferencesUseCase` [usecase · :core:domain] ↑
    - `QuranUseCases` [usecase · :core:domain]
      - `QuranRepository` [port · :core:domain]
        - `QuranRepositoryImpl` [impl · :core:data]
          - `BookmarkDao` [room · :core:database] ↑
          - `ContentSearchIndex` [engine · :core:database] ↑
          - `QuranDao` [room · :core:database]
          - `ReadingProgressDao` [room · :core:database]
    - `SearchNamesUseCase` [usecase · :core:domain]
      - `AsmaUlHusnaUseCases` [usecase · :core:domain]
        - `AsmaUlHusnaRepository` [port · :core:domain]
          - `AsmaUlHusnaRepositoryImpl` [impl · :core:data]
            - `AsmaUlHusnaDao` [room · :core:database]
            - `BookmarkDao` [room · :core:database] ↑
      - `AsmaUnNabiUseCases` [usecase · :core:domain]
        - `AsmaUnNabiRepository` [port · :core:domain]
          - `AsmaUnNabiRepositoryImpl` [impl · :core:data]
            - `AsmaUnNabiDao` [room · :core:database]
            - `BookmarkDao` [room · :core:database] ↑
      - `ProphetUseCases` [usecase · :core:domain]
        - `ProphetRepository` [port · :core:domain]
          - `ProphetRepositoryImpl` [impl · :core:data]
            - `BookmarkDao` [room · :core:database] ↑
            - `ProphetDao` [room · :core:database]

### `:feature:settings`

- **`LocationViewModel`** — screens: `LocationScreen`
  - `ChangeLocationUseCase` [usecase · :core:domain]
    - `LocationSettings` [port · :core:domain]
      - `PreferencesDataStore` [datastore · :core:datastore]
    - `RescheduleNotificationsUseCase` [usecase · :core:domain]
      - `PrayerAlarmScheduler` [port · :core:domain]
        - `PrayerNotificationScheduler` [impl · :app]
          - `PrayerRepository` [port · :core:domain]
            - `PrayerRepositoryImpl` [impl · :core:data]
              - `LocationDao` [room · :core:database]
              - `PrayerDao` [room · :core:database]
              - `PrayerTimeCalculator` [engine · :core:domain]
              - `SettingsRepository` [port · :core:domain]
                - `PreferencesDataStore` [datastore · :core:datastore] ↑
              - `TodayProvider` [port · :core:domain]
                - `SystemTodayProvider` [impl · :core:domain]
          - `SettingsRepository` [port · :core:domain] ↑
      - `PrayerRepository` [port · :core:domain] ↑
      - `SettingsRepository` [port · :core:domain] ↑
  - `DeviceLocationRepository` [port · :core:domain]
    - `AndroidDeviceLocationRepository` [impl · :core:data]
  - `LocationPickerSettings` [port · :core:domain]
    - `PreferencesDataStore` [datastore · :core:datastore] ↑
  - `LocationSettings` [port · :core:domain] ↑
  - `PermissionChecker` [port · :core:domain]
    - `AndroidPermissionChecker` [impl · :core:data]
  - `PrayerUseCases` [usecase · :core:domain]
    - `PrayerRepository` [port · :core:domain] ↑
- **`SearchSettingsViewModel`** — screens: `SearchSettingsScreen`
  - `AiSettings` [port · :core:domain]
    - `PreferencesDataStore` [datastore · :core:datastore]
  - `ObserveSearchPreferencesUseCase` [usecase · :core:domain]
    - `SearchSettings` [port · :core:domain]
      - `PreferencesDataStore` [datastore · :core:datastore] ↑
  - `SearchSettings` [port · :core:domain] ↑
- **`SettingsViewModel`** — screens: `AppearanceSettingsScreen`, `DuaSettingsScreen`, `HadithSettingsScreen`, `LanguageScreen`, `NotificationDiagnosticsScreen`, `NotificationSettingsScreen`, `NotificationSoundScreen`, `NotificationWeeklyScreen`, `PrayerNotificationsScreen`, `PrayerSettingsScreen`, `PrayerTimesHelpScreen`, `QuranSettingsScreen`, `SelectReciterScreen`, `SelectTranslationScreen`, `SettingsScreen`, `WidgetsScreen`, `WorshipRemindersScreen`
  - `AdhanAudioManager` [network · :core:data]
  - `AdhanDownloader` [port · :core:domain]
    - `ServiceAdhanDownloader` [impl · :app]
  - `AppLocale` [port · :core:domain]
    - `AndroidAppLocale` [impl · :core:data]
  - `ChangeLocationUseCase` [usecase · :core:domain]
    - `LocationSettings` [port · :core:domain]
      - `PreferencesDataStore` [datastore · :core:datastore]
    - `RescheduleNotificationsUseCase` [usecase · :core:domain]
      - `PrayerAlarmScheduler` [port · :core:domain]
        - `PrayerNotificationScheduler` [impl · :app]
          - `PrayerRepository` [port · :core:domain]
            - `PrayerRepositoryImpl` [impl · :core:data]
              - `LocationDao` [room · :core:database]
              - `PrayerDao` [room · :core:database]
              - `PrayerTimeCalculator` [engine · :core:domain]
              - `SettingsRepository` [port · :core:domain]
                - `PreferencesDataStore` [datastore · :core:datastore] ↑
              - `TodayProvider` [port · :core:domain]
                - `SystemTodayProvider` [impl · :core:domain]
          - `SettingsRepository` [port · :core:domain] ↑
      - `PrayerRepository` [port · :core:domain] ↑
      - `SettingsRepository` [port · :core:domain] ↑
  - `ClearAllUserDataUseCase` [usecase · :core:domain]
    - `UserDataRepository` [port · :core:domain]
      - `UserDataRepositoryImpl` [impl · :core:data]
        - `NimazUserDatabase` [room · :core:database]
  - `PrayerAlarmScheduler` [port · :core:domain] ↑
  - `PrayerNotificationTester` [port · :core:domain]
    - `PrayerNotificationScheduler` [impl · :app] ↑
  - `PrayerTimeCalculator` [engine · :core:domain] ↑
  - `PrayerUseCases` [usecase · :core:domain]
    - `PrayerRepository` [port · :core:domain] ↑
  - `QuranPlayback` [port · :core:domain]
    - `QuranAudioManager` [impl · :app]
      - `NextSurahPlaylistSource` [port · :app]
        - `QuranNextSurahPlaylistSource` [impl · :app]
          - `QuranRepository` [port · :core:domain]
            - `QuranRepositoryImpl` [impl · :core:data]
              - `BookmarkDao` [room · :core:database]
              - `ContentSearchIndex` [engine · :core:database]
                - `SearchIndexDao` [room · :core:database]
              - `QuranDao` [room · :core:database]
              - `ReadingProgressDao` [room · :core:database]
      - `RecitationMediaSources` [port · :app]
        - `CachedRecitationMediaSources` [impl · :app]
  - `QuranUseCases` [usecase · :core:domain]
    - `QuranRepository` [port · :core:domain] ↑
  - `RescheduleNotificationsUseCase` [usecase · :core:domain] ↑
  - `SettingsRepository` [port · :core:domain] ↑
  - `TodayProvider` [port · :core:domain] ↑
- **`SyncViewModel`** — screens: `SyncScreen`
  - `NearbyConnectionsManager` [network · :core:data]
  - `RescheduleNotificationsUseCase` [usecase · :core:domain]
    - `PrayerAlarmScheduler` [port · :core:domain]
      - `PrayerNotificationScheduler` [impl · :app]
        - `PrayerRepository` [port · :core:domain]
          - `PrayerRepositoryImpl` [impl · :core:data]
            - `LocationDao` [room · :core:database]
            - `PrayerDao` [room · :core:database]
            - `PrayerTimeCalculator` [engine · :core:domain]
            - `SettingsRepository` [port · :core:domain]
              - `PreferencesDataStore` [datastore · :core:datastore]
            - `TodayProvider` [port · :core:domain]
              - `SystemTodayProvider` [impl · :core:domain]
        - `SettingsRepository` [port · :core:domain] ↑
    - `PrayerRepository` [port · :core:domain] ↑
    - `SettingsRepository` [port · :core:domain] ↑
  - `SyncDataExporter` [engine · :core:data]
    - `AsmaUlHusnaDao` [room · :core:database]
    - `AsmaUnNabiDao` [room · :core:database]
    - `BookmarkDao` [room · :core:database]
    - `CustomPresetDao` [room · :core:database]
    - `DuaDao` [room · :core:database]
    - `FastingDao` [room · :core:database]
    - `HadithDao` [room · :core:database]
    - `KhatamDao` [room · :core:database]
    - `LocationDao` [room · :core:database] ↑
    - `PrayerDao` [room · :core:database] ↑
    - `PreferencesDataStore` [datastore · :core:datastore] ↑
    - `ProgressDao` [room · :core:database]
    - `ProphetDao` [room · :core:database]
    - `QaidaDao` [room · :core:database]
    - `QuranDao` [room · :core:database]
    - `QuranReadingDao` [room · :core:database]
    - `ReadingProgressDao` [room · :core:database]
    - `TafseerDao` [room · :core:database]
    - `TafseerUserDao` [room · :core:database]
    - `TasbihDao` [room · :core:database]
    - `TasbihSessionDao` [room · :core:database]
    - `ZakatDao` [room · :core:database]
  - `SyncDataImporter` [engine · :core:data]
    - `BookmarkDao` [room · :core:database] ↑
    - `CustomPresetDao` [room · :core:database] ↑
    - `FastingDao` [room · :core:database] ↑
    - `KhatamDao` [room · :core:database] ↑
    - `LocationDao` [room · :core:database] ↑
    - `PrayerDao` [room · :core:database] ↑
    - `PreferencesDataStore` [datastore · :core:datastore] ↑
    - `ProgressDao` [room · :core:database] ↑
    - `QuranReadingDao` [room · :core:database] ↑
    - `ReadingProgressDao` [room · :core:database] ↑
    - `TafseerUserDao` [room · :core:database] ↑
    - `TasbihDao` [room · :core:database] ↑
    - `TasbihSessionDao` [room · :core:database] ↑
    - `UserDatabaseTransaction` [engine · :core:data]
      - `NimazUserDatabase` [room · :core:database]
    - `ZakatDao` [room · :core:database] ↑
- **`ZakatSettingsViewModel`** — screens: `ZakatSettingsScreen`
  - `ZakatSettings` [port · :core:domain]
    - `PreferencesDataStore` [datastore · :core:datastore]

### `:feature:stats`

- **`StatisticsViewModel`** — screens: `StatisticsScreen`
  - `StatisticsUseCases` [usecase · :core:domain]
    - `StatisticsRepository` [port · :core:domain]
      - `StatisticsRepositoryImpl` [impl · :core:data]
        - `QaidaDao` [room · :core:database]
        - `StatisticsDao` [room · :core:database]
    - `ZakatRepository` [port · :core:domain]
      - `ZakatRepositoryImpl` [impl · :core:data]
        - `ZakatDao` [room · :core:database]
    - `ZakatSettings` [port · :core:domain]
      - `PreferencesDataStore` [datastore · :core:datastore]

### `:feature:tools`

- **`ZakatViewModel`** — screens: `ZakatCalculatorScreen`, `ZakatHistoryScreen`
  - `ZakatSettings` [port · :core:domain]
    - `PreferencesDataStore` [datastore · :core:datastore]
  - `ZakatUseCases` [usecase · :core:domain]
    - `ZakatRepository` [port · :core:domain]
      - `ZakatRepositoryImpl` [impl · :core:data]
        - `ZakatDao` [room · :core:database]

### `:feature:tracker`

- **`AddPresetViewModel`** — screens: `AddPresetScreen`
  - `TasbihUseCases` [usecase · :core:domain]
    - `TasbihRepository` [port · :core:domain]
      - `TasbihRepositoryImpl` [impl · :core:data]
        - `CustomPresetDao` [room · :core:database]
        - `TasbihDao` [room · :core:database]
        - `TasbihSessionDao` [room · :core:database]
- **`FastingViewModel`** — screens: `FastTrackerScreen`, `MakeupFastsScreen`
  - `CountUnloggedRamadanDaysUseCase` [usecase · :core:domain]
    - `TodayProvider` [port · :core:domain]
      - `SystemTodayProvider` [impl · :core:domain]
  - `FastingUseCases` [usecase · :core:domain]
    - `FastingRepository` [port · :core:domain]
      - `FastingRepositoryImpl` [impl · :core:data]
        - `FastingDao` [room · :core:database]
  - `GetDaysUntilAyyamAlBeedUseCase` [usecase · :core:domain]
    - `TodayProvider` [port · :core:domain] ↑
  - `GetRamadanCountdownUseCase` [usecase · :core:domain]
    - `TodayProvider` [port · :core:domain] ↑
  - `HijriSettings` [port · :core:domain]
    - `PreferencesDataStore` [datastore · :core:datastore]
  - `PrayerUseCases` [usecase · :core:domain]
    - `PrayerRepository` [port · :core:domain]
      - `PrayerRepositoryImpl` [impl · :core:data]
        - `LocationDao` [room · :core:database]
        - `PrayerDao` [room · :core:database]
        - `PrayerTimeCalculator` [engine · :core:domain]
        - `SettingsRepository` [port · :core:domain]
          - `PreferencesDataStore` [datastore · :core:datastore] ↑
        - `TodayProvider` [port · :core:domain] ↑
  - `TodayProvider` [port · :core:domain] ↑
  - `ZakatSettings` [port · :core:domain]
    - `PreferencesDataStore` [datastore · :core:datastore] ↑
- **`PrayerTrackerViewModel`** — screens: `PrayerStatsScreen`, `PrayerTrackerScreen`, `QadaPrayersScreen`
  - `PrayerUseCases` [usecase · :core:domain]
    - `PrayerRepository` [port · :core:domain]
      - `PrayerRepositoryImpl` [impl · :core:data]
        - `LocationDao` [room · :core:database]
        - `PrayerDao` [room · :core:database]
        - `PrayerTimeCalculator` [engine · :core:domain]
        - `SettingsRepository` [port · :core:domain]
          - `PreferencesDataStore` [datastore · :core:datastore]
        - `TodayProvider` [port · :core:domain]
          - `SystemTodayProvider` [impl · :core:domain]
  - `TodayProvider` [port · :core:domain] ↑
- **`TasbihViewModel`** — screens: `ChooseDhikrScreen`, `TasbihHistoryScreen`, `TasbihScreen`
  - `CounterFeedback` [port · :core:domain]
    - `AndroidCounterFeedback` [impl · :core:data]
  - `TasbihSettings` [port · :core:domain]
    - `PreferencesDataStore` [datastore · :core:datastore]
  - `TasbihUseCases` [usecase · :core:domain]
    - `TasbihRepository` [port · :core:domain]
      - `TasbihRepositoryImpl` [impl · :core:data]
        - `CustomPresetDao` [room · :core:database]
        - `TasbihDao` [room · :core:database]
        - `TasbihSessionDao` [room · :core:database]
  - `TodayProvider` [port · :core:domain]
    - `SystemTodayProvider` [impl · :core:domain]
