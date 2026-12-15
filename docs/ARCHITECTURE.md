# Nimaz — Architecture Guide

> **Owns:** how the app is *structured* — the layer patterns (`presentation → domain → data`),
> MVVM/UDF conventions, DI, the navigation and theming patterns, the design system, the
> new-feature recipe, and the tech-debt registry (§9).
> **Update when:** you change or add a layer pattern, a DI convention, a navigation or theming
> rule, a design-system component contract — or when you resolve or introduce a deviation (§9).
> **Verified by:** review only — no mechanical check. The *consequences* of these patterns are
> checked by `scripts/check_docs.py` (routes, subsystems) and by
> [`CLEAN_ARCHITECTURE_CHECKLIST.md`](CLEAN_ARCHITECTURE_CHECKLIST.md)'s detection commands.
> **Related:** [`NAVIGATION.md`](NAVIGATION.md) owns the route graph itself,
> [`SUBSYSTEMS.md`](SUBSYSTEMS.md) owns the runtime machinery,
> [`DOCUMENTATION.md`](DOCUMENTATION.md) owns the update contract.

**This is the source of truth for how Nimaz is structured.** Follow the canonical patterns
described here so new code stays consistent and the architecture does not drift. When you add a
feature, copy an existing feature that follows these patterns (good references are called out
below) — do **not** invent a new shape.

App package root: `com.arshadshah.nimaz`
Source root: `app/src/main/java/com/arshadshah/nimaz/`

---

## Contents

0. [Golden rules (read first)](#0-golden-rules-read-first)
1. [High-level architecture](#1-high-level-architecture)
2. [Package structure](#2-package-structure)
3. [Anatomy of a feature (vertical slice)](#3-anatomy-of-a-feature-vertical-slice)
4. [Layer patterns & conventions](#4-layer-patterns--conventions)
5. [Unidirectional data flow (end-to-end)](#5-unidirectional-data-flow-end-to-end)
6. [Dependency injection (Hilt)](#6-dependency-injection-hilt)
7. [Navigation](#7-navigation)
8. [Theming & components](#8-theming--components)
9. [Known deviations & tech-debt registry](#9-known-deviations--tech-debt-registry)
10. [Recipe — add a new feature end-to-end](#10-recipe--add-a-new-feature-end-to-end)
11. [Build & verify](#11-build--verify)

---

## 0. Golden rules (read first)

These are the rules most often broken. Keep this checklist in mind for every change.

1. **Dependencies point inward.** `presentation → domain → data`. The **domain layer must
   never import from `data`** (no Room `*Entity`, no DAO, no DataStore). The presentation
   layer must not import Room entities or DAOs.
2. **ViewModels talk to use cases, not repositories or DAOs.** Inject `XxxUseCases`, not
   `XxxRepository` and never a `XxxDao`.
3. **One `StateFlow<XxxUiState>` per logical sub-screen, plus a single `onEvent(event)`.**
   UI state is an immutable `data class`; UI intents are a `sealed interface XxxEvent`.
   Do **not** expose `MutableStateFlow`, `LiveData`, or `mutableStateOf` from a ViewModel.
4. **Repositories return domain models, never entities.** Map at the data layer with
   `Entity.toDomain()` / `Model.toEntity()`.
5. **DI lives in `core/di`.** Bind interfaces with `@Binds`, construct wrappers with
   `@Provides`, scope app-wide singletons with `@Singleton` in `SingletonComponent`.
6. **Navigation is type-safe.** Add a `@Serializable` entry to `Route` and a matching
   `composable<Route.X>` in `NavGraph`. No raw route strings.
7. **No hardcoded colors/typography in screens.** Use `MaterialTheme.colorScheme.*` or
   `NimazColors.*`. Reuse `presentation/components` (atoms/molecules/organisms) instead of
   re-rolling generic UI. Icons are Material glyphs via `NimazIcon` — no emoji.
   - **Buttons are `NimazButton` (`components/atoms/NimazButton.kt`), never a `Text`/`Box`/
     `Surface` + `Modifier.clickable`.** Pick the emphasis with `variant` (`FILLED`/`TONAL`/
     `OUTLINED`/`TEXT`/`DESTRUCTIVE`) and `size`; icon-only actions use `NimazIconButton`.
   - **A whole card is made tappable with `NimazCard(onClick = …)`, never `Modifier.clickable`
     wrapped around the card** — the latter paints a sharp-cornered ripple that ignores the card's
     radius (see §8, the `NimazCard` bullet). `NimazMenuItem` is the ready-made clickable list row.
   - **Rows in a `NimazMenuGroup` are separated with `NimazMenuDivider()`, never a hand-measured
     `NimazDivider`** (`inset = false` between blocks that carry no icon column), and **every
     arrow/chevron comes from `NimazIcons`** — `Forward` for "this row opens something", never a
     per-call-site pick between `ArrowForward`, `ChevronRight` and `KeyboardArrowRight`. Both in §8.
   > **Exception (Location screen only):** country flags on the Location screen
   > (`LocationScreen`, curated cities in `CityCatalog.kt` in `:core:domain`) are rendered as emoji.
   > This is the single sanctioned emoji use in the app; no other emoji are permitted.
8. **Verify before you finish.** `./gradlew :app:compileDebugKotlin` must pass (this runs
   KSP, so it validates Hilt + Room wiring too).

> **Testing:** unit/Robolectric tests live in `app/src/test{,Debug}`; the on-device
> instrumented suite (Hilt graph, Room, WorkManager, NavGraph flows) lives in
> `app/src/androidTest` and is documented in **[`docs/TESTING.md`](TESTING.md)**.

---

## 1. High-level architecture

Nimaz is an **offline-first** Android app built with **Kotlin + Jetpack Compose**,
following **Clean Architecture** with **MVVM + UDF** (unidirectional data flow).

```mermaid
flowchart TD
    subgraph P["presentation (UI)"]
        SC["Compose Screens"]
        VM["ViewModels<br/>StateFlow + onEvent(Event)"]
        CMP["Components<br/>atoms / molecules / organisms"]
        TH["theme (NimazTheme, NimazColors)"]
    end
    subgraph D["domain (business rules)"]
        UC["Use Cases<br/>XxxUseCases wrapper"]
        RI["Repository Interfaces"]
        DM["Domain Models"]
    end
    subgraph DA["data (implementation)"]
        RImpl["Repository Impls<br/>(toDomain / toEntity mapping)"]
        DAO["Room DAOs + Entities"]
        DS["DataStore (preferences)"]
        AR["Asset Readers / Version Stores"]
    end
    SC --> VM
    SC --> CMP
    VM --> UC
    UC --> RI
    VM -.-> DM
    UC -.-> DM
    RImpl -- implements --> RI
    RImpl --> DAO
    RImpl --> DS
    RImpl --> AR
    RImpl --> DM
    classDef pres fill:#CCFBF1,stroke:#0D9488,color:#134E4A
    classDef dom fill:#FEF9C3,stroke:#A16207,color:#451A03
    classDef dat fill:#E7E5E4,stroke:#57534E,color:#1C1917
    class SC,VM,CMP,TH pres
    class UC,RI,DM dom
    class RImpl,DAO,DS,AR dat
```

**Why these layers exist:**

| Layer | Module | Responsibility | May depend on |
|-------|--------|----------------|---------------|
| `presentation` | `:app` | Render state, capture user intent | `domain` |
| `domain` | **`:core:domain`** | Business rules, contracts, pure models | nothing (Kotlin + coroutines only) |
| `data` | `:app` | Implement contracts, talk to Room/DataStore/assets | `domain` |

Since #556 the middle row is a **compile error** rather than a convention: `domain` lives in its
own `kotlin-jvm` module, so it cannot import `data` or `presentation` even by accident. The other
two rows are still convention, and move into modules over the rest of #551.

### Tech stack (authoritative versions live in `gradle/libs.versions.toml`)

Kotlin · Jetpack Compose (Material 3) · Hilt (DI) · Room (DB) · DataStore (prefs) ·
Navigation Compose (type-safe) · Coroutines/Flow · Media3 (audio) · Glance (widgets) ·
WorkManager (background) · Adhan2 (prayer times). Single-activity, Compose-only UI.

---

## 2. Package structure

The package tree is one thing; the **module** tree is another, and since #551 they no longer
match: one package can span two modules, and one module can hold several packages. A Gradle module
boundary is not a package boundary — package names are unchanged by a move, so the imports read the
same either side of it.

### 2.1 What actually pins code to `:app`

Two things, and only two:

- **`BuildConfig`.** A library module gets its *own* `BuildConfig`, carrying `DEBUG` and its own
  fields — but never the application identity, and never `AI_WORKER_BASE_URL` or
  `PLAY_INTEGRITY_CLOUD_PROJECT_NUMBER`. Four files: `AiModule`, `AnnouncementModule`,
  `ContentArtifactModule`, `MainActivity`. App identity reaches other modules through
  `LocalAppIdentity` or a constructor parameter passed from an `:app` Hilt module.
- **`com.arshadshah.nimaz.R`** — `res/drawable`, `res/xml`, `res/layout`, `res/mipmap-*`,
  `themes.xml`. Seven files, including `BootReceiver` and `PrayerNotificationScheduler`
  (`AppR.drawable.ic_stat_nimaz`). Code holding one of these travels only if its resources travel
  with it.

**Being a manifest entry point pins nothing.** An Android library module has its own
`AndroidManifest.xml`, merged into the application's at build time, and
`feature/widget/src/main/AndroidManifest.xml` has declared six `<receiver>` entries since PR 9 of
#551. A `Service`, `BroadcastReceiver` or `ContentProvider` can live in a feature module; the
declaration just needs a fully-qualified `android:name`, because a relative one resolves against
the *merged* manifest's package.

This distinction is load-bearing rather than pedantic: it is the difference between the adhan and
notification clusters being permanently stuck in `:app` and being a later epic that moves the
drawables with the code.

```text
core/domain/src/main/kotlin/           #  ← :core:domain — pure JVM, no Android on the classpath
com.arshadshah.nimaz/
└── domain/
    ├── model/               # Domain models (e.g. QuranModels.kt, TasbihModels.kt)
    ├── repository/          # Repository INTERFACES (one per feature) + the Android-facing ports
    │                        #   (WidgetRefresher, CompassSensors, PrayerAlarmScheduler)
    ├── usecase/             # XxxUseCases.kt (wrapper data class + individual use cases)
    ├── search/              # ArabicSearchNormaliser — the folding the shipped index was built with
    ├── time/                # TodayProvider — "what day is it", fakeable
    ├── calendar/            # HijriDateCalculator
    ├── worship/             # NextWorshipResolver, WorshipReminderCalculator
    └── prayer/              # PrayerTimeCalculator (adhan2)
```

Those last four packages were `core/util` and `core/time`. They moved because **domain imports
them**, and anything domain imports has to be inside `:core:domain` or below it — parking them in
`:core:common` would have reversed the arrow.

```text
core/common/src/main/kotlin/           #  ← :core:common — an Android library, below :core:ui
com.arshadshah.nimaz/
└── core/
    ├── common/              # Formatting with no feature attached: CountdownFormatting,
    │                        #   DateTimeExtensions, TimeFormatting, NumberFormatUtils,
    │                        #   ThematicMarkup, LocaleHelper, PrayerClock
    ├── monitoring/          # Telemetry + the Firebase wrappers behind it
    └── text/                # StringProvider — a string without a Context
```

**`R` is not one class any more.** `android.nonTransitiveRClass=true` means a module's `R` holds
only its *own* resources, so once `strings.xml` moved to `:core:ui` (PR 10) the application's
`com.arshadshah.nimaz.R` stopped having `R.string.*` in it. Presentation code — in `:app` and in
`:core:ui` alike — imports **`com.arshadshah.nimaz.core.ui.R`**. What is left in `:app`'s own `R`
is the widget and notification surface: `res/xml/` (manifest-referenced app config and the six
widget-provider descriptors), `res/drawable/` and `res/layout/` (widget icons and previews, the
notification icon), `res/mipmap-*/` (launcher icons), `values/themes.xml` (it references the
splash-screen theme and the launcher foreground, so it is app startup identity, not design system)
and `values/widget_colors.xml`. Ten files need **both** and alias the application's as `AppR` —
every widget, plus `AdhanDownloadService`, `PrayerNotificationScheduler`, `AboutScreen` and
`MoreMenuScreen`.

**Nothing in `:core:common` may reference `R`.** It sits *below* `:core:ui`, which owns every
resource including the whole of `strings.xml`, so there is no app `R` on its classpath to
reference — with `nonTransitiveRClass=true` its own `R` is `…core.common.R` and nothing else is
visible. That is why `StringProvider` exists: a ViewModel that must *compare* resolved strings
(search, sorting) gets them through the seam rather than through a `Context`. This constrains
every module below `:core:ui`, not just this one.

What is left in `app/…/core/util/` is there deliberately, not by omission — and now permanently,
since every module #551 planned exists. `NotificationDiagnostics` did go to `:feature:settings`.
The prayer notification files did **not** go to `:feature:prayer`: nothing in that module names
them, their consumers are `SettingsViewModel` and `AppInitializer`, and moving them would have
created the `:feature:settings` → `:feature:prayer` edge #571 forbids — so `:feature:settings`
reaches them through the `PrayerAlarmScheduler` and `PrayerNotificationTester` ports instead. (`TajweedParser` was listed here for `:core:ui`
and went to **`:feature:quran`** instead — every one of its consumers is a Quran surface, and a
parser only that feature calls does not belong in the design system. `TafseerPdfExporter` went to
`:feature:quran` as predicted.) (`FlowExtensions` was listed here for `:core:data`; it went to `:core:common`
instead — `mapItems` is a generic `Flow` extension that knows nothing about data, and a module
below `:core:data` can want it.) `BootReceiver`,
`PrayerRescheduler`, `InAppUpdateManager` and `core/init` stay in `:app` permanently — a manifest
entry point and a composition root are app concerns.

```text
core/data/src/main/kotlin/             #  ← :core:data — the only module that sees both stores
com.arshadshah.nimaz/
└── data/
    ├── repository/          # Eighteen XxxRepositoryImpl — the domain interfaces, implemented
    ├── local/help/          # Help content reader + its content-version store
    ├── ai/                  # Ask-with-Proof client, dto/, IntegrityTokenProvider
    ├── announcement/        # AnnouncementRepositoryImpl (the FCM service stays in :app)
    ├── device/              # Device capability lookups behind domain ports
    ├── text/                # StringProvider's Android implementation
    ├── platform/            # AndroidAppLocale
    └── widget/              # WidgetSettingsWatcher / WidgetDataWatcher — settings and row changes → WidgetRefresher
```

`IntegrityTokenProvider` is the shape to copy when a moved class wants `BuildConfig`. A library's
`BuildConfig` carries only its **own** fields, never the application's, so the two reads it made
(`PLAY_INTEGRITY_CLOUD_PROJECT_NUMBER` and `DEBUG`) could not follow it here. Rather than
duplicating the fields into this module's build file, the class takes them as constructor
parameters and `AiModule` in `:app` — which does have the app's `BuildConfig` — passes them in.
Inverting the read costs one `@Provides` and keeps the module free of app identity.

```text
app/src/main/java/                     #  ← :app — everything else, for now
com.arshadshah.nimaz/
├── NimazApp.kt              # @HiltAndroidApp, WorkManager config, AppInitializer
├── MainActivity.kt          # @AndroidEntryPoint, single activity, setContent { NimazTheme { NavGraph() } }
│
├── core/
│   ├── di/                  # Hilt modules — THE place for DI
│   │   ├── DatabaseModule.kt        # @Provides DB + every DAO
│   │   ├── DataStoreModule.kt       # @Provides PreferencesDataStore
│   │   └── RepositoryModule.kt      # @Binds for the 7 impls pinned to :app (see the DI section)
│   ├── navigation/          # Routes.kt (sealed Route), NavGraph.kt, deep links
│   ├── util/                # Extensions, date utils, PDF exporters
│   ├── feedback/            # In-app feedback capture
│   ├── share/               # ContentShareManager + Shareable/Shareables + branded ShareCardRenderer
│   └── init/                # AppInitializer
│
├── data/                    # What could not leave — see :core:data above for the rest
│   ├── audio/               # Media3 audio managers/services (Quran, Adhan, Qaida)
│   ├── sync/                # Nearby-connections device-to-device sync
│   ├── announcement/        # NimazMessagingService — a manifest entry point
│   ├── repository/          # LibraryRepositoryImpl only — R.raw.aboutlibraries is generated
│   │                        #   from the APPLYING project's classpath, so it must build here
│   ├── platform/            # ServiceAdhanDownloader — split out of AndroidAppLocale
│   └── widget/              # WorkManagerWidgetRefresher — the WorkManager side of the port
│
├── presentation/
│   ├── screens/<feature>/   # Composable screens grouped by feature
│   ├── viewmodel/<feature>/ # {XxxViewModel, XxxUiState, XxxEvent}.kt per feature
│   │                        #   quran/ prayer/ tracker/ worship/ calendar/
│   │                        #   settings/ help/ content/ search/ ai/
│   │                        #   location/ home/ onboarding/ tools/
│   ├── components/
│   │   ├── atoms/           # Smallest reusable UI (NimazCard, NimazBadge, ArabicText…)
│   │   ├── molecules/       # Composed (NimazPrayerRow, NimazDialog, NimazCalendar…)
│   │   └── organisms/       # Complex (TopAppBar, MushafPage, HomeHero…)
│   └── theme/               # NimazTheme, Palette.kt (NimazPalette) → Color.kt (NimazColors), Type, Shape
│
└── widget/                  # Glance home-screen widgets (nextprayer, prayertracker, hijridate)
```

> **Note on the older `docs/nimaz-pro-technical-foundation.md`:** that document uses an
> aspirational package `com.nimazpro.app`. The **real** package is `com.arshadshah.nimaz`.
> This guide reflects the code as it actually exists.

### 2.2 The generated system map

The module graph and every ViewModel's data path are also available as a **generated** view,
`docs/system-map/`, written by `scripts/system_map/generate.py` from the build files, manifests
and Kotlin sources — so it is never a second hand-kept copy of this section, and never stale
without CI saying so.

| Output | For | Holds |
|---|---|---|
| [`system-map/SYSTEM_MAP.md`](system-map/SYSTEM_MAP.md) | agents and review | module table, every `project(…)` edge, health signals, entry points, navigation counts, storage, DI bindings, and each `@HiltViewModel`'s dependency tree down to storage |
| `system-map/system-map.json` | tools | the same model, machine-readable, with a `schemaVersion` |
| `system-map/index.html` | people | a self-contained viewer: the live module map and a drill-into-a-feature canvas (open it from the checkout — no network) |

What it derives, and how:

- **Modules and edges** from `settings.gradle.kts` and each module's `build.gradle.kts` —
  plugins (aliases resolved through `libs.versions.toml`), `.kt` file and line counts in
  `src/main`, `nimazCoverage` floors, manifest components, and every `project(":…")` edge with
  its configuration.
- **Health** with the build's own rule: `isForbiddenModuleDependency` is mirrored, and its
  `FEATURE_FORBIDDEN_CORE` / `DATA_LAYER_EXCEPTIONS` sets are *parsed* from `Conventions.kt`. If
  the Kotlin rule's body changes, generation fails until the mirror is updated, rather than
  reporting against a rule the build no longer applies. Alongside violations and documented
  exceptions it lists **main-scope edges with no import evidence** — no `src/main` file of the
  depending module imports anything the target declares. Conservative: an import of a package
  several modules share counts as evidence for each of them. An edge can still be needed for Hilt
  aggregation or resources alone, so treat the list as "look here first", not "delete these".
- **Flows** start at each `@HiltViewModel` constructor and follow `XxxUseCases` (the
  `@Provides` parameters in `UseCaseModule`), `@Binds`/`@Provides` interface → implementation, and
  implementation constructors, until a Room `@Dao`/`@Database`, a DataStore, `SharedPreferences`
  or a network client (a class whose file imports an HTTP, Play Integrity or Nearby API). Platform
  plumbing every class takes — `Context`, `Telemetry`, dispatchers, `Clock`, `SavedStateHandle`,
  `StringProvider` — is left out, so the picture shows where data lives.

**Regenerate when the wiring changes** — a module, an edge, a plugin, a coverage floor, a
manifest component, a Hilt binding, a ViewModel constructor, a route registration, a Room
database or a DataStore file:

```bash
python3 scripts/system_map/generate.py          # rewrite docs/system-map/
python3 scripts/system_map/generate.py --check  # what CI runs: exit 1 naming each stale output,
                                                # or each boundary violation an up-to-date map records
```

`--check` fails on two things. A **stale** output is the obvious one. The other is a map that is
current but lists **violations** — the Python mirror of the `moduleBoundary` rule (§11) found a
forbidden edge. Regenerating does not clear that; removing the edge does. It is there because
staleness alone could not catch it: an author who follows the instructions and regenerates
produces a fresh map, and a fresh map passed (#707).

After a rebase onto a `dev` that changed wiring, the fix for a red `--check` is that one command
and a commit. The outputs carry no SHA and no timestamp, so regenerating an unchanged tree is a
no-op.

---

## 3. Anatomy of a feature (vertical slice)

Every feature is a vertical slice through the three layers. This is the shape to copy.

```mermaid
flowchart LR
    subgraph pres["presentation"]
        VM["XxxViewModel<br/>@HiltViewModel"]
        ST["XxxUiState (data class)"]
        EV["XxxEvent (sealed interface)"]
    end
    subgraph dom["domain"]
        UCW["XxxUseCases (data class)"]
        UC1["GetXxxUseCase"]
        UC2["ToggleXxxUseCase"]
        REPO["XxxRepository (interface)"]
        MODEL["Xxx (domain model)"]
    end
    subgraph dat["data"]
        IMPL["XxxRepositoryImpl<br/>@Singleton @Inject"]
        DAO["XxxDao (@Dao)"]
        ENT["XxxEntity (@Entity)"]
    end
    subgraph di["core/di"]
        RM["RepositoryModule (@Binds)"]
        UM["UseCaseModule (@Provides)"]
    end
    VM --> UCW
    VM --> ST
    VM --> EV
    UCW --> UC1
    UCW --> UC2
    UC1 --> REPO
    UC2 --> REPO
    IMPL -. implements .-> REPO
    IMPL --> DAO
    DAO --> ENT
    IMPL --> MODEL
    UM -. provides .-> UCW
    RM -. binds .-> IMPL
```

**Reference features to copy from:** `AsmaUlHusna`, `Prophet`, `Khatam`, `Quran`
(these go all the way through the use-case layer correctly).

---

## 4. Layer patterns & conventions

### 4.1 Presentation — ViewModels (MVVM + UDF)

Canonical reference: `presentation/viewmodel/help/HelpViewModel.kt` — a feature-sized
ViewModel in the sub-package layout, with one exhaustive `onEvent`, `Telemetry` injected, and
`catchAndReport` applied inside its `flatMapLatest` rather than outside it.

**Every coroutine has a failure path, and none of them swallows cancellation.** Three helpers in
`:core:common`'s `core/monitoring/`, one per shape:

- **`launchSafely` / `launchBestEffort`** for every launch — never a bare `viewModelScope.launch`.
- **`catchAndReport` before every `.stateIn(viewModelScope, …)`.** `stateIn` launches a collector
  in `viewModelScope` too, so an upstream Room or DataStore error kills the app exactly as a bare
  launch would. It terminates the flow, so on a `flatMapLatest` it goes on the **inner** flow, or
  one failed lesson stops the selection chain for good (`QaidaReaderViewModelTest` pins this).
  Where the upstream type is non-null and the fallback is `null`, widen it explicitly:
  `.catchAndReport<Foo?>(…) { emit(null) }`.
- **`runCatchingCancellable`** wherever `runCatching { }` or a `catch (e: Exception)` would wrap
  a suspend call. Both catch `CancellationException`, which turns a normal stop (WorkManager
  ending a job, the user leaving, a `withTimeout`) into a reported crash and a retry. A catch-all
  in coroutine code is preceded by `catch (c: CancellationException) { throw c }`; a timeout that
  is an *expected* outcome is caught by name first, as `BootReceiver.onReceive` does.

**A feature gets its own sub-package, holding three files:**

```
viewmodel/help/
  HelpViewModel.kt     # the class, and nothing else
  HelpUiState.kt       # every XxxUiState the feature exposes
  HelpEvent.kt         # the sealed XxxEvent hierarchy
```

The layer was one flat package of 32 files, each carrying its own states, events and enums —
`SettingsViewModel.kt` opened with 7 UiStates, 4 enums and a 102-line event hierarchy before
its class started at line 313, and `QuranTopicsViewModel.kt` was 39% type declarations. Both
the sub-package and the split are where the code goes, not optional tidiness.

The types stay in the **same package** as the ViewModel, so splitting them costs no imports —
which is exactly why there is no excuse for a 1,400-line file that opens with 200 lines of
`data class`.

**What does *not* belong there: anything a screen, component or widget also imports.** A type
in `viewmodel/<feature>/` is that feature's business. `PrayerTimeDisplay` lived in
`HomeViewModel.kt` and was imported by eight files — including `PrayerTimesViewModel`, which
reached into an unrelated feature's ViewModel for a type it renders. Shared display models go
to **`presentation/model/`**; anything that is a fact about the content rather than about how
it is drawn (`UnifiedBookmark`, `UnifiedSearchResult`, `DayPrayerTimes`, the city catalogue)
goes to **`domain/model/`**. `widget/` and `components/` must import from neither
`viewmodel/` — that is a layering leak, and it is currently at zero:

```bash
grep -rn "import com.arshadshah.nimaz.presentation.viewmodel" \
  app/src/main/java/com/arshadshah/nimaz/{widget,presentation/components}/   # expect none
```

Rules:
- Lives in `presentation/viewmodel/<feature>/`, with its `XxxUiState`s in `XxxUiState.kt` and
  its `XxxEvent` in `XxxEvent.kt` beside it. Pick the existing sub-package the feature belongs
  to; add one only for a genuinely new area.
- Annotated `@HiltViewModel`, constructor injection only.
- Inject the feature's **`XxxUseCases`** wrapper (not a repository, never a DAO).
- Expose immutable state as `StateFlow<XxxUiState>` via `asStateFlow()`. A ViewModel
  **may** expose more than one `StateFlow` when a feature has genuinely distinct
  sub-screens (e.g. a list state and a detail state) — that is the established house
  style. Keep each one an immutable `data class`. **That holds only while the screens share one
  back-stack entry.** Each destination gets its own `hiltViewModel()`, so one class serving several
  only makes every instance carry (and run) the others' state and pipelines. Help was that shape —
  a topic screen also ran the topic-list query and the search pipeline — and is now `HelpViewModel`
  (home) plus `HelpTopicViewModel` / `HelpGuideViewModel`; Licenses split the same way
  (`LicensesViewModel` + `LicenseDetailViewModel`). And a *slice* of one screen is not a
  sub-screen: Home's announcement banner was a second `WhileSubscribed` `StateFlow`, which made
  its dismissal a no-op until something subscribed; it is two fields of `HomeUiState` now.
- A destination whose content is named by a **route argument** reads it from the
  `SavedStateHandle` (keyed by the route's property name, e.g. `Route.HelpGuide::guideId.name`)
  and starts loading with the ViewModel. One instance then only ever holds one request, so no
  `Job` bookkeeping is needed for it (`HelpDocumentViewModel`). `CalendarViewModel` reads
  `Route.IslamicMonth`'s optional month and year the same way, where the screen used to forward
  them from a `LaunchedEffect` that re-fired on every rotation.
- Load in `init`, not from a screen's `LaunchedEffect(Unit)`. The effect re-runs every time the
  screen re-enters composition — back from a detail — and re-fetches what the entry-scoped
  ViewModel already holds (`LicensesViewModel` did, re-parsing ~270 libraries per return).
  **The one exception is a destination that is also a tablet detail pane** — `DuaListViewModel`,
  `DuaReaderViewModel`, the hadith chapters and reader. In the pane it runs inside the *list's*
  back-stack entry, whose `SavedStateHandle` has no id, so the screen sends a load event from
  `LaunchedEffect(id)` instead. That event is **idempotent** — asking for what is already on
  screen (the screen re-entering composition) returns at once, and only a failed load is
  re-issued — so it does not re-fetch the way `LaunchedEffect(Unit)` did.
- Mutate with `_state.update { it.copy(...) }`.
- All UI intents flow through a single `fun onEvent(event: XxxEvent)` that `when`-dispatches
  to private functions. `XxxEvent` is a `sealed interface`.

```kotlin
data class XxxUiState(
    val items: List<Xxx> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
)

sealed interface XxxEvent {
    data class Select(val id: Int) : XxxEvent
    data object Refresh : XxxEvent
}

@HiltViewModel
class XxxViewModel @Inject constructor(
    private val xxxUseCases: XxxUseCases,
) : ViewModel() {

    private val _state = MutableStateFlow(XxxUiState())
    val state: StateFlow<XxxUiState> = _state.asStateFlow()

    init { observe() }

    fun onEvent(event: XxxEvent) = when (event) {
        is XxxEvent.Select -> select(event.id)
        XxxEvent.Refresh   -> refresh()
    }

    private fun observe() = viewModelScope.launch {
        xxxUseCases.getAll().collect { items ->
            _state.update { it.copy(items = items, isLoading = false) }
        }
    }
    // ...
}
```

#### One `when (event)` per `onEvent` — never two

`onEvent` used to be written as **two** consecutive `when (event)` blocks over the same sealed
hierarchy: the first logging analytics and ending in `else -> {}`, the second dispatching. The
`else` means the compiler only checks exhaustiveness on the *behaviour* table, so **every event
added afterwards ships with working behaviour and no telemetry, silently**. That was the measured
state of 20 of 31 ViewModels — `SettingsViewModel`'s `else` dropped 63 of its 78 events, `Zakat`
logged 3 of 24, `Tasbih` 5 of 23.

Put the analytics call **inside the branch that owns it**, in one exhaustive table:

```kotlin
fun onEvent(event: XxxEvent) = when (event) {
    is XxxEvent.Select -> {
        telemetry.featureUsed(AppAnalytics.Feature.XXX, AppAnalytics.Action.OPEN_DETAIL)
        select(event.id)
    }
    XxxEvent.Refresh -> refresh()          // deliberately not logged, and visibly so
}
```

A new event then **fails to compile** until someone decides whether it is logged — which is the
whole regression test, and cheaper than any runtime one. It also lets the log be conditional:
`QuranTopicsViewModel` logs a load only when it actually loads, and `HomeViewModel` now logs a
prayer toggle only past its Sunrise guard — before, it counted taps that toggled nothing.

A branch that deliberately does nothing gets an explicit empty body with a comment, never an
`else`.

#### A read-only ViewModel may have no `onEvent`

`TafseerChaptersViewModel` is `combine(...).launchIn` and nothing else — its screen has no
intents to send. That is sanctioned for a genuinely read-only surface, and it is the reason the
file has no analytics seam: there is no event to hang one on. If such a screen later gains a
single tappable thing, it gains an `XxxEvent` at the same time rather than a bare public method.

The same rule decides what may sit **beside** `onEvent`: a public function that *changes state* is
an event in disguise, and goes into the event type; a *read-only query* may stay a function.
`QaidaReaderViewModel.savePosition`/`refreshCacheSize` became `QaidaReaderEvent.SavePosition` /
`RefreshCacheSize` and `SettingsViewModel.clearAdhanPreviewError` became
`SettingsEvent.ClearAdhanPreviewError`. `QaidaReaderViewModel.resumeCell(lessonId)`, a lookup that
changes nothing, was allowed to stay a function; it has since become state instead
(`resumeCellId`, read when a lesson opens).

Screens collect with `collectAsStateWithLifecycle()` and call `viewModel.onEvent(...)`.

#### Cancellation: one handle per identity of the request

A `viewModelScope.launch { roomFlow.collect { … } }` **needs a `Job` you cancel** whenever the
function can run more than once — per navigation, per keystroke, per swipe. A Room flow never
completes, so an un-cancelled collector lives as long as the ViewModel, and Room re-emits to
*every* live collector when the table changes: an earlier request can land after a later one and
replace what is on screen.

Scope the handle to the **identity of the request**, not to the function:

| shape | handle |
|---|---|
| one thing on screen at a time (a chapter, an ayah, a query) | one `Job` per surface |
| several legitimately live at once (the Quran pager's neighbouring pages) | a `Map<key, Job>` |
| two functions writing the *same* state (`loadCategory` / `loadDuasByOccasion`) | they **share** one handle |
| a lifetime observer started once from `init` | no handle needed |

Clearing a query counts as a change of request: cancel there too, or the last collector's next
emission repopulates the results the user just cleared. See AP-7.1b in
[`CLEAN_ARCHITECTURE_CHECKLIST.md`](CLEAN_ARCHITECTURE_CHECKLIST.md).

**A one-shot suspend read is the same hazard.** It is easy to read the rule above as being about
`collect`, but nothing in it depends on the flow: two `launch`es that `await` a query and then
write the same state race exactly as two collectors do, and the slower one wins. That is how
`PrayerTrackerViewModel.loadStats` shipped — a period switch racing a stats read left week
numbers under a MONTH chip. Cancellation alone does not close it, either: a coroutine cancelled
after its **last** suspension point still runs to the end of the block, so the write needs a
guard as well as a handle.

```kotlin
statsJob?.cancel()
statsJob = launchSafely(telemetry, DOMAIN, "load_stats", …) {
    val stats = useCases.getStats(startEpoch, endEpoch)   // last suspension point
    if (_state.value.period != period) return@launchSafely // …so check before writing
    _state.update { it.copy(stats = stats) }
}
```

**Prefer removing the trigger to guarding the race.** A number derived from a Room table does not
need re-reading after a write to that table — subscribe to it instead, and Room re-emits. Calling
a loader imperatively after every write is what puts the second read in flight in the first
place, and it also freezes the value when the write comes from *another* screen.

#### Derived state is computed on the UI-state class, never stored

A filtered list, a resolved language, a total — anything that is a pure function of other state
— is a computed `val` on the `XxxUiState`:

```kotlin
data class TasbihPresetsUiState(
    val defaultPresets: List<TasbihPreset> = emptyList(),
    val customPresets: List<TasbihPreset> = emptyList(),
    val selectedCategory: TasbihCategory? = null,
) {
    val filteredPresets: List<TasbihPreset>
        get() = (defaultPresets + customPresets)
            .let { all -> selectedCategory?.let { c -> all.filter { it.category == c } } ?: all }
}
```

Stored, it has to be refreshed at every site that touches an input, and the sites that forget do
not fail loudly — they leave a filter that is on beside a list that ignores it. Both instances
the sweep found (tasbih categories, hadith chapter search) were exactly that. See AP-9.

**A subtitle that reports state is a pure function, not a `when` inside a composable.**
`presentation/screens/SubtitleSpec.kt` declares the shared contract — a `@StringRes`/`@PluralsRes`
id, typed args (`SubtitleArg.Count`/`Text`/`Resource`), and a nullable `quantity` — plus the one
`@Composable SubtitleSpec?.resolve()` that renders it. Each screen's mapper is an `object` of pure
functions from state to `SubtitleSpec?`: `NotificationHubSubtitles`, `MoreSubtitles`,
`FastingSubtitles`.

Three properties make it worth the indirection:

- **A wrong row is catchable off-device.** Once a subtitle asserts something ("4 of 5 logged
  today"), it can be false, and a screenshot review will not notice. A pure mapper is a JVM test.
- **`null` means the row renders no subtitle at all** — not a dash, not a spinner, not a zero. It
  covers both "has not loaded" and "nothing true to say", which must look identical, because a dash
  reads as a value and a spinner makes a static menu look busy.
- **`quantity` is non-null exactly when `res` is a `plurals`.** `resolve()` switches on it, and
  getting it wrong throws at render time in a locale the author may not read — so the mappers'
  tests assert the invariant rather than trusting call sites. Counts always go through `plurals`;
  Turkish and Malay do not pluralise like English.

Args are a sealed type rather than `List<Any>` because a subtitle can interpolate a *string
resource* (a worship reminder's own translated name), and an `Int` in an untyped arg list is
indistinguishable from a count — a bug that only surfaces as a resource id rendered where a name
belongs.

### 4.2 Domain — use cases

Canonical reference: `domain/usecase/AsmaUlHusnaUseCases.kt`.

- **One file per feature**, named `XxxUseCases.kt`. It contains:
  - a `data class XxxUseCases(...)` wrapper grouping the feature's use cases, and
  - one small class per operation, each `@Inject constructor(private val repository: XxxRepository)`
    with an `operator fun invoke(...)` that delegates to the repository.
- Use cases hold **business logic** (orchestration, filtering, combining). Trivial
  pass-throughs are fine and expected — the wrapper gives the ViewModel a single,
  testable dependency and keeps the repository surface out of the UI.

```kotlin
data class XxxUseCases(
    val getAll: GetAllXxxUseCase,
    val toggleFavorite: ToggleXxxFavoriteUseCase,
)

class GetAllXxxUseCase @Inject constructor(private val repo: XxxRepository) {
    operator fun invoke(): Flow<List<Xxx>> = repo.getAll()
}
```

### 4.3 Domain — repository interfaces & models

- `domain/repository/XxxRepository.kt` is a **pure Kotlin interface** that exposes only
  **domain models** and primitives. It must not import anything from `data` (no `*Entity`,
  no DAO). _(See the Zakat deviation in §9 for the one place this is currently violated.)_
- `domain/model/XxxModels.kt` holds immutable domain models (and enums/value types). These
  are what flows up to the UI.

### 4.4 Data — repository implementations & mapping

Canonical reference: `data/repository/TasbihRepositoryImpl.kt`.

- `XxxRepositoryImpl` is `@Singleton`, `@Inject constructor(private val dao: XxxDao)` (and/or
  DataStore / asset readers), and `: XxxRepository`.
- **Mapping is the impl's job.** Convert with private extension functions
  `XxxEntity.toDomain()` and `Xxx.toEntity()`. For flows of lists use the shared
  `core/util` helper `mapItems { it.toDomain() }`.

```kotlin
@Singleton
class XxxRepositoryImpl @Inject constructor(
    private val dao: XxxDao,
) : XxxRepository {
    override fun getAll(): Flow<List<Xxx>> = dao.getAll().mapItems { it.toDomain() }
    override suspend fun insert(item: Xxx): Long = dao.insert(item.toEntity())
}

private fun XxxEntity.toDomain() = Xxx(/* ... */)
private fun Xxx.toEntity() = XxxEntity(/* ... */)
```

### 4.5 Data — Room

- Single database `NimazDatabase` (`data/local/database/`, in `:core:database`), shipped **pre-populated** from
  `app/src/main/assets/database/nimaz_prepopulated.db` via `.createFromAsset(...)`.
- Entities in `entity/`, DAOs in `dao/`. **Schema changes require a migration** added to the
  `addMigrations(...)` chain in `DatabaseModule` and a bump of the single `NIMAZ_DATABASE_VERSION`
  constant (in `NimazDatabase.kt`, which drives both `@Database(version)` and `SCHEMA_VERSION`).
  Never ship a schema change without a migration (the app relies on the prepackaged DB).

---

## 5. Unidirectional data flow (end-to-end)

```mermaid
sequenceDiagram
    actor U as User
    participant S as Screen (Compose)
    participant V as ViewModel
    participant UC as UseCase
    participant R as Repository Impl
    participant SRC as Room DAO / DataStore
    U->>S: interaction (tap)
    S->>V: onEvent(XxxEvent.Action)
    V->>UC: useCases.action(params)
    UC->>R: repository.action(params)
    R->>SRC: query / write
    SRC-->>R: Entity / Flow<Entity>
    R-->>UC: Domain Model (toDomain)
    UC-->>V: Domain Model / Flow
    V->>V: _state.update { it.copy(...) }
    V-->>S: StateFlow<XxxUiState> emits
    S-->>U: recomposition
```

State flows **down** (immutable `UiState`), events flow **up** (`onEvent`). The UI is a
pure function of state.

---

## 6. Dependency injection (Hilt)

```mermaid
flowchart TD
    APP["NimazApp (@HiltAndroidApp)"]
    SGC["SingletonComponent"]
    DBM["DatabaseModule<br/>@Provides DB + all DAOs"]
    DSM["DataStoreModule<br/>@Provides PreferencesDataStore"]
    RM["RepositoryModule (abstract)<br/>@Binds interface -> impl"]
    UM["UseCaseModule (object)<br/>@Provides XxxUseCases"]
    VMS["@HiltViewModel ViewModels"]
    APP --> SGC
    SGC --> DBM
    SGC --> DSM
    SGC --> RM
    SGC --> UM
    DBM --> RM
    RM --> UM
    UM --> VMS
    DSM --> VMS
    RM --> VMS
```

Conventions:

- **A binding lives in the module that owns the implementation**, not in `:app`. That is the rule
  PR 22 of #551 replaced *"all modules live in `core/di`"* with, and the reason is mechanical: the
  module that has to recompile when an implementation changes is the one that should declare how
  it is bound. Everything still installs into `SingletonComponent` with `@Singleton` — the
  *scoping* did not change, only where the declarations live.

| Module | Declares | Was |
|---|---|---|
| `:core:domain` | `UseCaseModule` (16 `XxxUseCases`, plus `ObserveLocalEventsUseCase` and `ObserveEventCardsUseCase`), `MoreModule`, `TimeBindingsModule` | `:app` |
| `:core:data` | `DataBindingsModule` — 25 repository `@Binds`, including `AnnouncementRepository` and `AiRepository` — and `MonitoringModule` | `:app` |
| `:core:datastore` | `SettingsBindingsModule` — the 15 settings seams — and `DataStoreModule` | `:app` |
| `:core:database` | `DatabaseModule` — both databases and all 24 DAOs | `:app` |
| `:app` | `RepositoryModule` (7), `AiModule`, `LicensesModule`, `AnnouncementModule`, `TimeModule`, `ContentArtifactModule` | — |

`RepositoryModule` was **905 lines**; it is 109. What is left is the seven bindings whose
implementation genuinely cannot leave `:app` — `QuranAudioManager` and its two collaborators,
`ServiceAdhanDownloader`, `WorkManagerWidgetRefresher`, and `PrayerNotificationScheduler` twice.
Each one is pinned by `MainActivity`, the app's `R`, or `BuildConfig` — **not** by being a manifest
entry point, which pins nothing (§2.1).

**`:core:domain` declares Dagger modules and is still the pure layer.** It depends on `hilt-core`,
the JVM half of Hilt: `@InstallIn`, `SingletonComponent`, and Dagger's `@Module`/`@Provides`
transitively, with no Android on the classpath. `androidFreeClasspath` still passes and
`import android.*` is still a compile error there. A module declaration says *where a binding
installs*, which is not an Android fact.

Three things stayed in `:app` for reasons worth knowing:

- **`AnnouncementModule`** reads `BuildConfig` *and* `:core:navigation`'s `announcementRoute`.
  `:core:data` sees neither, and giving it a navigation dependency to tidy a DI file would invert
  the layering this epic exists to fix. It holds **only** what needs them now — `AnnouncementUseCases`
  and the channel labels. Its `AnnouncementRepository` passthrough and the two event-card use cases
  (which need neither) moved to `DataBindingsModule` and `UseCaseModule`, and `AiModule` lost its
  `AiRepository` passthrough the same way: a `@Provides fun x(impl: XImpl): X = impl` in `:app` is
  rule 5 broken in the shape that looks most harmless.
- **`TimeModule`**'s `@Provides` are the three dispatchers (`@IoDispatcher`, `@DefaultDispatcher`,
  `@MainDispatcher`), the `@ApplicationScope` `CoroutineScope` and a `Clock` — always
  **`SystemZoneClock`** (`:core:domain`, `domain/time/`), never `Clock.systemDefaultZone()`, which
  reads the zone once and, bound as a singleton, kept the zone the process started in after the
  phone moved to another one (#696) — qualified by
  annotations declared in `:core:domain` under the `core.common` package (they moved down from
  `:core:common` so a use case could inject `@IoDispatcher`; `:core:common` re-exports
  `:core:domain`, so no import changed). Adding a KSP processor to a module for five JVM values
  costs more build time than the tidiness is worth.
- **`ContentArtifactModule`** is new, and exists only to pass `BuildConfig.CONTENT_ARTIFACT_SHA256`
  across the boundary behind `@InstalledContentArtifact`, so `DatabaseModule` could move. The same
  inversion `IntegrityTokenProvider` uses for the Play Integrity project number.

Unchanged: individual use cases use `@Inject constructor`, so they need no module entry — only the
wrapper is `@Provides`. DAOs are provided one-per-method from the single `NimazDatabase` instance.

**Adding a use-case wrapper:** add a `provideXxxUseCases(repository: XxxRepository): XxxUseCases`
function to `UseCaseModule` **in `:core:domain`**, mirroring `provideAsmaUlHusnaUseCases`.

### 6.1 Monitoring — inject `Telemetry`, do not call the objects

`AppAnalytics` and `CrashReporter` are Kotlin `object`s holding a static `Context`. They no-op
safely when Firebase is absent, so they never *blocked* testing — but a test could never assert
that an action had been logged, and two defects survived exactly that gap: a drop-off funnel that
fired zero times, and a `logFeatureUsed` call on a branch no screen could reach. Both have since
been repaired; the rule below is what stops the next one lasting as long.

The rule is now enforced by **`MonitoringSeamGuardTest`**, which scans every presentation source
root for an invocation of either object. It excludes `:feature:widget`, whose Glance surfaces have
no injection point, and it counts only calls — `AppAnalytics.Feature.QURAN` is a catalog constant
this section *requires*, not a deviation.

**ViewModels and use cases inject `Telemetry`** (`core/monitoring/Telemetry.kt`, in `:core:common`), bound to
`FirebaseTelemetry` in `MonitoringModule`. Tests inject `RecordingTelemetry` and assert on its
`calls`.

```kotlin
@HiltViewModel
class ExampleViewModel @Inject constructor(
    private val exampleUseCases: ExampleUseCases,
    private val telemetry: Telemetry,
) : ViewModel()
```

Device feedback follows the same rule: `CounterFeedback` (`core/feedback/`) is the seam for the
tick a counter makes, so a ViewModel never holds a `Vibrator` or a `ToneGenerator`. Before it
existed, `TasbihViewModel.increment()` — the most-used action in the feature — could not run in a
JVM test at all, which is why its double-tap race shipped.

Report every failure through **`telemetry.failure(domain, type, throwable)`**, which reaches both
channels — the stack trace to Crashlytics, the frequency to analytics — and ignores
`CancellationException`, because a load cancelled by navigating away is not a failure. Calling
`AppAnalytics.*` or `CrashReporter.*` directly from a ViewModel is a deviation; the objects remain
only as the production binding and for callers with no injection point (`NimazApp`, `BootReceiver`,
workers).

**Performance is on the seam too.** It was not, and the omission made the whole channel
unreachable: `PerfMonitor` is a third object, this section forbids calling it, and `Telemetry`
had no performance method — so for every module outside `:app` the rule and the API together
ruled out the only route to a feature the app already pays for. `Telemetry` now carries
`trace(name) { … }` and `traceValue(name, metric, value)`, and `:core:common` adds
`Flow.traceFirstEmission(telemetry, name)` for the load shape this codebase actually has.
`SUBSYSTEMS.md` §9.1 covers which shape to reach for and what each of the sixteen traces
measures; `TraceCatalogueReachabilityTest` fails on a trace nothing starts.

#### Analytics values come from the catalog, never a string literal

`AppAnalytics` names its *events* and *parameters* in `object Event` and `object Param`. It did
not name the **values** — the feature, action, domain and setting each call site passes — and
about 120 of those were typed by hand across the ViewModel layer with no compiler check. The
drift that produced was measurable, not hypothetical: `"khatam"` beside `"khatam_save"` split one
feature's dashboards, `"prayer_times"` beside `"monthly_prayer_times"` split one screen family's,
and one prayer state arrived in `Param.STATUS` under four spellings.

Use `AppAnalytics.Feature.*` and `AppAnalytics.Action.*`:

```kotlin
telemetry.featureUsed(AppAnalytics.Feature.QURAN, AppAnalytics.Action.OPEN_DETAIL)
telemetry.failure(AppAnalytics.Feature.HADITH, "load_chapter", throwable)
```

Two rules the drift teaches:

- **A feature is a product area, not a screen.** A month view of the prayer timetable is
  `Feature.PRAYER_TIMES` with a month-shaped *action*, not a feature of its own — otherwise its
  usage never appears in the feature's funnel.
- **The `type`/`action` dimension must be bounded.** Passing `e.javaClass.simpleName` makes it
  unbounded, so those failures group with nothing and cannot be counted. The exception class
  belongs in the Crashlytics report, where cardinality is the point.

Adding a feature means adding a constant, in the same commit as the call site.

#### "Today" comes from `TodayProvider`, never `LocalDate.now()`

`LocalDate.now()` was called directly at **39 sites across 12 ViewModels**, always at `init`
or collection time, and nothing re-evaluated it. There was no seam to fake in a test and no
notion of "the day changed" anywhere in the layer, so a whole family of defects shipped
together — a Room query bound to a fixed day range forever, a "daily" hadith frozen at the
day it loaded, a month grid built at 23:59 still highlighting yesterday.

Inject **`TodayProvider`** (`domain/time/TodayProvider.kt`, in `:core:domain`) and use whichever half fits:

```kotlin
todayProvider.today()                       // what day is it — fakeable
todayProvider.todayChanges.collect { … }    // …and tell me when that changes
```

`todayChanges` emits immediately and again at each local midnight, so re-arming everything
scoped to today is an ordinary flow collection rather than a check each feature has to
remember to write. Tests use `FakeTodayProvider`, whose `now` a test can move to roll the
date over without waiting for one. A repository flow scoped to "today" follows the same
rule: `PrayerRepository.getTodayPrayerRecords()` is `todayChanges.flatMapLatest { … }`, so it
resolves the day when collected and re-queries at midnight instead of fixing it when built
(#731). The backing `java.time.Clock` is provided by `TimeModule`.

The midnight wait is a coroutine `delay`, and on Android that runs on uptime — it stops while the
phone sleeps, so a screen opened at 22:00 and woken at 07:00 would still think it was yesterday
for two hours (P2). `MainActivity.onStart` therefore calls **`todayProvider.recheck()`** — and so
does `BootReceiver` on a time-zone or clock change, since the date can move with the zone (#696) —
which
wakes every `todayChanges` collector to re-read the date; the flow is `distinctUntilChanged`, so a
recheck on the same day sends nothing. `SystemTodayProviderTest` pins both.

**Guard a rollover on the day you last armed for, not on a cache another path also stamps.**
Home had two midnight checks — the screen's minute ticker (`RefreshPrayerTimes`) and
`todayChanges` — and used to skip the re-arm when `dayTimesDate` already said "today". The
screen's refresh stamps that field, so when it won the race the records, fast and hadith stayed
on yesterday all day (P1). `HomeViewModel` now keeps one `armedForDate`, and every path —
`todayChanges` and the error state's retry — goes through `rollOverTo(today)`. The screen's own
ticker check is gone: `todayChanges` plus `recheck()` on foreground already covers midnight, so a
second detector only added a race to guard against.

Anything scoped to a day takes the date as a **parameter** rather than reading the clock
inside itself — see `domain/usecase/calendar/`, where the grid builders take `today` — so the
same call can be re-issued for the new day.

#### "Now" comes from the injected `Clock`; a domain model never stamps itself

`TodayProvider` answers *what day it is*; nothing answered *what instant it is*, so ViewModels and
the domain read the system clock directly — 26 sites in 15 ViewModels, plus domain models that
stamped themselves on construction (`Khatam.createdAt/updatedAt`, `ZakatCalculation.calculatedAt`,
`CompassData.timestamp` all defaulted to `System.currentTimeMillis()`). Two models built in one
test differed by milliseconds, and no test could assert *what* time was written.

- **`java.time.Clock` is the seam.** `TimeModule` binds `SystemZoneClock`, whose `getZone()` re-reads
  `ZoneId.systemDefault()` on every call; it is the same clock `SystemTodayProvider` reads, so
  "today" and "now" cannot disagree. **Never hold a zone longer than one computation** — not a
  `Clock.systemDefaultZone()` in a singleton (the binding was exactly that until #696, so after a
  time-zone change `today()`, the widgets and Home stayed on the old zone's date until the process
  died), not a `ZoneId.systemDefault()` in a field. Read it per call, as `SystemZoneClock` and
  `PrayerNotificationScheduler`'s `() -> Clock` do; `SystemZoneClockTest` pins it. A ViewModel that stamps
  or measures time injects it and calls `clock.millis()` / `LocalDateTime.now(clock)`. (Those
  ViewModels declare it as a **last, defaulted** constructor parameter, so existing test
  constructions keep compiling — Hilt always passes the bound one; a test that cares passes
  `Clock.fixed(...)`, as `ZakatPersistenceTest` does.)
- **A domain model has no time default.** `Khatam`, `ZakatCalculation`, `CompassData` and Sync's
  `ActivityLogEntry` take the time as a required parameter; `ZakatCalculator.calculate` takes
  `calculatedAt`. Whoever creates one passes the time from its `Clock`.
- **A domain function that needs "now" or "today" takes it as a parameter.** A default of the system
  clock is acceptable (`now: Long = System.currentTimeMillis()`, `HijriDateCalculator.today(…, today
  = LocalDate.now())`) — it is a seam a test can use — but a caller that has a `TodayProvider` or a
  `Clock` passes it. `HijriDateCalculator` was the one that mattered: it read `LocalDate.now()`
  inside, so the Hijri widgets' date could disagree with the Gregorian half they drew from
  `TodayProvider` across midnight, and `daysUntilNextRamadan` answered next year on 1 Ramadan with
  no way to pin a test to that day.

**Detect a regression:** `grep -rnE "System.currentTimeMillis\(\)|(LocalDate|LocalDateTime|LocalTime|Instant)\.now\(\)" core/domain/src/main`
plus every `@HiltViewModel` file — each hit must be a default parameter value.

#### A persisted preference is read from the repository, never off the UI state

A `UiState` field that mirrors a preference is a **cache of it, not the value**. It holds a
compiled-in default until the settings collector's first emission lands, and that emission is
disk-bound — so on a cold open it generally arrives *after* the screen has already asked for
content.

`QuranViewModel` (now `QuranReaderViewModel`) read `_readerState.value.selectedTranslatorId` as the argument to its surah,
juz, page and search queries. Every user whose translation was not `sahih_international` — the
default declared on the state class — got **English first**, then a second full-surah query when
the real preference arrived. A flash and a wasted read on every reader open. Resolve it where it
lives, inside the load:

```kotlin
private suspend fun translatorId(): String = settingsRepository.quranTranslatorId.first()
```

**And then guard the settings collector's first emission**, because it is hydration, not a
change. Comparing it against the state's defaults reports a change that never happened, and the
"invalidate and reload" branch that hangs off that comparison then re-issues a load which already
used the right values. Worse for anything positional: a Mushaf edition change repaginates the
Quran, so a phantom change repaginated a page number *from* an edition the reader was never on.

The same reasoning rules out `stateIn(scope, Eagerly, <empty>)` on a flow that is only collected:
the seed publishes an empty result — with `isLoading = false` — before the database has answered,
which the screen renders as its empty state. Collect the flow.

#### CPU-bound work goes on the injected `@DefaultDispatcher`

`viewModelScope.launch` is `Dispatchers.Main`. `CalendarViewModel`'s year overview did ~365
Hijri conversions plus a filter per day there (each month grid still does ~30). Inject
`@DefaultDispatcher CoroutineDispatcher` (`core/di/TimeModule.kt`) and `withContext` it —
injected rather than `Dispatchers.Default` directly, because a test that substitutes its own
scheduler stays deterministic, and one that does not has nothing for `advanceUntilIdle()` to
wait on.

#### Work that outlives its caller runs on `@ApplicationScope`; no class builds a scope

**`TimeModule.provideApplicationScope` is the only `CoroutineScope(...)` production code
constructs** — `SupervisorJob() + @IoDispatcher`, a singleton. Eight classes used to build their own
(`BootReceiver`, `AppInitializer`, `AdhanDownloadService`, `QuranAudioManager`,
`QuranAudioService`, `WidgetSettingsWatcher`, and the two fire-and-forget widget launches), and
`NearbyConnectionsManager` started a raw `Thread`. Nothing cancelled most of them, and none could
be driven by a test: their tests polled real threads with `Thread.sleep` — 16 sleeps, one a flat
half second — and were slow and flaky in proportion.

The rule, by kind of class:

- **A `@Singleton` or a receiver whose work just has to finish** injects
  `@ApplicationScope scope: CoroutineScope` and launches on it (`AppInitializer`,
  `WidgetSettingsWatcher`, `WidgetDataWatcher`, `NearbyConnectionsManager`; `BootReceiver` by field injection, inside
  its `goAsync()` window).
- **A class that must cancel its own work** — a `Service` in `onDestroy`, the Quran player —
  takes `applicationScope.childScope(dispatcher)` (`core.common.childScope`): a `SupervisorJob`
  parented to the application scope, so cancelling it stops that class's coroutines and nothing
  else. A `Service` builds it `by lazy`, because its fields are injected in `super.onCreate()`.
- **Something Hilt cannot inject** (a Glance widget, `WidgetTickReceiver`) asks
  `WidgetEntryPoint.applicationScope()`.
- **A `withContext` hop** takes an injected `@IoDispatcher` / `@DefaultDispatcher` /
  `@MainDispatcher`, never `Dispatchers.*` inline — `QuranAudioManager`, `AdhanAudioManager`,
  `QaidaLessonAudioStore`, `RescheduleNotificationsUseCase`. The one exception is an `object`
  called from a composable, which has nothing to inject: `ContentShareManager.shareBranded` and
  `TafseerPdfExporter.exportOffMain` take the dispatcher as a **parameter** whose default is
  production's, so a test can still pass its own.

In a test, hand the class a `TestScope` (and the same `StandardTestDispatcher` for its dispatcher
parameters) and call `advanceUntilIdle()`; virtual time means a `withTimeout(9_000)` costs nothing.
A scope injected into a class must **not** be `runTest`'s own: its job would then wait on any
endless collection the class starts. Use `backgroundScope` or a separate `TestScope(dispatcher)`.
`ChildScopeTest` pins the parent/child cancellation contract.

#### A throwable's `message` is a diagnostic, never UI copy

`_state.copy(error = e.message)` is the shortest thing to write and it puts SQLite's own words on
the user's screen: `DuaCategoryScreen` rendered `state.error` directly, so a fault in the content
database surfaced as `SQLiteException: no such table: duas` — in English, whatever the app's
language.

User-facing error text is a **string resource id** on the UI state, resolved by the screen:

```kotlin
data class XxxUiState(
    val isLoading: Boolean = true,
    @StringRes val error: Int? = null,
)
// screen: Text(stringResource(state.error ?: R.string.error_generic))
```

The throwable still goes to `telemetry.failure(...)`, which is the one place its wording earns
its keep. An `error` field that no screen renders is worse than none — see the several this epic
found written and never read — so add the field and the rendering together.

---

## 7. Navigation

Reference: `core/navigation/Routes.kt` and `core/navigation/NavGraph.kt`.

- Routes are a `@Serializable` `sealed interface Route`. `data object` for argument-less
  destinations, `data class` for ones with typed args (e.g.
  `data class QuranReader(val surahNumber: Int, val ayahNumber: Int = 1)`).
- Each route is wired with `composable<Route.X> { backStackEntry -> ... }`; typed args are
  read with `backStackEntry.toRoute<Route.X>()`.
- Bottom navigation is the `BottomNavDestination` enum (Home, Quran, Tasbih, Qibla, More). Its
  `title` is the stable test-tag key; the label the reader sees is a `@StringRes` mapped in
  `NavGraph.kt`'s `bottomNavItems`. Every tab switch pops to **`Route.Home` by name** — never to
  `graph.findStartDestination()`, which is `Onboarding` for a whole first session (NAVIGATION.md §1).
- **Not every `Route` is a full-screen destination.** Some features are tabs/sections inside
  a parent screen. Example: **makeup fasts is a tab inside `FastTrackerScreen`** (driven by
  `FastingEvent.LoadMakeupFasts`), *not* a standalone screen — so `Route.MakeupFasts` is not
  wired in `NavGraph`. Validate how a feature is actually surfaced before adding/removing a
  route. (See §9.)

**Adding a screen:** add the `@Serializable` `Route` entry, add a `composable<Route.X>` in
`NavGraph`, create the screen under `presentation/screens/<feature>/`, and navigate via the
typed route object.

---

## 8. Theming & components

`LearnToPrayScreen` reuses `NimazScreenScaffold`, `NimazCard`, `NimazButton`, `NimazIconButton`,
`NimazBottomSheet`, `ArabicText`, `NimazIcons`, theme typography and adaptive insets. The
illustration is a separate decorative WebP, not a screenshot containing text. **The posture is the
hero:** a teal stage (`LearnPrayArtColors` — the illustrations' own painted ground, so it is teal in
both themes) runs under the status bar and carries back, the Man / Woman choice and the rak‘ah
progress (two halves, the current step in `colorScheme.secondary`). The artwork is sized to its
own 3:2 and its edges faded into the stage with a `DstIn` mask that covers the whole image — an
oval alone leaves the corners and hard edge untouched. The stage needs light status-bar icons in
both themes — see `LightStatusBarIcons` below. **Everything below the stage follows the selected app theme.** On a step, *What
to say* is pinned above one row of controls (an outlined back icon beside the primary action), so
the words are never scrolled out of reach: it previews the step's main recitation — the first
with audio, so the standing step leads with Al-Fatihah rather than the optional opening — with
Listen, and opens every recitation, audio notes and sources in a `NimazBottomSheet`.
A `NimazOptionGroup` (Man / Woman) switches between male and female illustration sets without
changing the lesson position, recitations or sequence. `SavedStateHandle` restores the explicit
illustration choice; it is not a gender inference or a synced profile field. Clothing notes
separate illustration choices from sourced requirements and disputed posture/coverage details.

The khatam list and detail share `KhatamHeroCard` and `KhatamDailyReading`: a single
progress bar, the fixed daily range and one reading action. The active plan is excluded from
secondary list rows and from completed/archived tabs. `KhatamJourneyTrail` now renders a
compact ordered grid, reducing columns at large font scales; it keeps its existing API and
per-juz accessibility labels. `KhatamReadingActivity` renders the domain's seven-day log.
Create/edit continue to share `KhatamFormScreen`, the standard field family, `NimazAccordion`
for notes, and a scaffold bottom-bar save action. `NimazEmptyState.illustration` is an optional
slot; khatam supplies its own artwork without forking the empty-state component.

Khatam's decorative `khatam_book.webp` is a transparent, generated ivory/teal/gold book,
shared between card (64dp) and empty-state (112dp) sizes. It contains no text and has no
accessibility announcement. Source: built-in image generation, 28 September 2026; optimized
to 384px for Android. No remote image dependency or per-theme duplicate is needed.

### 8.0 Accessibility — the obligation

Three rules, and they are obligations rather than suggestions: the app shipped **373
`contentDescription`s and zero `heading()` and zero `stateDescription`** before this section
existed, which is the difference between being *operable* with a screen reader and being
*usable* with one.

1. **A section title is a heading.** `Modifier.semantics { heading() }` is what lets TalkBack's
   heading navigation jump between sections instead of making the user swipe through every
   element in order. Declare it **on the component, not at the call site** — `NimazSectionTitle`,
   `NimazSectionHeader` and the shared top app bar already do, which
   covers 72 call sites and every screen title. A new section-heading component must do the same.
2. **A toggle says what its state means.** `Role.Checkbox` announces "checked" / "not checked",
   which is true and useless — "Fajr, prayed" is the sentence a user needs. Pass
   `stateDescription` (`NimazCheckbox` takes one) whenever the state stands for something in the
   domain rather than for a bare boolean. It is a `stringResource`, always: this text is read
   aloud, so it is translated like any other.
3. **A container that holds text is bounded by `heightIn(min = …)`, not `height(…)`.** Android 14+
   scales fonts to 200% and a fixed-height row clips its second line silently. This matters more
   here than in most apps: the Amiri and Nastaliq faces have taller line boxes than Latin ones at
   the same nominal size. A fixed `height` is still right for things that are not text — an icon
   box, a divider, a fixed-ratio piece of art.

`AccessibilityChecks.enable()` runs on every instrumented UI test (`BaseAppTest`), so a control
with no label and a touch target under 48dp fail the lane we already run. It cannot see rules 1–3
— nothing automatic can — which is why they are written down here.


- **Colors — every literal lives in the `theme/` package, never in a component/screen:**
    - **Tier 1 — `presentation/theme/Palette.kt` (`NimazPalette`):** the source of the brand/semantic
      hues. Hue ramps named `Family + shade` (e.g. `Teal500`, `Stone900`, `Amber500`). Don't
      reference `NimazPalette.*` from screens — it carries no meaning.
    - **Tier 2 — `presentation/theme/Color.kt` (`NimazColors`):** semantic tokens that *reference*
      the palette (primary teal, gold accent, per-prayer colors, semantic statuses, tajweed
      colors, feature sub-objects like `PrayerColors`/`StatusColors`/`QuranColors`/…). Screens read
      these.
    - **Bespoke art sets** (single-use decorative palettes) also live in `theme/`, not in the
      component: `SkyColors` (prayer sky scene), `BeadColors` (tasbih bead materials),
      `GlassColors` (glass-morphism auroras), and `ArtColors.kt` (`CardArtColors`,
      `CompassArtColors`, `NamesArtColors`, `OnboardingArtColors`, `MiscArtColors`, …). They
      reuse `NimazPalette` where a hue already exists.
  - **Light-theme `primary` is Teal 700 (`#0F766E`), not Teal 500** — `onPrimary` (white) on it is
    5.47:1, where Teal 500 gave 2.49:1 and every filled button in the light theme failed WCAG's
    4.5:1. `PrimaryContrastTest` pins both themes' `primary`/`onPrimary` pair; the dark theme keeps
    Teal 400. `NimazColors.Primary` (Teal 500) stays as an accent hue for art and dots.
  - Use `MaterialTheme.colorScheme.*` for themed surfaces, or `NimazColors.*` for brand/semantic
    values. **Never** write a `Color(0xFF…)` literal in a component or screen file — define it in
    the `theme/` package (a `NimazPalette`/`NimazColors` token, or the relevant art object) and
    reference the name. The only permitted `Color(0x…)` calls outside `theme/` are *computed* ARGB
    from runtime values (e.g. `Color(0xFF000000 or rgbLong)`), not static literals.
  - **Surfaces that cannot read the Compose theme** — notifications (`setColor`, a
    `ForegroundColorSpan`) and the PDF exporters' `android.graphics.Canvas` — still take their
    colours from the palette, as ARGB ints via `.toArgb()`: `NimazPalette.Teal600.toArgb()` for
    the brand accent, `PrayerName.color().toArgb()` for a per-prayer notification (the same hues
    as the in-app prayer cards), `NimazColors.Success`/`Warning` for the daily nudge. Both PDF
    exporters draw from one `PdfPalette` (`presentation/theme/PdfPalette.kt`, in `:core:ui`
    because `:feature:prayer` and `:feature:quran` each own an exporter and cannot see each
    other). `grep -rnE "0x[Ff]{2}[0-9A-Fa-f]{6}" app/src/main feature/*/src/main --include=*.kt`
    matches only `@Preview(backgroundColor = …)` values and one ARGB alpha mask.
- **Tajweed rule colours & contrast (issue #294).** `NimazColors.TajweedColors` holds a
  light + dark tone for each of the 24 v3 tajweed rules (consumed by `TajweedParser`; the rule
  order/colour/code live in `TajweedParser.rules`, the single source of truth for the legend,
  while the localized display name + explanation resolve from `R.string.tajweed_rule_<code>_*`
  via `tajweedRuleName`/`tajweedRuleExplanation`, translated into the 5 shipped locales — #294).
  Every colour is held to **≥ 4.5:1 WCAG contrast** against the reader background it renders on
  (`#FAFAFA` light / `#1C1917` dark). `scripts/check_tajweed_contrast.py` reads the hex values
  straight from `Palette.kt`/`Color.kt`, verifies the ratios, and fails CI
  (`tajweed_contrast_check.yml`) on any regression — so this table cannot silently drift
  (regenerate with `--markdown`):

  | Rule | Light | vs #FAFAFA | Dark | vs #1C1917 |
  |---|---|---|---|---|
  | Ghunnah | `#047857` | 5.25:1 | `#34D399` | 9.10:1 |
  | Ikhfa | `#0F766E` | 5.24:1 | `#2DD4BF` | 9.39:1 |
  | Ikhfa Shafawi | `#0E7490` | 5.13:1 | `#22D3EE` | 9.68:1 |
  | Idgham w/ Ghunnah | `#92400E` | 6.79:1 | `#FBBF24` | 10.48:1 |
  | Idgham w/o Ghunnah | `#795548` | 6.28:1 | `#F59E0B` | 8.14:1 |
  | Idgham Shafawi | `#B45309` | 4.81:1 | `#FCD34D` | 12.13:1 |
  | Idgham Mutajanisayn | `#C2410C` | 4.96:1 | `#FB923C` | 7.73:1 |
  | Idgham Mutaqaribayn | `#9A3412` | 7.00:1 | `#FDBA74` | 10.37:1 |
  | Idgham Mutamathilayn | `#78350F` | 8.69:1 | `#FDE68A` | 14.04:1 |
  | Qalqalah Sughra | `#2563EB` | 4.95:1 | `#60A5FA` | 6.88:1 |
  | Qalqalah Kubra | `#1D4ED8` | 6.42:1 | `#93C5FD` | 9.70:1 |
  | Madd Tabee'i | `#E11D48` | 4.50:1 | `#FB7185` | 6.50:1 |
  | Madd Munfasil | `#BE185D` | 5.78:1 | `#F472B6` | 6.60:1 |
  | Madd Muttasil | `#DC2626` | 4.63:1 | `#F87171` | 6.32:1 |
  | Madd 'Aarid | `#9F1239` | 7.68:1 | `#FDA4AF` | 9.25:1 |
  | Madd Lin | `#A21CAF` | 6.06:1 | `#F9A8D4` | 9.64:1 |
  | Madd Lazim | `#B91C1C` | 6.20:1 | `#FCA5A5` | 9.21:1 |
  | Iqlab | `#7C3AED` | 5.46:1 | `#A78BFA` | 6.43:1 |
  | Lam Shamsiyyah | `#4F46E5` | 6.02:1 | `#818CF8` | 5.86:1 |
  | Silent | `#64748B` | 4.56:1 | `#94A3B8` | 6.82:1 |
  | Hamza al-Wasl | `#475569` | 7.26:1 | `#CBD5E1` | 11.78:1 |
  | Waqf sign | `#57534E` | 7.31:1 | `#A8A29E` | 6.93:1 |
  | Tafkhim | `#2E7D32` | 4.91:1 | `#22C55E` | 7.68:1 |
  | Tarqiq | `#9333EA` | 5.16:1 | `#C084FC` | 6.62:1 |  Because all 24 colours must sit in a dark band to clear 4.5:1 against a near-white background,
  same-hue **near-neighbours** (the six madd rules; the five idgham rules) have low pairwise
  contrast (~1.0:1) — they are told apart by position, the in-app legend, and (future work in
  #294) an optional decoration channel / colour-blind-safe mode rather than by hue alone.
- **Arabic-script text never uses a body style.** `OutfitFontFamily` and
  `PlusJakartaSansFontFamily` carry **no Arabic-script glyphs at all**, so a plain
  `Text(arabicString, style = MaterialTheme.typography.bodyLarge)` silently falls back to whatever
  face the device happens to have. Two rules:
    - **Arabic content** (ayah, hadith, dua, surah/juz name, prayer name, Qaida letter) is
      `ArabicText(...)` / `QuranVerseText` / `HadithArabicText` / `DuaArabicText`
      (`components/atoms/ArabicText.kt`), which supply an Arabic face + RTL. The `String`
      `ArabicText` delegates to the `AnnotatedString` one (#742), so the two cannot drift; in
      both, a supplied `style` replaces the Amiri style outright and `size`, `fontWeight` and
      `textAlign` are then ignored (`ArabicTextOverloadParityTest`).
    - **Translation prose** is styled through `TextStyle.asTranslationText(language, fontSize = …)`
      and a short **endonym label** ("اردو") through `TextStyle.asLanguageLabel(language)`, both in
      `theme/Type.kt`. These resolve three things together that call sites kept getting partly
      right: the *face* (Urdu is set in Nastaliq — a system Naskh fallback reads to an Urdu speaker
      roughly the way blackletter reads in English), the *direction* (`TextDirection.Content`, so an
      RTL translation lays out RTL whatever the UI locale is, with `TextAlign.Start` then following
      the resolved direction — no manual flip), and the *leading* (Nastaliq's steep descenders
      collide at Latin leading; the multipliers live in `Type.kt`). This must live in the **style**:
      a `lineHeight` argument on `Text` overrides the style's. The reader, the Mushaf pages, the
      ayah sheet, the Quran-settings preview and the translation picker all route through the same
      helper, so a preview cannot promise a rendering the reader then fails to deliver.
- **Theme entry:** `NimazTheme { ... }` wraps the app in `MainActivity`; it supplies the
  Material 3 color scheme, `NimazTypography`, and shapes, and honors `ThemeMode`. It also
  provides the appearance CompositionLocals (`LocalIsDarkTheme`, `LocalHapticEnabled`,
  `LocalUse24HourFormat`, `LocalShowIslamicPatterns`, and `LocalPatternStyle`). The
  app-wide **decorative ornament** is drawn once at the root by `NimazPatternBackground`
  (the single read site for those two pattern locals); screens show it through by using
  `NimazScreenScaffold` (transparent container) instead of a bare `Scaffold`. The ornament
  style is a first-class user setting — `NimazPatternStyle` (theme package) persisted as the
  `pattern_style` DataStore key, chosen on the Appearance screen via a horizontally-scrolling
  swatch picker whose `NONE` swatch doubles as the off switch. (History: the style was once a
  `compositionLocalOf` default that nothing ever provided, so every screen was stuck on one
  corner-only medallion at ~5% alpha and toggling looked dead — the picker + a raised alpha
  fixed it.)
- **Illustrated onboarding** keeps its fixed dark brand treatment (`NimazColors.OnboardingBgTop`
  floor, `OnboardingArtColors.Ivory` / `Champagne` accents) over the shared
  `MaterialTheme.typography` (Outfit Light titles, Plus Jakarta Sans body, an Amiri Arabic accent
  word per intro page), `AdaptiveSpacing` margins, and `NimazButton` / `NimazIcon` /
  `NimazDivider` controls. Its five pages are Welcome, Prayer Times, Learn to Pray, Progress, and
  Setup. The learning message requires the companion Learn to Pray feature (#643) before release.
  Decorative offline WebP resources belong to `:feature:onboarding` (`drawable-nodpi`); localized
  text, buttons and permission states are never baked into artwork. The four Arabic words are
  repeated unchanged in every locale rather than marked `translatable="false"` —
  `scripts/test_feature_localization.py` requires every `onboarding_` key in all six, as it does
  for the `learn_pray_*_ar` recitations.
  **Layout:** each intro page's art is full-bleed, framed by a per-page horizontal bias so the
  scene's focal point survives the crop, and fades into the floor where the copy sits, anchored
  to the bottom: Arabic word, title, body. No page numbers, labels, example cards or captions.
  One pinned footer holds a `NimazPageIndicator(followDrag = true, glowColor = …)` and a single
  ivory primary action — Continue, crossfading to Let's begin on Setup. The only top control is
  Skip; there is no Back button — the system back gesture steps back a page (and leaves the app
  from the first).
  **Motion:** swipes and Continue share a 420ms eased transition; each page's artwork moves at
  40% of the page's speed (`ART_PARALLAX`), so every page is `clipToBounds()` — unclipped, the
  shifted art paints over its neighbour. The indicator's pill follows the finger continuously.
  A page's copy rises in a 70ms stagger once it settles. Repeated taps cannot skip pages during
  motion. Funnel indices run from 0 through 4 and report settled pages only.
  **Setup (page five)** shows the globe artwork above three hairline rows (location,
  notifications, battery), each with a one-line reason and a text Allow action that disappears
  once granted; a granted row names its result (the detected city when there is one). It is part
  of the pager, not a sheet. **Skip jumps to Setup rather than completing** — setup is what makes
  prayer times and reminders work — and Let's begin is the one way out, whatever was granted.
- **A screen that paints something dark under the status bar in both themes** (the onboarding's
  illustrations, Learn to Pray's posture stage) calls `LightStatusBarIcons()` (`theme/SystemBars.kt`)
  rather than setting the insets controller itself. It re-applies in a `SideEffect` because
  `NimazTheme` resets icon contrast in one on every recomposition, and a remembered effect runs
  before side effects in the same pass — a one-off override loses as soon as the theme
  recomposes (switching theme with the screen open), and the icons go dark on a dark surface.
  **A screen whose dark art only sometimes sits under the bar passes `enabled`**, which follows the
  scroll and hands back the theme's contrast (read from `colorScheme.surface`) once the art has
  gone: Home's sky through `HomeDynamicTopBar` (light until the bar is half solid), Prayer Times'
  sky while its first list item still reaches the bar. Every `SkyColors` zenith is navy or black,
  so in light mode both used to draw dark icons on a dark sky.
- **Home's top bar stages its cross-fade** (`topBarCurves` in `HomeDynamicTopBar.kt`): the bar is
  solid by half-way, the location pill is gone by 40%, and the next-prayer summary arrives only in
  the second half. One shared progress put the pill, the summary and the hero's clock in one band
  at once mid-scroll; `HomeDynamicTopBarProgressTest` holds that the pill and summary never show
  together and the summary never appears over a bar that is not yet solid.
- **The keyboard is the screen's to make room for — the window never moves.** `MainActivity` is
  edge-to-edge and `android:windowSoftInputMode="adjustResize"`. Without that line the mode is
  *unspecified*, and a Compose window (whose one view is not a "scroll container") resolves it to
  **pan**: the whole window slid up under the status bar, taking the top bar with it, while the
  screen's own `imePadding` moved its content a second time — 3.0.160's khatam form, with Save
  floating mid-screen above a white gap. `MainActivitySoftInputModeTest` pins the mode. So a screen
  with a text or number field makes room itself, **once**:
  - with a bottom bar (a Save button): `imePadding()` on the bar only, after
    `navigationBarsPadding()`; the content's scroll area **ends** at the bar (`padding(bottom = …)`
    plus `consumeWindowInsets`), rather than running under it with a bottom `contentPadding` — a
    list that keeps its full height counts the rows behind the bar and keyboard as visible, so the
    focused field is never scrolled up (`KhatamFormScreen`);
  - without one: `.padding(innerPadding).consumeWindowInsets(innerPadding).imePadding()` on the
    scroll container (`AddPresetScreen`, the zakat calculator — which hides its Save/Share bar while
    the keyboard is up — and the settings lists with number fields).
  A field inside a `NimazBottomSheet` or a `Dialog` is in a window of its own and is untouched by
  this. `NimazFieldShell` asks its scroll container for the **whole** field (label, box, helper)
  each time the keyboard's height changes; Compose alone scrolls only the caret into view. Test it
  with `edgeToEdge()` / `sendInsets(imeDp = …)` from `:core:ui`'s test fixtures
  (`testing/compose/FakeWindowInsets.kt`), as `KhatamFormKeyboardTest` does.
- **Every screen's top bar is `NimazTopAppBar` / `NimazBackTopAppBar`** (`organisms/TopAppBar.kt`):
  frosted pills — a round back pill, a title pill (optional subtitle, or `titleLoading` while the
  heading arrives with the content), and an actions pill for anything else. That includes the
  readers (Quran, Tafseer, Qaida), which used Material's raw opaque `TopAppBar`, and screens that
  draw artwork under the status bar (Learn to Pray's stage): the pills sit on whatever is beneath.
  Never pass your own back arrow into `navigationIcon` — that is `NimazBackTopAppBar` written out
  by hand, and six Quran screens had done it. `TopBarConsistencyGuardTest` fails on both. The one
  exception is the Prayer Times sky hero, whose glass pills frost the live sky behind them.
  **An actions pill narrower than one 48dp button is not placed**: a screen that hides its menu
  while there is nothing to act on (Saved with no bookmarks) still passes a lambda, and the empty
  pill drew a 4dp × 48dp sliver at the bar's end that read as a scrollbar thumb (#778,
  `TopAppBarTest`).
- **Every bottom tab uses the same header: the glass-pill `NimazTopAppBar`** (#783). Quran and
  More always did; Tasbih and Qibla had a segmented control and a flat title with a divider, so
  moving between tabs changed the look four times. A tab's title is its tab name
  (`nav_tab_*`) and its actions are `NimazIconButton`s in the actions pill — nothing else goes in
  the bar. A pick-one *mode* for the whole screen is a top-bar icon that shows the current mode
  and opens a `NimazDropdownMenu` of `NimazDropdownChoiceRow`s — the Quran reader's reading mode
  and Tasbih's counter style (Beads/Classic) both do this; a status line (Qibla's location and compass accuracy, `QiblaLocationLine`) sits in
  the content next to what it qualifies — under the turn instruction. Home is the one exception:
  it has its own hero, and its scroll-in bar (`HomeDynamicTopBar`) becomes the same glass pill.
  `TasbihScreenTest` and `QiblaTopBarTest` pin the title as a heading in the bar, Tasbih's
  counter-style dropdown in it, and Qibla's status line below it.
- **Components follow Atomic Design** (`atoms` → `molecules` → `organisms`). Reuse shared
  components (e.g. `NimazCard`, `NimazPrayerRow`, `NimazBackTopAppBar`,
  `NimazEmptyState`, `NimazLoadingState`, `NimazCalendar`) rather than re-rolling generic UI.
  In particular:
    - a full-screen centred spinner is `NimazLoadingState(modifier = Modifier.padding(padding))`,
      **not** an inline `Box(fillMaxSize, Center) { CircularProgressIndicator() }`. A spinner
      standing in for a fixed-size control — a play button while audio buffers, a voice row's
      glyph while it downloads — is `NimazLoadingState(variant = INLINE, spinnerSize = …)` at
      the glyph's own size (24dp, 18dp), so the swap neither shifts the layout nor shrinks the
      control. No file outside `:core:ui` calls `CircularProgressIndicator` or
      `LinearProgressIndicator` any more; the Glance widgets in `:feature:widget` are the one
      exception, because Glance cannot draw Compose UI;
    - a failed load is `NimazErrorState(title = …, kind = NimazErrorKind.X, variant = …)` — **not**
      a bare red `Text` or a hand-rolled icon + `TextButton` column. It mirrors
      `NimazLoadingState`'s `FULLSCREEN`/`SECTION`/`INLINE` variants so a screen can swap
      loading → error without changing layout; the `NimazErrorKind` picks the glyph and
      `NimazTone`, the caller owns the copy, and the whole state is announced as a polite live
      region. Full-screen and section failures are anchored by the *fractured shamsa* — the
      `scallopPath` medallion drawn as a slowly turning broken ring;
    - **the four states are evaluated in one fixed order, in every screen:**
      `isLoading && empty` → `NimazLoadingState`; `error != null` → `NimazErrorState`;
      `empty` → `NimazEmptyState`; else content. Three properties follow, and each one fixes a
      defect the app shipped: **error beats empty**, so a failed load can never be reported as
      "there is nothing here" (`SurahSubjects`/`Passages`/`Background` did exactly that);
      **loading only wins when the screen is bare**, so a failed *refresh* never blanks out
      content someone is reading — that case is a `SECTION`/`INLINE` error or a `NimazBanner`;
      and **all three take the scaffold's `paddingValues`**, because they fill and centre, so
      omitting it centres them against the window and tucks them under the top bar.
    - **a screen-level empty state is centred in the space the list would have filled — never
      left at the top.** `NimazEmptyState` is a card that wraps its content, so on its own it
      sits wherever its parent puts the first child, which was right under the top bar on every
      screen that had one. Two helpers in `components/molecules/NimazEmptyStatePlacement.kt`
      own the placement:
      `NimazEmptyStateContainer(modifier) { NimazEmptyState(…) }` anywhere that is not a lazy
      list — the scaffold content (pass `paddingValues`), or a `Column` below a search field or
      tabs, where it takes the *remaining* height — and scrolls rather than clips when that is
      shorter than the card (landscape, the keyboard up); and
      `nimazEmptyStateItem(listState) { NimazEmptyState(…) }` in place of
      `item { NimazEmptyState(…) }` in a `LazyColumn`. A lazy item has no height constraint to
      centre in, so the helper reads its own offset from `listState.layoutInfo` and fills the
      viewport *below* the items before it: a search field, tabs or a summary card above stay at
      the top and the empty list does not become scrollable; when they leave less room than the
      card needs, it keeps its natural height. Lazy **grids** render the container *instead of*
      the grid when empty (`CatalogList`, `FavouritesScreen`). The card's own design does not
      change — only where it sits. The exception is a small empty state that belongs to one
      section of a screen (inside a card, under one heading among several): that stays a bare
      `NimazEmptyState`, and inside a lazy item it carries an `// empty-state: inline` comment.
      `LazyColumnEmptyStateGuardTest` fails on a bare `NimazEmptyState` in a lazy `item {}`.
      A failing `UiState` carries `error: UiError?`
      (`presentation/viewmodel/UiError.kt`) and never a raw `String`: the copy is a `@StringRes`
      so it is translated, and the exception's text goes in `details`, which the component hides
      behind a toggle. Every user-visible load path passes `onFailure` to `launchSafely` — a
      failure that reaches only telemetry leaves the state saying `isLoading = true` forever.
      `ScreenStateConventionTest` holds all of this, with a backlog that only shrinks;
    - **card separation is chosen by context, never by hand-rolled colours** — three strategies:
      a card sitting on the page background is
      `NimazCard(tone = NimazTone.NEUTRAL, style = NimazCardStyle.ELEVATED)` (the shadow reads in
      both light and dark); a surface nested inside another card or a sheet is
      `NimazCard(style = NimazCardStyle.OUTLINED, …)` with `elevation = 0.dp` (no false height, no
      stacked shadows); a selected item among peers lets the fill carry the selection state. The
      old `NimazSurfaceCard` preset (`surface` fill + 1.dp outline + 0 elevation) is **removed** —
      in light mode `surface` and `background` are near-identical luminance, so those cards barely
      read as cards;
    - a per-prayer accent colour is `prayerName.color()`
      (`presentation/theme/PrayerColorExtensions.kt`), not a local `when (prayerName) { … }`.
    - sharing content (ayah/hadith/dua/bookmark/prayer-times PDF/app-invite/feedback email) goes
      through `ContentShareManager` + `Shareables` in `core/share/` — **never** a hand-built
      `Intent(ACTION_SEND)`/`createChooser` in a screen. See §11 of
      [`SUBSYSTEMS.md`](SUBSYSTEMS.md#11-content-sharing).
    - a horizontal pager is `NimazPager(state = rememberNimazPagerState { count }) { page → … }`
      (`components/atoms/NimazPager.kt`) — a thin wrapper over `HorizontalPager` that exposes the
      reader knobs (`reverseLayout`, `beyondViewportPageCount`, `key`, `contentPadding`,
      `pageSize`) as pass-throughs — **not** a raw `HorizontalPager`/`rememberPagerState`. The
      caller still owns any page⇄ViewModel sync. Paired with it, page dots are the canonical pill
      `NimazPageIndicator(state)` (`components/atoms/NimazPageIndicator.kt`); it is a *page*
      indicator, **not** a progress tracker (for "N of M completed" use `NimazProgressTrack`).
      `followDrag = true` makes the pill track the pager's live offset instead of jumping per page
      (read in layout/draw, so a drag does not recompose), and `glowColor` adds a soft halo —
      onboarding uses both.
    - an icon is `NimazIcon(imageVector, variant = …, size = …)` (`components/atoms/NimazIcon.kt`),
      **not** a raw Material 3 `Icon(...)`. `variant` is a semantic tint role
      (`DEFAULT`=inherits `LocalContentColor`, `MUTED`, `PRIMARY`, `ON_ACCENT`, `ERROR`, `SUCCESS`);
      pass `tint =` to escape it (brand `NimazColors.*` / per-prayer / runtime colours). `type =
      CONTAINED` draws the glyph in a tinted container — the old `ContainedIcon`/`IconBadge` (a
      rounded-square contained icon is the reusable "badge"); `size`/`iconSize`/`containerSize`/
      `cornerRadius` give granular control. Tappable icons stay `NimazIconButton`.
    - a previous/next navigation arrow (readers, the Quran Mushaf page bar, month
      steppers, the calendar header) is `NimazNavArrowButton(direction = NavArrowDirection.PREVIOUS
      | NEXT, onClick, contentDescription, enabled = …, size = …)`
      (`components/atoms/NimazNavArrowButton.kt`), **not** a hand-rolled `Surface`/`IconButton`/
      `FilledTonalIconButton` chevron. It is the single standard prev/next control (a circular
      bordered chevron, `primary` when enabled and dimmed to `outlineVariant` at range ends);
      `direction` is *visual* (which chevron is drawn, auto-mirrored) so RTL surfaces wire the
      left arrow to advance. Default `size` is 48dp; steppers use 44dp. (Issue #227.)
    - a prayer in a list is **`NimazPrayerRow`** (`components/molecules/NimazPrayerRow.kt`). It
      has no `onClick` and no toggle at all, because Prayer Times answers *when* and the prayer
      tracker answers what the reader did about it (§9). A row that looked tappable would promise
      logging the screen does not perform, and a test asserts it never gains one. (The tracking
      `PrayerTimeCard` that once sat beside it on Home lost its last caller and was deleted.)
    - a prayer's **name on screen** is **`localizedPrayerName(type)`** / `prayerNameRes(type)`
      (`foundation/tokens/PrayerVisuals.kt`) — the translated `prayer_*` resource — and never
      `PrayerType.displayName` or `PrayerTimeDisplay.name`, which are the domain's English
      labels (the domain has no resources). Printing them put "Sunrise" on German Home and
      "Fajr" on Turkish Prayer Times, where Turkish says "Sabah". Widgets use the same resources
      through `prayerNameRes` / `prayerShortNameRes`; notifications through
      `NotificationContentHelper.prayerLabel`.
    - a day of prayer times is **`NimazPrayerDayStrip`** (`components/molecules/NimazPrayerDayStrip.kt`):
      a midnight-to-midnight bar painted from the sky palette (`SkyColors`) by the sun's altitude
      — dark at night, light by day, following *that* day's sunrise and sunset — with a tick at
      each prayer, a gold "now" dot on today, and an optional gold outline round the current
      window (`window = from..to`; a start after its end crosses midnight, Isha to the next Fajr,
      and is drawn at both ends). Under it sits one row of the six times, abbreviated
      (`prayerShortNameRes`, "Rise"/"Mgrb") with the clock's am/pm dropped
      (`formatClockCompact`), because six full labels do not fit a 360dp phone. A point marked
      **`changed`** — the latest settings change moved it — is drawn in the accent gold, tick and
      text (`NimazPrayerDayStripDefaults.changedTextColor()` is the legible gold for text on
      either theme). The whole thing is **one spoken sentence** (`clearAndSetSemantics`): the
      caller passes the times and the window as its `contentDescription`. A point may carry a
      **`status`** (`NimazStatusDotSpec`) — the tracker's on time / late / not recorded / upcoming
      — drawn as a `NimazStatusDot` under its time; when no point has one the dot row is not laid
      out, so the strip is unchanged. `showTimes = false` drops the printed times (they stay in the
      spoken description): the Prayer Tracker's rows already print each time directly beneath it. Build points with **`prayerDayPoint(type, at, changed,
      status)`**, which owns the translated full/short names, both clock formats and the day
      fraction (`LocalTime.dayFraction()` in `:core:common`), rather than assembling a
      `NimazPrayerDayPoint` by hand. The Prayer Settings preview, the Prayer Times window card and
      the **Prayer Tracker's day card** are this one component — the tracker's
      `NimazTimelineTrack`/`NimazTimelineNode` (a Fajr-to-Isha hairline with status nodes, a
      second drawing of the same day) was deleted in favour of it. It replaced
      `NimazPrayerDayArc`/`NimazSolarArc`, which carried the same day fractions at 160dp and pushed
      every setting below the fold. The altitude is still `foundation/geometry/SolarArcGeometry.kt`,
      a **pure function** plain JVM tests pin exactly; the strip reads it for colour. Where a tick
      lands, the window's span and the gold of a moved time are pixel claims the semantics tree
      cannot see, so `NimazPrayerDayStripArtTest` draws the strip for real (`@GraphicsMode(NATIVE)`)
      and reads the bitmap. Two rules from the arc it inherits: **a container token is not a
      stroke colour**, and **`NimazTone.NEUTRAL` at `BASE` is `colorScheme.surface`** — see
      `PrayerTimesScreenRenderTest`.
    - a button is `NimazButton(text, onClick, variant = …, size = …, type = …)`
      (`components/atoms/NimazButton.kt`), **not** a raw Material `Button`/`OutlinedButton`/
      `TextButton` and **never** a `Text`/`Box`/`Surface` carrying a `Modifier.clickable`. `variant`
      is the emphasis (`PRIMARY`/`QUIET`/`TEXT`/`DESTRUCTIVE`; the old `FILLED`/`TONAL`/`OUTLINED`
      are deprecated aliases), `size` is `SMALL`/`STANDARD`, `type` is `STANDARD` or `PILL`. A
      `QUIET` button's label is `onSurface`, not `onSurfaceVariant`: the grey one was 4.2:1 on its
      fill and made an enabled button look disabled (`NimazButtonQuietContrastTest`). `leadingIcon`,
      `enabled`, `loading` and `fullWidth` round it out, and `inline = true` makes a `TEXT`
      button a link that sits in a run of text — its label on the same left edge as the text
      above it, where a plain `TEXT` button indents it by its padding, and still 48dp tall
      (`NimazButtonTest`); Statistics' "Still to make up" rows are the reference. Then there is a `colors` override for the rare
      call site whose colour no variant provides (a banner's CTA, say) — not a per-screen restyle. Icon-only buttons are `NimazIconButton`,
      which draws at its `size` but **always reserves a 48dp target in the layout** (U15) — a
      raw `IconButton` reserves 48dp, and Material only *extends* a smaller button's touch area
      into space nobody else claims, so the shared button used to shrink targets it replaced.
    - **a `NimazBanner` shows its title and message in full** — no line cap by default.
      `maxTitleLines`/`maxMessageLines` are for a caller whose space is genuinely fixed, and none
      needs one today: Home's carousel sizes to its tallest page. A two-line cap cut Diagnostics'
      battery note off mid-sentence (`NimazBannerLongTextTest`, at 360dp and 130% text).
    - **a top bar shows at most two action icons** (U22): pass `NimazTopBarActions(listOf(
      NimazMenuAction(label, icon, onClick)))` as the bar's `actions`. Up to two show as icons;
      with more, the first stays an icon and the rest go in the `⋮` `NimazOverflowMenu`
      (`components/organisms/NimazOverflowMenu.kt`, shared with the saved-item cards). Three
      icons squeezed "Duas & Adhkar" to "Dua…" at 360dp. `NimazMenuAction(selected = true)`
      marks the current option when the menu holds a set of choices.
    - **a two-pane screen's empty detail pane shows `NimazDetailPlaceholder(title, icon)`**
      (`components/molecules/NimazDetailPlaceholder.kt`, U12) — "Choose a surah / It opens
      here." — never a blank half. All seven `Adaptive*Screen`s use it in the `contentKey == null`
      arm.
    - **no text below 11sp outside the widgets** (U24) — `TextSizeFloorGuardTest` (`:app`) scans
      every presentation root for a literal `fontSize = N.sp` under 11, with no exceptions — the
      last one, the Quran reader's 7sp khatam ring, is now a `labelLarge` pill (Q13).
    - **a single-line value that may not fit is never silently clipped** (U23): give a
      `maxLines = 1` `Text` an `overflow = TextOverflow.Ellipsis`, and a figure the reader must
      see whole (zakat amounts) uses autosize down to 11sp first — `ZakatSummaryHero`'s
      `FittedLine`, whose tiles may also break after the currency onto a second line.
    - **screen layout tokens** live in `theme/NimazLayout.kt` (U9, U26, U29): every screen's side
      margin is `NimazLayout.ScreenGutter` (16dp; 12dp and 20dp screens used to jump the content
      edge, and `AdaptiveSpacing.screenPadding()` returns it on phones), a scrolling screen's
      list takes `Modifier.nimazContentWidth(AdaptiveSpacing.maxContentWidth())` so a tablet
      centres it at 700/800dp instead of running edge to edge (every settings screen, Prayer
      Times, the prayer and fasting trackers, zakat), and a grid uses `NimazGridCells(
      phoneColumns, maxCellWidth)` rather than `GridCells.Fixed(n)` — the same columns on a
      phone, more on a tablet, no ~600dp tiles. A raw Material `FilterChip` is `NimazFilterChip`. Its
      colours come from `NimazFilterChipDefaults.colors()` — selected is `secondaryContainer` with
      `onSecondaryContainer`, which in the dark theme is now brown ink on amber (6.8:1) rather than
      light amber on amber (1.7:1); `NimazFilterChipContrastTest` holds selected and unselected to
      4.5:1 in both themes.
    - **dialogs** (`NimazDialog`, U7) stop at 560dp (`NimazDialogDefaults.MaxWidth`), scroll their
      body inside the remaining height and wrap their actions in a `FlowRow`, so a long list or a
      large font never pushes Delete off the screen.
    - **`NimazCalendar` follows the app locale** (U10/U11): weekday labels are the locale's short
      standalone names, the grid starts on the locale's first day of week (Monday in de/fr/tr/
      id/ms, Sunday in en-US), the default title is the localised month, and the grid is capped
      at 480dp (`NimazCalendarDefaults.MaxWidth`) and centred, so tablet cells stay ~64dp.
      **A month's summary goes in `headerSubtitleText`** ("3 fasted", drawn under the month name in
      the calendar's own subtitle style), never in a `NimazSectionHeader` stacked above the
      calendar — that gave the fasting tracker two headings per month. `headerSubtitle` (a slot)
      stays for non-text subtitles such as the Islamic calendar's Arabic month names, and wins if
      both are passed. A tracker's month uses `selectionStyle = SelectionStyle.BORDER`: the
      default filled selection beside today's filled cell reads as two near-identical squares in
      dark mode.
      - **Label size comes from `size`, off the `label*` type scale — never `title*`.**
        `SMALL`/`MEDIUM` render `labelLarge` (14.sp) and `LARGE` renders `titleMedium` (16.sp).
        `Type.kt` designates `label*` as the button/tab scale and `title*` as the card-heading
        scale; sizing labels off `title*` had `LARGE` drawing its text at `titleLarge` (22.sp) —
        heading-sized text inside a 56.dp button, which crowded the leading icon and ellipsised
        two-word labels ("Start Reading" on the Surah info screen) on narrow screens. `LARGE`
        stays one step up at 16.sp, which is Material 3's own label size for a 56.dp button.
        Call sites don't pass a style — pick the `size`.
    - a card is `NimazCard(style = NimazCardStyle.FILLED | ELEVATED | OUTLINED | GRADIENT, …)`
      (`components/atoms/NimazCard.kt`), **not** a raw Material 3 `Card`/`ElevatedCard`/
      `OutlinedCard`. It passes through `onClick`/`enabled`/`shape`/`colors`/`elevation`, so
      existing call sites convert by swapping the constructor and adding `style`. Don't set a
      `containerColor` of `MaterialTheme.colorScheme.surfaceContainerHigh` — omit `colors` and let
      the card default stand, picking `tone`/`style` per the separation rule above. Note the
      `OUTLINED` branch renders an `OutlinedCard`, which has no elevation slot — it **silently
      ignores** the `elevation` parameter (see §9 Open).
      - **A tappable card MUST pass its click through `NimazCard(onClick = …)`, never a
        `Modifier.clickable(...)` on the card's outer modifier.** A `.clickable` wrapping a card
        sits *outside* the Material surface, so its ripple/tap-highlight is painted on the
        un-rounded rectangle and shows **sharp corners** instead of following the card's radius.
        `NimazCard(onClick)` routes to Material's `Card(onClick=…)`/`ElevatedCard(onClick=…)`, which
        clips the ripple to the shape and adds `Role.Button`. Reuse `NimazMenuItem` for list rows.
        For the shared `EventCard`/`WorshipEventCard` organisms, pass `onClick`/`onClickLabel`
        (they forward to `NimazCard.onClick`); do not re-add a `.clickable`. `.clickable` stays fine
        on **inner** elements (a `Text`, an icon, a sub-row) — the rule is specifically about making
        a *whole card* the tap target. (Reported as the "sharp tapped-highlight" bug on the Home
        worship cards and the Night Worship hub rows.)
    - a minus/value/plus number control is `NimazNumberStepper(value, onValueChange, variant = …,
      size = …, type = …, presets = …)` (`components/molecules/NimazNumberStepper.kt`), **not** a
      hand-rolled row of `IconButton`s around a `Text`. **The look is one pill**: a fully rounded
      `surfaceContainerHigh` container with an even 6dp inset (`NimazNumberStepperDefaults`), a
      **filled circular `NimazIconButton`** at each end (minus left, plus right,
      `primaryContainer`/`onPrimaryContainer` — at least 4.5:1 in both themes) and the value bold
      and centred between them, with **no dividers** inside. Every size's buttons are **at least
      48dp** — they are the control's touch targets, so `SMALL` no longer means small buttons.
      `variant` is the layout: `INLINE` (a `label` on the left, the pill on the right — the
      settings-row look) or `SPREAD` (the pill at full width — the tasbih target-dial look; `label`
      is not drawn there, but a `unit` is, small under the value — the khatam form's daily target
      reads "Ayahs per day" there, where the unit used to appear nowhere). `size` (`SMALL`/`MEDIUM`/`LARGE`) picks the button
      (`NimazIconButtonSize.LARGE`, `LARGE`, `EXTRA_LARGE`) and the value typography (`titleMedium`,
      `titleLarge`, `headlineSmall`); `type` (`DEFAULT`/`ACCENT`) sets the value colour through
      `NimazNumberStepperDefaults.valueColor(type)` (`ACCENT` = `NimazColors.TasbihColors.Milestone`
      in the dark theme and the darker `MilestoneOnLight`, Amber 800, in the light one — Material
      amber on the light grey pill was 1.5:1; both themes now hold 4.5:1 against the pill). `presets` draws a row of `NimazFilterChip`s under the
      pill (centred in `SPREAD`, end-aligned in `INLINE`, wrapping as a `FlowRow`); the chip equal to
      the value is selected and a tap sets it, clamped. **TalkBack**: the buttons read
      "Decrease <label>" / "Increase <label>" (`cd_decrease_named`/`cd_increase_named`) and are
      disabled at the bounds, and the value is a polite live region so a step is announced — a
      `labelContent` row passes `accessibilityLabel` so its buttons are named too (the prayer offset
      sheet's six steppers). **Hold to repeat** watches the button's own presses through
      `NimazIconButton(interactionSource = …)`, so the button keeps the design system's ripple,
      role and disabled state. `labelContent` replaces the text label with composed content (a name
      over a supporting line) that takes the width the pill leaves — wrapping an `INLINE` stepper in
      your own `Row` squeezes the label to nothing, because the stepper fills its width. A plain
      `label` takes that same leftover width and wraps in it **between words only**: when the pill
      leaves less room than the label's longest word (360dp at font scale 1.3, a German compound),
      the label takes the full width and the pill moves to its own line under it, still at the end
      — the alternative was "Timin / g". `NimazNumberStepperPillTest` pins both, and that at 360dp
      and font scale 1.3 neither the label nor the pill is clipped. `rowPadding` is the INLINE
      row's inset (`NimazNumberStepperDefaults.InlineRowPadding`, 16dp sides); a host that already
      insets its body — a `NimazAccordion` — passes `PaddingValues(vertical = …)`. The value field is
      **measured** to the widest value it can show (the current value and the formatted
      `minValue`/`maxValue`), within the size preset's `minFieldWidth`..`maxFieldWidth` — a text
      field otherwise takes every pixel a row offers, and its intrinsic width leaves out the
      decoration's padding, which clipped "+200" to "+2". It sits straight on the pill's fill and
      only draws a primary outline while it is being typed into. The default formatter signs
      positives (`+3`) **only on a signed range** (`minValue < 0`, e.g. the Hijri offset or a prayer
      adjustment); a count reads `200`. An `INLINE` stepper already carries the row's 16dp inset —
      do not add another round it. `SMALL`'s 56dp value floor is what lines up a column of
      steppers whose values differ in width (the prayer offset sheet's "0" and "-30"). `minValue`/`maxValue`/`step`/`formatValue` clamp and format. It
      absorbed the old tasbih `TargetStepper`/`TargetCountStepper`.
    - a boolean check-toggle is `NimazCheckbox(checked, onCheckedChange, variant = …, size = …,
      type = …)` (`components/atoms/NimazCheckbox.kt`), **not** a hand-built `Box`/`Surface` with a
      `.border(...)` that shows an `Icon(Icons.Default.Check)` when selected. `variant` is the
      semantic colour role (`DEFAULT`/`PRIMARY` = `primary`, `SUCCESS` = `NimazColors.Success` for
      completion, `ERROR`); `size` (`SMALL`/`MEDIUM`/`LARGE`) sets the box/check/stroke/corner
      preset; `type` is `SQUARE` (rounded Material-style) or `CIRCLE` (the prayer/fast-completion
      look). Pass `onCheckedChange = null` for a **display-only indicator** (no click semantics) —
      the drop-in for selected-card/list rows where the parent owns the click; `tint =` escapes the
      variant. **Not** for `Switch` (on/off settings) or genuine single-choice `RadioButton` pickers
      — those stay as-is. It centralised the prayer/fast trackers, the settings/Quran pickers and
      the dropdown/list selection check indicators.
    - **anything you type into is `NimazTextField`** (`components/molecules/NimazTextField.kt`),
      **never** a Material `TextField`/`OutlinedTextField`/`BasicTextField`. The app had a
      dropdown field and an amount field but no *text* field, so twelve call sites reached for
      `OutlinedTextField` and each settled the same questions differently — `AddPresetScreen`
      hand-set a 14dp radius on four fields and styled the Arabic one inline with a `textStyle`
      *and* an `OutlinedTextFieldDefaults.colors` block; `KhatamFormScreen` put a notched-border
      floating-label field directly above a label-above-an-outlined-card `NimazDropdownField`;
      three sites set `isError` with no message to explain it. The whole family now shares one
      chassis, `NimazFieldShell` (`components/molecules/NimazFieldShell.kt`):
      - **Geometry** comes from the shell, never from a variant or a call site: label above at
        `bodyLarge`/Medium with an 8dp gap, an outlined `NimazCard` at 14dp with a 1.5dp border
        and 14/12 padding, one helper/error line beneath. `NimazFieldDensity.COMPACT` (12dp,
        12/10, ~42dp tall) is the single exception, for a field that sits *beside* a label
        rather than under one — the Zakat asset rows.
      - **`variant`** (`NimazFieldVariant`) chooses typeface, direction, alignment and keyboard
        only: `TEXT`, `ARABIC` (Amiri 22sp, RTL, right-aligned, `colorScheme.secondary`),
        `NUMERIC` (tabular, semi-bold, right-aligned, decimal keyboard), `NOTE` (multi-line, no
        clear button). There is **no variant per feature** — a khatam name, a preset name and a
        fasting reason are all `TEXT`.
      - **There is no `shape`, no `colors`, no `textStyle` and no `keyboardOptions` parameter**,
        and that absence is the point. If a call site needs one, the variant list is missing a
        member and the fix belongs there. `MaterialTextFieldGuardTest` fails the build both on a
        raw Material primitive outside the family and on one of those parameters reappearing.
      - **`error` is a message, not a boolean.** Errors appear on **blur or submit, never on the
        first keystroke**: pass `validator` for the per-field rule (run when focus leaves, then
        on every keystroke while an error is showing, so it clears as it is fixed) and `error`
        for a message the screen decided; `error` wins. An error *replaces* the helper on the
        same line, so nothing below the field moves.
      - **`maxLength` marks, it does not truncate** — the counter turns red and the border with
        it, and the value keeps every character. Cutting off what somebody typed is worse than
        letting them cut it.
      - **`NimazAmountField(value: Double, onValueChange: (Double) -> Unit, …)`**
        (`components/molecules/NimazAmountInput.kt`) is the money/weight member, and it owns the
        text↔`Double` binding that `ZakatCalculatorScreen` and `ZakatSettingsScreen` each kept a
        private copy of. `prefix`/`suffix` replace `currencySymbol`/`unitSuffix`, which were the
        same parameter written twice. It edits the number **ungrouped** and draws the thousands
        commas through a `VisualTransformation` (`AmountGrouping`, passed via `NimazTextField`'s
        `visualTransformation`): with the commas in the text the caret lagged a character behind
        and 12345 typed as 12354. A comma the person types — a German/French/Turkish decimal key —
        is read as the decimal point (`acceptAmountInput`, C5), so "12,50" is 12.5, not 1250.
        Arabic-Indic and Extended Arabic-Indic digits (`٠-٩`, `۰-۹`) and the Arabic decimal
        separator `٫` are folded to ASCII as they are typed (#720), so an Arabic or Urdu keypad's
        figure is shown and counted rather than shown and parsed as zero.
      - **Search is `NimazSearchBar`** (`components/organisms/NimazSearchBar.kt`) — the same
        outlined shell plus the clear button, focus border, loading slot and Ask pill. A
        screen-local "search field" built from anything else is the bug this replaced.
      - `NimazFieldLabel(text, required = …, optionalLabel = …)` is public for the one case the
        shell cannot cover: a **control that answers a form question without being a text
        input** — Khatam's deadline button, its reminder switch, the make-up-fast status chips.
        Use it rather than a screen-local `FieldLabel`, which is how those rows ended up at
        `labelMedium`/SemiBold/onSurfaceVariant above fields labelled `bodyLarge`/Medium/onSurface.
    - a **choose-one / act** surface picks by list shape, **never** a raw Material
      `DropdownMenu`/`ExposedDropdownMenuBox`/`DropdownMenuItem`. The whole anchored-dropdown system
      lives in one file, `components/molecules/NimazDropdown.kt`. The rule:
      - **a form field** → `NimazDropdownField(items, selected, onSelected, …)` — a filled
        trigger showing the value that opens a `NimazListPicker` sheet of choice cards. It no
        longer drops an anchored menu: that menu was its own look for a choice (a teal pill with a
        round tick) and could not carry a subtitle or a font sample at a large font size. The
        Mushaf layout, the three Arabic-font fields (each name in its own face, via
        `NimazDropdownItem.textFontFamily` → `NimazPickerItem.titleFontFamily`) and the khatam pace
        all open it.
      - **a settings value, long / searchable / grouped list** → the modal
        `NimazListPicker(title, items, selected, onSelected, onDismiss, searchable = …)`
        (`components/organisms/NimazListPicker.kt`), opened from a `NimazSettingsItem` that shows
        the current value (the prayer-settings pattern). The options are **stacked choice cards**:
        a `NimazChoiceList` per section (`NimazPickerItem.group` is the section's label, shown
        above it in the accent), one `NimazChoiceCard(level = RAISED)` per option — a BASE card is
        `surface`, the sheet's own colour. The chosen card's tint is light enough that the
        `trailingContent` (today's time under each option) a reader compares options by stays
        readable on it. `intro` is a line under the title;
        `onHowItWorks` adds a **"How it works"** link that **closes the picker and hands over to
        the caller** — the three prayer sheets open `Route.PrayerTimesHelp(section)` ("How prayer
        times work", `PrayerTimesHelpScreen` in `:feature:settings`) at their own section, through
        the screen's `onOpenHelp` callback. **Never a second sheet stacked on the picker.** That
        screen is the only place the four `prayer_settings_*` illustrations appear, and every
        number on it is read from code — the Fajr/Isha angle table from adhan2's parameters
        (`methodTwilight`, pinned by `MethodTwilightTest`), the high-latitude shares from
        `highLatitudeNightShare`, today's Asr from `prayerPreview`. A tap selects **and
        closes** — the method, Asr and high-latitude sheets all behave the same now. The one
        caller that keeps `autoDismiss = false` is the adhan voice picker, where a reader auditions
        several voices before settling; there every tap applies at once, so it passes `onCancel`
        to restore the voice the sheet opened with.
      - **a pick-one value in a popup menu** (a filter, a sort order, the reader's view mode) →
        `NimazDropdownChoiceRow(text, selected, onClick, …)`s inside a `NimazDropdownChoiceList`
        in a `NimazDropdownMenu`: a compact `NimazChoiceCard`, the same card and mark with tighter
        padding, and one selectable group so TalkBack counts the options.
      - **action / overflow menu** (icon-triggered commands, not a value) → `NimazDropdownMenu(expanded,
        onDismissRequest) { … }` of `NimazDropdownRow(text, onClick, leadingIcon = …, destructive = …)`
        rows — `destructive` for an irreversible command. `NimazDropdownRow` is **action-only**;
        it used to take `selected` and fill with `primaryContainer`. A `NimazMenuAction` with a
        non-null `selected` renders as a choice row inside `NimazOverflowMenu`.
      Menus render on one popover surface via `NimazDropdownDefaults` (16dp
      `surface` card, tonal elevation, faint outline — **not** Material's heavy drop-shadow menu).
      `NimazDropdownField`'s trigger is drawn on the shared `NimazFieldShell` (the shell's
      geometry came from it), so it takes `label`/`required`/`helper`/`error` like every other
      field. One behaviour changed on the way in: the border used to go primary whenever a value
      was *set*, and is now primary only while its sheet is open — in a form of eight completed
      fields, eight primary boxes stop the colour meaning "you are here", and a value going from
      muted placeholder to full ink already says the field is filled.
      variant. **Not** for on/off toggles (use `NimazSwitch`) or genuine single-choice `RadioButton`
      pickers (those stay as-is). It centralised the prayer/fast trackers, the settings/Quran pickers
      and the dropdown/list selection check indicators.
    - a **labelled slider inside a settings group** (title + live value + track) is
      `NimazSettingsSlider(title, valueLabel, value, onValueChange, valueRange, …)`
      (`components/molecules/NimazSettingsSlider.kt`), **not** a hand-built
      `Column { Row { Text; Text }; Slider }`. That shape had been written out five times (Quran /
      Dua / Hadith Arabic size, Dua / Hadith translation size), each carrying its own copy of the
      `SliderDefaults.colors(…)` triple, and they had already drifted on padding. Pass
      `contentDescription` — the title `Text` is a sibling node, not the slider's label, so without
      it TalkBack announces only a bare percentage. A slider with **no label row** — the Qur'an
      player's scrubber — is the atom underneath it, `NimazSlider(value, onValueChange, modifier,
      valueRange, steps, enabled, onValueChangeFinished, contentDescription)`
      (`components/atoms/NimazSlider.kt`), never a raw Material `Slider`: commit a seek in
      `onValueChangeFinished`, not on every frame of the drag. Both draw with
      `NimazSliderDefaults.colors()`.
    - a **toggling settings row** is the `NimazSettingsItem(title, checked, onCheckedChange, …)`
      overload; the other overload (`onClick`, `showArrow`, `trailingContent`) has no `checked`
      at all. They were one signature with `checked: Boolean?` and `onCheckedChange: …?`, so a
      row could be given one without the other and the component forced both with `!!`. The
      same rule shaped `PrayerSkyScene(navigation = PrayerSkyNavigation(locationName, onBack,
      onSettings, onLocationClick, trailingAction))`: values that are only meaningful together
      travel as one nullable value, never as parallel nullable parameters.
    - **every pick-one list is a stack of `NimazChoiceCard`s** (`components/molecules/NimazChoiceCard.kt`),
      in a `NimazChoiceList` — never a `NimazMenuGroup` of rows, a filled row, a hand-drawn accent
      name and tick, or a bordered card of the screen's own. One card per choice, 4dp apart, no
      group background and no dividers: 14dp corners, the card surface for its `level`
      (`BASE` on a screen, `RAISED` on a sheet or a menu), a 1dp edge (`outlineVariant`; on a
      raised card `onSurface` at 14%, because dark `surfaceContainer` *is* `outlineVariant`), and a
      24dp `NimazChoiceMark` at the end — an empty 2dp `onSurfaceVariant` ring, or a filled `primary` circle with an
      `onPrimary` tick. The chosen card gets a 2dp `primary` edge, `primary` at 12% composited
      **opaque** over the card colour (`NimazChoiceDefaults.selectedContainerColor` — a
      translucent container lets a card's shadow show through), and a SemiBold title; nothing
      changes size between the states. Slots: a leading `icon` (a 40dp rounded-12 square that
      turns `primary` when chosen) or `leading` content (a flag, a language code, a reciter's
      monogram), a `subtitle`, `supporting` content (a dhikr's Arabic), and `trailing` content
      before the mark (Fajr/Isha times, a play button, a threshold) that moves under the text
      rather than squeezing the title. Each card is a `Role.RadioButton` with its selected
      state, built on `NimazCard(onClick)` so the ripple keeps the card's shape; the list is a
      `selectableGroup` with `collectionInfo` and each card reports its position, so TalkBack
      says "Dark, selected, 3 of 3". `adaptiveColumns = true` lays a full-screen list two to a
      row once the **list** is 600dp wide (language, translation, reciter, choose dhikr). Used by
      `NimazListPicker`, `NimazDropdownField`'s sheet, the popup menus' `NimazDropdownChoiceRow`,
      Language, Translation, Reciter (`VoiceOptionCard`), Location, Choose dhikr, the theme
      (Follow device / Light / Dark), the nisab basis and the fasting exemption reasons ("Why
      exempt?", RAISED on its sheet, which opens fully so seven cards never push Save off a
      phone). A choice made **by eye** — a background
      pattern, a bead design, a tafseer highlight colour — stays a picture in a row or grid as a
      `NimazChoiceTile`: the same 2dp `primary` outline and the filled mark as a corner badge on
      the chosen one, the whole tile the tap target, its name under it (a translated string, so a
      swatch is never read out as a bare hex or as nothing). A row of tiles whose names vary in
      length (the highlight colours, in five languages) gives each tile its name's width and
      wraps (`FlowRow`, `widthIn(min)` + `width(IntrinsicSize.Max)`) rather than equal shares,
      which ellipsize the longer names on a narrow phone. Chips and segmented controls are not pick-one lists in this sense
      and keep their own look.
    - **`NimazMenuItem(…, selected = true)` is for navigation, not choosing** — the destination
      you are already on in a list-detail pane: it fills with the accent container, swaps the
      chevron for a check and reports `selected`. A list where the reader picks a value is a
      `NimazChoiceList`. `subtitleStyle` exists for rows whose subtitle is a **non-Latin
      endonym** — see the typography bullet below. (`NimazMenuSelectionStyle` and
      `selectionRole`, the two earlier ways a menu row showed a choice, were removed with the
      choice card.) `onClick = null` makes a **display row** — no click action, no chevron — for a
      list where only some rows lead anywhere (the fasting tracker's coming-up list: a day that
      has arrived selects it, a day still ahead is a reminder).
    - a `NimazMenuItem`'s **`trailing` content (a status badge, a count) never squeezes the
      title into a mid-word break.** The title has priority for width; when its longest word and
      the trailing content cannot share a line, the trailing content moves under the title.
      Moving beats shrinking, because the badge is usually the row's answer. Diagnostics at
      360dp and 130% text drew "optimisatio / n" beside "Restricted" (`NimazMenuItemTrailingWrapTest`).
    - a **scrollbar** is **`NimazScrollbarBox`** (`components/molecules/NimazScrollbar.kt`), which
      wraps the scrolling content and overlays a themed Rail (`:core:rail`) thumb on its end edge.
      It takes the same `LazyListState`, `LazyGridState` or `ScrollState` the content scrolls with.
      `NimazScrollbarVariant.FastScroll` plus a `NimazScrollbarLabel` is for long, index-like lists
      (the surah list); `Standard` is for everything else. Its colours come from the theme, so a
      screen never passes one, and no screen imports `com.arshadshah.rail` directly.
      Every variant has a 48 dp touch strip, and TalkBack announces Rail's translated
      "Vertical scrollbar" unless the screen passes `contentDescription`. On a lazy list the
      thumb's length is an estimate: Rail remembers every item it has laid out and moves the
      thumb by what the content actually moved. Sections of mixed heights and sticky headers
      therefore refine it gradually instead of making it resize or jump, and it is exact at both
      ends. To take a newer Rail,
      replace `core/rail/src/main` with upstream's `rail/src/main` and update `RAIL_VERSION`.
      **Every vertically scrolling screen wears one.** A new `LazyColumn`, uniform-span
      `LazyVerticalGrid` or `verticalScroll` column that fills a screen or pane goes inside a
      `NimazScrollbarBox`; the box takes the layout modifiers (size, weight, scaffold padding) and
      the list keeps `fillMaxSize()`, its test tag and its horizontal padding, so the thumb sits
      on the screen edge. The deliberate exceptions: wheel pickers (`NimazListPicker`,
      `NimazTimePicker`), Mushaf pages (a page fits the viewport), lists nested inside another
      scrolling list, the A–Z Topics index (its letter rail owns that edge) and short bottom-sheet
      grids.
    - a **row of actions on a reader** — the Hadith, Dua and Tafseer bars, the hadith
      collection card, the Quran verse popup and Tasbih's Reset / Sound / Vibration — is
      **`NimazActionPill`** holding
      **`NimazPillActionButton`**s (`components/atoms/NimazActionPill.kt`), never a hand-made
      `Row` of `IconButton`s. The pill is a `surfaceContainerHigh` capsule with a 1dp
      `outlineVariant` border and the **same padding on all four sides**: `NimazPillSize.REGULAR`
      is 48dp buttons 4dp apart inside 6dp (a 60dp pill, the height `NimazReaderBottomBar` draws
      its arrows at), `COMPACT` is 44dp inside 4dp for the foot of a card. A button that is
      **on** is a filled circle — `primary`, or the caller's `activeColor` — with an icon
      `NimazPillDefaults.activeContentColor` picks to reach 4.5:1 on it; tinting only the icon, as
      it used to, made "on" a matter of spotting a slightly different grey. Pass `toggle = true`
      for an on/off action and TalkBack hears a switch that is "On" or "Off". A destructive action
      (Reset) is `NimazPillActionStyle.DESTRUCTIVE`: error-coloured, never filled. **There is no
      divider inside the pill** — the owner ruled them out; colour sets Reset apart.
      A reader that pages puts the pill in **`NimazReaderBottomBar`** (molecule): prev/next
      `NimazNavArrowButton`s at the pill's 60dp height on its centre line, and the position
      beneath as **"current / total" text in every reader** — the dots short pagers used to get
      said "where am I" differently from the Hadith counter. A disabled arrow is the enabled
      drawing at 0.38, not a fainter `outlineVariant` one that all but vanished on the dark theme.
      `canGoPrevious`/`canGoNext`/`indicator` exist for a reader whose arrows mean more than one
      page, as Tafseer's do.
    - every other hairline is **`NimazDivider(color, thickness, alpha)`**, and the vertical
      one — the Mushaf spread's spine, the rule between two stats — is
      **`NimazVerticalDivider(…)`** with the same parameters (`components/atoms/NimazDivider.kt`).
      Never Material's `HorizontalDivider`/`VerticalDivider`: none remains outside `:core:ui`.
      `alpha` **replaces** the colour's own alpha, so a faint line is `NimazDivider(alpha = 0.4f)`,
      not `NimazDivider(color = outlineVariant.copy(alpha = 0.4f))` — the latter draws at full
      strength;
    - the line between two rows of a `NimazMenuGroup` is **`NimazMenuDivider()`**
      (`components/molecules/NimazMenuItem.kt`), **never** a hand-written `NimazDivider` with its
      own padding and alpha. The same hairline had been spelled out at ~55 call sites in three
      different ways — `NimazDivider(Modifier.padding(start = 56.dp), alpha = 0.5f)` in More and
      Settings, `NimazDivider(Modifier.padding(horizontal = 16.dp))` at full strength in the
      Qur'an/prayer settings, and nothing at all on the Qur'an home — so four rows that behave
      identically were separated three different ways or not separated at all. Two shapes, both
      measured from `NimazMenuDefaults`: the default `inset = true` starts the line where the
      row's **text** starts — padding, 40dp icon well and gap (`RowDividerInset`, 72dp) — for a
      group of icon rows, and `inset = false` insets it
      symmetrically (`SectionDividerInset`, 16dp) between blocks that have no icon column — a
      slider, a dropdown, a section of prose. A group of one row takes none; a group of two or
      more takes one between each pair, including where a row is drawn conditionally (guard the
      divider on what precedes it, as `SurahInfoSheet` does). **Its colour follows the group:**
      `outlineVariant` on a default group, but on a `NimazMenuGroup(level = RAISED)` (a group on
      a sheet) `onSurface` at `NimazMenuDefaults.RaisedDividerAlpha` — the raised fill,
      `surfaceContainer`, *is* `outlineVariant` in dark theme, so the line vanished on the shared
      picker and "Adjust by minutes". The group passes its level down in a CompositionLocal;
      callers change nothing (`NimazMenuDividerRaisedTest`).
    - **`NimazMenuItem` and `NimazSettingsItem` are one row geometry** (`NimazMenuDefaults`:
      16dp side / 14dp vertical padding, 56dp minimum height, the same 40dp `NimazIconWell`, 16dp
      to the text), so the two mix in one card without a step in height or text start. A
      disabled row keeps its transparent container and dims its content to 0.38 — `NimazCard`'s
      disabled colours are its own container and dimmed content, never Material's grey block. A
      navigation `NimazMenuItem` reports `selected` only when it *is* selected; pick-one lists are
      `NimazChoiceCard`s (above), which report both states. A leading element that is
      not an icon (a language code) goes in `leadingContent`, in the same 40dp column. A long
      subtitle is capped with **`subtitleMaxLines`** and ends in "…" at the row's real width —
      never `text.take(80) + "…"`, which cut mid-word on a phone and early on a tablet (U25).
    - **a jump into system settings goes through `SystemSettingsIntents` +
      `launchFirstAvailable`** (`presentation/foundation/`) — battery optimisation, the app's
      notification settings — each with fallbacks ending at the app-details page, because not
      every device has every settings screen and an unhandled intent is
      `ActivityNotFoundException`, a crash on the onboarding permission page.
    - **every directional glyph comes from `NimazIcons`** (`components/atoms/NimazIcons.kt`) —
      `Forward` (row disclosure, and the rotated expander chevron), `Back`, `Previous`/`Next`
      (stepping a sequence), `Expand`/`Collapse` — **never** a `Icons.*.ArrowForward` /
      `ChevronRight` / `ArrowForwardIos` / `KeyboardArrowRight` picked per call site. "This row
      opens something" used to be drawn four ways: `ArrowForward` on the Qur'an home rows and the
      browse jump card, `KeyboardArrowRight` on every settings row, `ChevronRight` on the prayer
      card, `ArrowForwardIos` in Help — so the same affordance on two screens did not look like
      the same affordance. All the reading-order glyphs are auto-mirrored, so an RTL locale flips
      them without a call site knowing. Prefer `NimazNavArrowButton` over drawing `Previous`/`Next`
      directly.
    - an on/off toggle is `NimazSwitch(checked, onCheckedChange, variant = …)`
      (`components/atoms/NimazSwitch.kt`), **not** a raw Material 3 `Switch`. It wraps Material's
      `Switch` (keeping the drag gesture, `Role.Switch` semantics and thumb animation) and bakes in
      the house look from the original enhanced switch: a brand-tinted checked track with a light
      thumb + check glyph, and a clearly contrasted outlined pill (raised thumb on a `surface` track)
      when off. Only the **disabled** colours are left to `SwitchDefaults` (the old hand-styled
      switch hard-coded every disabled colour to `surface`, so it vanished when disabled —
      `NimazSwitch` fixes that). `variant` is the checked-track colour role (`DEFAULT`/`PRIMARY` =
      `primary`, `SUCCESS`, `ERROR`); `trackTint =` escapes it, `thumbIcon = null` drops the glyph.
      Pass `onCheckedChange = null` when an enclosing row owns the toggle (the
      `NimazSettingsItem` pattern — the row is `Modifier.toggleable(role = Role.Switch)`, so
      TalkBack hears one switch that says on or off, and the switch just renders state with its
      own semantics cleared; `enabled = false` disables the row's toggle too). It centralised
      the settings/notification toggles, the tasbih left-handed switch and the calendar preview.
    - **choosing a value** — a prayer's status, a fast, repeat and speed, a tafseer source, the
      Learn to Pray figure — is `NimazOptionGroup(options = listOf(NimazOption(label, icon,
      selectedTone, selectedColor)), selectedIndex, onSelect, size = …, width = …)`
      (`components/atoms/NimazOptionGroup.kt`): connected buttons, neutral until chosen, the chosen
      one **filled** in its own colour — teal by default, success green, warning amber, or a
      domain colour such as the qada purple through `selectedColor` — so the colour also says what
      was picked. **Tabs vs options is the owner's rule (#830): switching which content is shown is
      the segmented control below; picking a value is the option group.** Before it the two looked
      identical. `OptionGroupGuardTest` keeps the six value-picking files on it (§8, "Adopted so
      far").
    - **switching a tab** — a mutually-exclusive inset row of cells that changes which content is
      shown — is
      `NimazSegmentedControl(options = listOf(NimazSegmentedOption(label, icon, selectedTone)),
      selectedIndex, onSelect, size = …, width = …, purpose = …)`
      (`components/atoms/NimazSegmentedControl.kt`). It is the **only** one; `NimazPillTabs` and
      the redesign's `NimazSegmentedTabs` were both folded into it (§8.3). Two axes carry the
      difference the three components used to encode by being three components: `purpose` picks the
      semantics (`VALUE` → `Role.RadioButton`, `VIEW` → `Role.Tab`), and `width` picks the layout
      (`FILL` → equal shares of the row, `WRAP` → each cell sized to its label, for a control
      sharing a row or scrolling horizontally). Each cell owns the tone it takes when selected (a
      fasting day wants green for "fasted" and amber for "exempt"); plain labels go through
      `listOf("A", "B").asSegments()`; a cell whose selected colour no tone gives (the qada
      purple) passes `selectedColor`. `selectedIndex` is **nullable** — "nothing chosen yet" is a
      real state that a `NimazSwitch` cannot express, which is why it replaced one on the fasting
      screen — and an index outside the list selects nothing too, rather than crashing. `onSelect`
      fires even for the already-selected cell so a caller can implement tap-to-clear; a control
      cannot know whether clearing is legal, so it does not decide.
    - a **determinate progress bar** is `NimazProgressTrack(progress, tone = …, size = …,
      gradient = …)` (`components/atoms/NimazProgressTrack.kt`), **not** a raw
      `LinearProgressIndicator`. `progress` is coerced inside the atom (`NaN` → `0f`, clamped to
      `0f..1f`) so a zero denominator upstream cannot take a screen down. `gradient = true` ramps
      the fill into gold and is reserved for celebratory progress (the Ramadan strip);
      `fillColor` / `trackColor` escape the tone for a bar on a coloured backdrop, which is what
      the white-on-gradient Ramadan banner needs. The last four hand-rolled
      `LinearProgressIndicator`s (`QuranSurahInfoComponents`, `SyncScreen`, `WidgetsScreen`, and
      `AskComponents`' indeterminate one, which went to `NimazProgressLine()`) were converted by
      fix 5 of the Dec 2026 audit; do not add one back.
    - a **determinate progress ring** — the ring behind a Mushaf page or juz medallion while a
      khatam runs, the big ring on the sync screen — is `NimazProgressRing(progress, size = …,
      strokeWidth = …, color = …, trackColor = …)` (`components/atoms/NimazProgressRing.kt`), not
      a `CircularProgressIndicator(progress = …)`. It clamps `progress` like `NimazProgressTrack`
      and reports a determinate range. Not `KhatamProgressRing`, which carries the khatam palette
      and prints its own percentage. Since #830 it draws Material 3 Expressive's **wavy** arc
      (`CircularWavyProgressIndicator`), with the wavelength scaled to the ring (0.4 × diameter,
      the owner's pick of three) so a big ring gets gentle swells instead of Material's tight
      ripple; it lies flat below 10% and from 95%. The NaN→0 clamp matters more now: the wavy
      indicator reads NaN as *indeterminate* and would spin.
    - **Material 3 Expressive comes in one component at a time (#830)**, inside the `Nimaz*`
      wrapper, so it reaches every screen through the existing call sites. No app-wide
      `MaterialExpressiveTheme`/`MotionScheme`, no Expressive colour schemes or shape tokens, no
      Expressive top bars (the glass-pill `NimazTopAppBar` stays), and never an Expressive
      component called raw from a screen. Each step ships with before/after renders.
      Adopted so far:
      - **`NimazProgressRing`**: the wavy arc (step 1, above).
      - **`NimazSegmentedControl`**: one white pill that slides between cells on
        `MaterialTheme.motionScheme.defaultSpatialSpec()`, and a pressed cell's content springs
        down a touch (step 2). The tray, the lift and the label-only colour stay. The first pass
        cross-faded a fill and shadow *per cell*, and every switch flashed grey on the device: a
        fade to `Color.Transparent` (transparent black), a shadow showing through a half-faded fill,
        and a grey press ripple. A single opaque pill has nothing to fade, so keep it single. It is
        for **tabs only** now; values moved to `NimazOptionGroup` (below).
      - **`NimazOptionGroup`** (new atom): choosing a value. Expressive's `ToggleButton` with
        `ButtonGroupDefaults.connectedLeading/Middle/TrailingButtonShapes()` in a `Row` spaced by
        `ConnectedSpaceBetween`; unselected buttons sit on `surfaceContainerHigh`, the chosen one
        fills with its option's colour (the tone's text-safe `foreground`, or `selectedColor`) and
        lays its label in `NimazPillDefaults.activeContentColor`, so it contrasts in both themes.
        Each button is one radio-button node in a `selectableGroup` — the `ToggleButton`'s own
        checkbox semantics are cleared, because "checked" describes a switch — at least 48 dp
        tall; labels wrap to two lines and then shrink (`TextAutoSize`) rather than ellipsising,
        which is what Malay's four prayer statuses at 360 dp need. Disabled fades the content and
        keeps a faded fill on the chosen button. It replaced the segmented control on the six
        value pickers — the prayer tracker's status picker, Home's (which had its own hand-rolled
        chips and now matches the tracker: same labels, same colours), the fasting day card,
        recitation repeat and speed, Learn to Pray's Man / Woman, and the tafseer source.
        `OptionGroupGuardTest` fails if one of those files goes back to `NimazSegmentedControl`,
        or if anything else calls `ToggleButton` raw.
      - **A segmented control in a horizontal scroll inside a padded list bleeds to the screen
        edges and puts the gutter back inside the scroll** (`SavedKindTabs`), or the scroll's
        clip slices the tray's rounded end off 20 dp short of the screen.
      - **`NimazLoadingState`**: the contained morphing `LoadingIndicator` (the owner's pick of
        three: a teal medallion) for FULLSCREEN/SECTION spinners of 32 dp or more. It cycles an
        eight-point star, an octagon and a sixteen-point shamsa. Inline and small spinners keep
        the plain ring. The experimental opt-in is confined to one private function.
      - **A floating action button is `NimazFab`** (step 2): Expressive's extended FAB, which
        names its action (`label`) and folds to the icon when `expanded` is false. The reader
        shows it icon-only while reading and named at the surah's end. Zakat history has **no**
        FAB: it is reached only from the calculator, so a "new calculation" button there pushed
        a second calculator and looped. `FloatingActionButtonGuardTest` fails any raw
        Material FAB outside the atom.
      - **`NimazProgressTrack`**: MEDIUM and THICK bars wave gently (`LinearWavyProgressIndicator`,
        the ring's long wavelength). THIN bars and the gradient strip stay flat, and a caller
        whose bars measure quantities rather than progress passes `wave = false` (the Quran
        topic chart).
      - **`NimazPlayPauseButton`**: the player's one big control, round while paused and a soft
        square while playing, springing between them. It is a plain button, not Material's
        toggle, so TalkBack keeps saying "Play"/"Pause". Every player uses it.
      - **`NimazActionPill`** is the floating toolbar's container (its colour token, a full pill,
        no outline), measured as before. **`NimazReaderBottomBar`** holds its arrows *inside*
        the pill (next as the `PRIMARY` filled action) with the position as text underneath:
        a number among buttons read as something to tap. It reaches every reader bar, the
        hadith collection, Tasbih's controls and the verse popup.
      - **Reversed:** the connected `ButtonGroup` was first rejected because it fills the chosen
        button with colour. That difference is now the point — the owner's decision is that a
        value must not look like a tab — so it ships as `NimazOptionGroup`, for values only.
    - a **progress line along a container's edge** — the 3dp, square-ended line across the top
      of the recitation player and along the bottom of the Mushaf page bar — is
      `NimazProgressLine(progress, contentDescription = …)`
      (`components/atoms/NimazProgressLine.kt`), placed flush against that edge with no padding.
      Not `NimazProgressTrack`, which is a rounded pill sitting *inside* content. Pass
      `contentDescription` and the line also reports a determinate `ProgressBarRangeInfo`, so
      TalkBack reads it as a progress bar (the page bar: "Page 255 of 604 in the mushaf"); leave
      it `null` where the same number is spoken beside it, as the player's "-24:31" is — the
      compact player must not expose a range node, which its layout test pins. Work of **unknown
      length** — a clip buffering, an answer on its way — is the progress-less overload,
      `NimazProgressLine(modifier, contentDescription)`: the same thickness and colours with a
      sweeping segment, reported as an indeterminate range.
    - **parts of a whole in one bar** — on time, late, made up and not prayed; fasted, excused and
      not fasted — is `NimazStackedBar(segments = listOf(NimazBarSegment(value, color, label)))`
      (`components/atoms/NimazStackedBar.kt`), with `NimazLegendItem`s in the same colours beside
      it. Each part's width is its share of the sum, a zero part takes no space, and an empty bar
      draws only the track. Not `NimazProgressTrack`: there every bar has one filled part and a
      remainder, where here every part means something. It speaks as one node, each part's label
      and value in order, unless `contentDescription` is given.
    - a **labelled span with a "now" marker** — two named, differently-tinted ends and a position
      between them — is `NimazWindowTrack(startLabel, startValue, endLabel, endValue,
      progress = …)` (`components/atoms/NimazWindowTrack.kt`). Deliberately not `NimazProgressTrack`
      with extra parameters: a progress bar has one meaningful end. `progress = null` lights the
      whole band and draws no marker, which is the rendering for any day that is not today. Pass
      `contentDescription` to make it speak as one sentence — four unlabelled text nodes read as
      noise.
    - a **week strip** is `NimazWeekStrip(anchor = today, selectedDate, onSelect, item = { date ->
      NimazDayRailItem(…) }, onOpenMonth, onVisibleDaysChange)`
      (`components/molecules/NimazWeekStrip.kt`) — what both trackers put above their day card.
      Seven days that **end on today**, paging back a week at a time (a swipe, or the ‹ › buttons,
      which TalkBack and switch access need); the header names the week's Gregorian month span
      with the Hijri span under it (`subtitle` replaces that line — the fasting tracker says
      "Ramadan - Day 12" there), is a button into the month when `onOpenMonth` is set, and shows a
      **Today pill** whenever the selection or the page has left today. Which days a page holds is
      `weekStripPage(anchor, page)` (`foundation/calendar/WeekStripPage.kt`); never a centred
      window, which drew disabled future days, nor a Monday-anchored week, which put the same days
      in two weeks over a locale-first-day month grid. `onVisibleDaysChange` reports the settled
      page so a ViewModel loads exactly the records it draws (`FastingEvent.ShowDays`; the prayer
      tracker widens its `LoadHistory`). Each cell is a `NimazDayRail` item: labels arrive
      pre-formatted, the marker slot is always occupied so the row does not reflow as records load,
      and `contentDescription` is **required** — seven bare numbers are unusable with a screen
      reader. `NimazDayRail` itself is the one-row primitive underneath; a screen wants the strip.
    - a **month you pick a day from** is `NimazMonthSheet(isVisible, displayedMonth, selectedDate,
      maxDate = today, onMonthChange, onDateSelected, onDismiss, dayStateProvider, legendItems,
      headerSubtitleText)` (`components/molecules/NimazMonthSheet.kt`): a `NimazCalendar` in a
      fully-open `NimazBottomSheet`, border selection, days after `maxDate` not pickable and no
      paging past its month (the next arrow greys out there, through
      `NimazCalendar(nextMonthEnabled = …)`). The trackers open it from a top-bar `CalendarMonth` icon and from the
      week strip's header; the caller selects the day and closes the sheet. A month is a way to
      reach a day, not a section to scroll past under the day being logged.
    - a **status dot** is `NimazStatusDot(spec = NimazStatusDotSpec(tone, style), size = …)`, or the
      `color =` overload for callers already holding a resolved `Color`
      (`components/atoms/NimazStatusDot.kt`). `NimazStatusDotStyle.OUTLINED` draws a ring, which is
      how "recorded as not happening" is told apart from "no record at all" — an absent dot cannot
      make that distinction. `NimazLegendItem` and `NimazCalendar`'s day indicators both draw
      through it; `CalendarDayState.indicatorStyle` / `CalendarLegendItem.indicatorStyle` carry the
      choice and default to `FILLED`. A spec paints `NimazToneColors.fill(tone)`, unless it carries a
      `color` — the escape hatch for a status whose colour is domain art rather than a tone. A
      prayer status gets its whole spec from **`PrayerDisplayStatus.dotSpec()`**
      (`presentation/model/PrayerDisplayStatus.kt`), never `NimazStatusDotSpec(status.tone(), …)`
      by hand: **made up (`QADA`) is the qada purple** via `PrayerDisplayStatus.featureColor()`
      (`StatusColors.QadaInk` on light, `QadaOnDark` on dark), because `ACCENT` (late) and
      `PROMINENT` (made up) both resolve to primary and the two were indistinguishable.
      `PrayerStatusBadge` paints the same colour, and so does the tracker picker's selected "Made
      up" cell: `NimazSegmentedOption(selectedColor = …)` overrides the tone's foreground for a
      cell whose colour is domain art, and is `null` everywhere else.
    - a **section header** is `NimazSectionHeader(title, trailingText = …)`. `trailingText` is
      metadata and draws in `onSurfaceVariant`; only the `showSeeAll` link is teal, because only it
      is tappable. A tappable trailing action is `showSeeAll` or `trailingContent` with a real
      button — never a teal `trailingText`.
    - a **saved-item row** (a bookmark, favourite, note, highlight or tafseer note shown in a
      list) is `SavedItemCard(title, timestamp, actions, onClick, badges = …, meta = …,
      arabicText = …, quote = …, note = …)` (`components/organisms/SavedItemCard.kt`,
      `:feature:quran`), built on `NimazSwipeActions` below: a tinted **kind tile** (the second kind
      a save carries rides as its corner mark), one quiet **meta line** (the corpus, the source and
      the age), the Arabic as a start-aligned excerpt, and the reader's note as a tinted block.
      **No `⋮`**: the actions live in the swipe tray. It replaced `SwipeableSavedCard` (a kind spine,
      an upper-case kind label and an overflow menu, with swipe-to-delete switched off on every
      screen that used it) on **Saved** and the **tafseer notes** (the reader's *My notes* sheet and
      the notes index) in #801. Highlight colours are pastels made to sit behind text, so a
      highlight's tile takes the deep shade of its hue (`highlightInk`). `NimazOverflowMenu` stays
      as the `⋮` for menus that are not a list row.
    - a **row's actions in a swipe tray** instead of a `⋮` are `NimazSwipeActions(actions,
      allowFullSwipe = …, state = …) { NimazCard(onClick = closeOr(onClick)) { … } }`
      (`components/organisms/NimazSwipeActions.kt`, `:core:ui`). It takes the same
      `NimazMenuAction`s as `NimazOverflowMenu`, so a row moves between the two without rewriting
      its actions. Swiping toward the start reveals them as round, labelled buttons (circle and
      label one tap target); a long swipe runs the first `destructive` one with no confirmation,
      so the caller **must** back it with Undo or pass `allowFullSwipe = false`. Every action is
      also a TalkBack custom action, so none is reachable only by gesture; `closeOr` makes a tap on
      the content close an open tray instead of opening the item; RTL mirrors without help. The
      anchors are updated only when the geometry changes — calling `updateAnchors` on every
      recomposition snaps a row home mid-swipe. `SavedItemCard` (`:feature:quran`) is the
      saved-item card built on it (above). **Every swipeable list row in the app uses this tray**,
      so a swipe means the same thing everywhere: Saved, tafseer notes, custom dhikr presets
      (`ChooseDhikrScreen`: Edit, Delete; `allowFullSwipe = false`, since Delete is confirmed rather
      than undoable) and zakat history (`ZakatHistoryScreen`: Delete only, since Mark as paid is a button on the card;
      `allowFullSwipe = false`, because a one-action tray is so narrow that an ordinary swipe
      overshot it, and Delete keeps its Undo). Do not add a `SwipeToDismissBox` for a row's actions; the one
      horizontal swipe that is not a tray is Prayer Times' day-to-day paging, which is navigation.
    - the **Quran "manuscript" ornaments** share one geometry and one set of atoms so the surah
      header, surah list, Juz/Page grids and mushaf page frame read as a single system. The surah
      header is `SurahHeading(surah, basmalah = SurahHeadingBasmalah.LIST | PAGE | NONE)`
      (`components/molecules/SurahHeading.kt`) — **one heading for both reading modes**, so the
      verse list and the Mushaf page cannot drift apart: a dark-green (`Primary800`→`Primary950`)
      frame with a gold rule and a teal inner hairline, the Arabic name in gold between two gold
      rules, and two inset end panels carrying what a printed Mushaf prints in the heading —
      "مكية"/"مدنية" on the right, "آياتها ٦٠" over "ركوعاتها ٦" on the left, in Arabic-Indic
      digits (the rukūʿ line is left out when `Surah.rukuCount` is 0). The frame reads right to left
      in every app language and is spoken once, as a heading ("Ar-Rum, Revealed in Makkah,
      60 Verses, 6 rukūʿ"). `basmalah` keeps each mode's Basmala exactly as it was: `LIST` is the
      gold line between two `DiamondFloret`s, `PAGE` is the held-back `paperInk` line, `NONE` is
      the 16-line layout (whose Basmala is a line of its own); none is drawn for surahs 1 and 9.
      Its height is pinned to the 53.5dp of the ruled heading it replaced, so the 16-line page
      keeps its line rhythm (`SurahHeadingSlotTest`). It replaced both `SurahHeaderCartouche` (the
      list's ogee *unwan* panel) and `RuledSurahHeading` (the paper page's ruled box); the old
      `MushafSurahHeader` / `MushafSurahSeparator` / `SurahBanner` went before them. The number
      ornament elsewhere is the reusable `ShamsaMedallion(number, size = …)` atom and the
      finial/Basmala mark is `DiamondFloret(color)`; both draw from the shared path builders in
      `foundation/geometry/QuranOrnamentGeometry.kt` (`scallopPath` / `diamondPath` /
      `circlePath`) — **never** re-hand-roll these `Path`s in a component. The **single**
      illuminated frame for every Quran reading surface is
      `QuranFrame(variant = QuranFrameVariant.READER | STUDY)`
      (`components/molecules/QuranFrame.kt`) — it replaced the mushaf's private `MushafFrame` and
      the tafseer's `TafseerBookFrame`; the variant changes only padding/height behaviour, never
      colours or ornament. It reuses the same medallion for its page number and the shared
      `QuranOrnamentalDivider` atom (a gold hairline + central `DiamondFloret`) above and below its
      content. All Quran-surface colours (`frameGold`, `frameTeal`, `pageSurface`, `ayahInk`,
      `medallionInk`) resolve per theme from `presentation/theme/QuranSurfaceColors.kt` — these
      surfaces are no longer dark-only; the Juz and Page tab tiles share
      `quranTileSurfaceColor` / `quranTileBorder` / `quranTileNumberColor` (`QuranPageGrid.kt`). The
      ayah end-marker is coloured (gold brackets + teal number) through
      `appendAyahEndMarker(number, bracketColor, numberColor)`
      (`components/atoms/QuranTextFormat.kt`), used in every reader path and paired with the
      `ArabicText(AnnotatedString)` overload — **not** a plain single-colour marker string.
  Screen-local private composables are fine for **feature-specific** layout that isn't reused
  elsewhere; promote anything reused across screens into `components/`.

### 8.1 Semantic tone (`NimazTone`) — the shared surface vocabulary

`NimazTone` (declared in `components/atoms/NimazCard.kt`) is the **one** vocabulary for what a
surface *signifies*. It is shared across primitives: `NimazCard` and `NimazBadge` both take a
`tone`, and each resolves it to colours appropriate to its own scale.

**The scheme defines every surface role it uses — including the ones Material 3 would otherwise
invent.** `Theme.kt` sets `surfaceTint` and the whole `surfaceContainer*` ladder explicitly
(`surfaceContainerLowest` → `surfaceContainerHighest`, plus `surfaceBright`/`surfaceDim`), from the
neutral ramp in `NimazColors`. Both were previously left out, and Material 3 fills a gap by
generating from the **primary hue**:

- `surfaceTint` defaulted to `primary` (teal), and M3 paints it over any surface carrying a tonal
  elevation — so every bottom sheet, dialog, dropdown and top app bar came out mint-tinted while
  `surface` itself was plain white. It is now `surface`, which makes the overlay a no-op at any
  elevation; components may keep passing `tonalElevation` and it simply costs nothing.
- the `surfaceContainer*` roles fell back to M3's lavender-ish baseline, which is where the
  purple cast on segmented-control tracks, calendar headers and chip beds came from.

**Do not "fix" a tinted surface at the call site.** Before this was found, thirteen call sites
faked a container with `surfaceVariant.copy(alpha = …)`; they now use the real roles. If a surface
looks wrong, the scheme is the place to look.

`outlineVariant`, `inverseSurface`, `inverseOnSurface` and `inversePrimary` are defined for the
same reason — `outlineVariant` alone is read at 49 call sites, so every divider and chip border in
the app was drawing a generated colour nobody chose. **The only role deliberately left to Material
is `scrim`**, which nothing reads and whose default (black) is correct.

> **A theme value that nothing consumes is the same bug wearing different clothes.** Three
> instances have been found and fixed, and they rhyme:
> - the `surfaceContainer*` roles were *never defined*, so Material generated them;
> - both variable font families were *declared without `variationSettings`*, so every weight
>   resolved to the file's default instance and **no text in the app rendered bold** — see §8.3;
> - `LocalHapticEnabled` was *provided and never read*, so the haptics preference did nothing
>   while two components buzzed unconditionally. Haptics now go through
>   `rememberNimazHaptics()` (`theme/NimazHaptics.kt`), **not** `LocalHapticFeedback` — it
>   returns a silent no-op when the user has switched them off, so no call site has to remember.
>
> When adding a theme value, check the other end: something must read it, and reading it must
> change what is drawn.

The atom layer resolves tone through **`NimazToneColors`** (`theme/NimazToneColors.kt`), with
`foreground(tone)` / `container(tone)` / `outline(tone)` / `fill(tone)`. Use it in any new atom
rather than writing another `when (tone)` block: `NimazBadgeDefaults` kept its copies private, and
the failure mode of a second private copy is a `WARNING` that is amber in a badge and orange in a
dot on the same screen, with neither file admitting the other exists.

**`foreground` is text-safe; `fill` is for marks.** In light mode `SUCCESS` and `WARNING`
foregrounds are the *ink* shades `NimazColors.SuccessInk` (green 800) and `WarningInk` (amber 800),
not the 500s: Green 500 is 2.3:1 on white and Amber 500 2.2:1, under 2:1 on their own SOFT tint, so
"On time", the outlined "Not recorded" badge, a selected "Fasted"/"Exempt" segment, the Iftar time
and the streak badge were all unreadable. The inks are 6:1 or better on `surface`,
`surfaceContainer` and the tone's own container. Dark mode keeps the 500s, which already pass.
`fill(tone)` — what `NimazStatusDot` paints — uses the 600s in light mode (`SuccessFill` /
`WarningFill`, 3:1+ non-text), so a "partial" dot stays orange beside the calendar's orange bar
rather than turning brown. `NimazBadgeDefaults` delegates its `SUCCESS`/`WARNING` text colour to
`foreground`. `NimazToneColorsContrastTest` pins 4.5:1 for every coloured tone's text (bare, on its
container, SOFT and OUTLINED badge) and 3:1 for the fills, and pins dark mode unchanged.

| Tone | Means | Card container | Badge `FILLED` / `SOFT` |
|------|-------|----------------|-------------------------|
| `NEUTRAL` | the default surface | `surface` / `surfaceContainer` / `surfaceContainerHigh` (by `level`) | `surfaceContainerHighest` |
| `MUTED` | quiet, recessed (inset notes, secondary detail) | `surfaceContainer` | `surfaceContainer` |
| `ACCENT` | brand-tinted, draws the eye | `primaryContainer` | `primary` / `primaryContainer` |
| `PROMINENT` | high-emphasis filled brand CTA | `primary` | `primary` / `primaryContainer` |
| `SUCCESS` | completed / achieved (streaks, finished khatam) | `tertiaryContainer` | `NimazColors.Success` / its 16% tint; text in `SuccessInk` on light |
| `WARNING` | needs attention, not an error (missed prayer, qada due) | `secondaryContainer` | `NimazColors.Warning` / its 16% tint; text in `WarningInk` on light |
| `ERROR` | destructive or failed | `errorContainer` | `error` / `errorContainer` |
| `TRANSPARENT` | no container; the backdrop shows through (cards over art) | `Color.Transparent` | `Color.Transparent` |

**Call sites pick a tone by meaning and never pass raw colours.** Before/after:

```kotlin
// Before — every screen invented its own muted tint
NimazCard(
    colors = NimazCardDefaults.colors(
        container = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
    )
) { … }

// After
NimazCard(tone = NimazTone.MUTED) { … }
```

The two resolvers are the **only** places the app decides what a tone looks like:
`NimazCardDefaults.tone(tone, level)` and `NimazBadgeDefaults.colors(tone, emphasis)`. Change a
tone there and the whole app restyles.

- **Cards use tonal container roles; badges reach for the solid role at `FILLED` emphasis.** A
  card is a large surface where a tonal container reads clearly; a badge is 18–26.dp tall with
  `labelSmall`/`labelMedium` text, where the same container reads too faint.
- **Every tone resolves to an opaque Material role, never a `.copy(alpha = …)` tint.** Opaque
  roles are contrast-checked in both themes, and `contentColorFor` resolves a real `onXxx` for
  them, so `LocalContentColor` propagates the correct content colour to children instead of
  falling back to `onSurface` the way an alpha-tinted colour does. (`NimazCardDefaults.onColorFor`
  is the `contentColorFor` wrapper that applies that `onSurface` fallback.)
- **`NimazCardLevel` (`BASE`/`RAISED`/`NESTED`)** names the Material `surface` →
  `surfaceContainer` → `surfaceContainerHigh` ladder so a nested neutral card steps up a rung
  instead of dissolving. Only `NEUTRAL` varies by level; every other tone already owns a
  dedicated container role and ignores it.

**Card separation — three strategies, by context** (the same rule stated in the bullet list
above, with the reasoning):

```kotlin
// Page-level card, sitting on the screen background
NimazCard(tone = NimazTone.NEUTRAL, style = NimazCardStyle.ELEVATED) { … }

// A surface nested inside a card or a bottom sheet
NimazCard(style = NimazCardStyle.OUTLINED, elevation = 0.dp) { … }

// A selected item among peers — the fill carries the selection state
NimazCard(selected = isSelected, colors = NimazCardDefaults.selectable()) { … }
```

In light mode `surface`, `surfaceContainer*` and `background` sit within a few percent luminance
of one another, so fill-only separation is nearly invisible. Elevation reads in both themes — but
stacks shadows when cards nest, so nesting uses an outline instead.

### 8.2 Badges (`NimazBadge`)

`NimazBadge` (`components/atoms/NimazBadge.kt`) is the **single** badge/pill/status-label
primitive — status pills, tab pills, filter pills, grade chips and cutout page markers all build
from it, never a hand-rolled `Surface`/`Box`. Four orthogonal axes:

- **`tone: NimazTone`** — what it means (§8.1).
- **`emphasis: NimazBadgeEmphasis`** — how much weight it carries: `FILLED` (the tone's solid
  role + its on-colour), `SOFT` (the tonal container — the quiet default), `OUTLINED` (no fill,
  tone-coloured text and border), `CUTOUT` (a translucent "well" — semi-opaque `surface` with a
  tone-tinted border, for badges sitting over art such as the gradient juz tiles).
- **`shape: NimazBadgeShape`** — `PILL` (default) or `ROUNDED` (flush inside tighter art).
- **`size: NimazBadgeSize`** — `SMALL`/`MEDIUM`/`LARGE`; typography tracks the size
  (`labelSmall`/`labelMedium`/`labelLarge`) so migrating a large pill onto the atom doesn't
  silently shrink its text.

`selected` + `selectedTone` collapse the tab-pill pattern: the resting look comes from
`tone`/`emphasis`, the selected look from `selectedTone` at `FILLED`. The defaults match every
tab pill in the app, so a tab needs no colour arguments at all:

```kotlin
// Before — a private TabPill per screen, with hand-picked colours
Surface(
    color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.surfaceVariant,
    shape = RoundedCornerShape(50)
) { Text(text, color = if (selected) …) }

// After
NimazBadge(text = text, selected = selected, onClick = onClick)
```

`BadgeType` + `StatusBadge` remain for **Islamic domain semantics** (Sahih/Hasan/Da'if/Mawdu',
Meccan/Medinan, Prayed/Missed/Pending/Qada/Jama'ah, Fasted/Not Fasted/Makeup/Exempted). These are
feature *art*, not tones — the Material scheme has no role for "Meccan" — so they resolve through
`NimazBadgeDefaults.feature(color, emphasis)` instead. `SurahNumberBadge` is the separate
fixed-size circular numeral.

**Not consolidated, on purpose:** `NimazChip` (Material interactive filter/assist chips) and
`NimazActionPill` (a row of buttons — see §8, the `NimazActionPill` bullet) do different jobs and
were left untouched.

**Sanctioned raw-colour exceptions** — these are the only places colours are still passed
explicitly, and they are deliberate:

1. `NimazCardDefaults.selectable(…)` — distinct active/inactive container/content/border.
2. `NimazBadgeDefaults.feature(…)` — the Islamic palette behind `BadgeType`.
3. `GradientCard` / `PrayerCard` presets — feature gradients (`CardArtColors`, per-prayer hues).
4. A small number of cards that need a **border**, since a tone carries container + content but
   not a stroke (see §9 Open).

**One gradient per screen.** A gradient card is a priority signal, so it only works if it is
unique on the surface. On the Quran home tab that budget is spent on **continue-reading** (or,
when there is no reading progress, the "Start Reading" hero that takes its slot) — every other
card there, including Verse-of-the-Day and the Khatam row, uses the normal `NimazCard`
treatment. Verse-of-the-Day and continue-reading previously both carried
`QuranColors.BannerGradient` and consumed the whole first screenful between them.

### 8.3a The reader's ayah surfaces (`AyahActionSheet`, the verse popup, `NimazReaderPositionRow`)

- **`AyahActionSheet`** (molecule, `components/molecules/AyahActionSheet.kt`) is where every
  per-verse action lives. It replaces the permanent five-icon `NimazActionPill` that used to sit
  on every ayah — five icons per verse, thirty on a screenful, for actions a reader wants on one
  verse at a time. The sheet holds **ten**, including the note editor and the subject index that
  had no home in the verse list at all, and costs nothing until it is asked for. `AyahSheetActions`
  bundles the callbacks so a host wires them once. Bookmark and favourite are **toggles** whose
  labels state which way they go, so a reader can undo from where they did it. "Mark read for
  khatam" renders **only while a khatam is active**, matching the gate the Mushaf's page-level
  khatam button already applies: most reading is not part of a plan and should carry no
  tracking chrome.
- **The verse popup** (`AyahTooltip`, molecule, `components/molecules/Ayahtooltip.kt`) is what a
  **tap** on a verse opens, in Mushaf view and in the verse list alike: the improved
  `NimazActionPill` with five 48dp actions — Play from here, Tafseer, Bookmark (a toggle, filled
  when on), Share, More — and no title, on the theme's own surface. **More opens
  `AyahActionSheet`**, the same sheet as before; a long press in the verse list still opens it
  directly. Favourite, Copy, Note, Mark read and, in Mushaf view only, Translation
  (`AyahSheetActions.onTranslation`; the list prints the translation already) live there.
  Placement is the pure `popupPlacement(highlightBounds, tapX, popupSize, containerSize)`:
  **above** the selected verse's highlight with a 12dp gap when it fits, else **below** it, else
  at the top edge — never over the highlight; centred on the **tap's x**, clamped 8dp from the
  sides; the beak on the tap's x, clamped inside the rounded ends. The renderers report an
  `AyahTap` (touch plus the verse's bounds across every line) in window coordinates, and
  `MushafPopupHost` moves it into the page's box. **Every point goes through
  `localToWindow`** (`AyahTap.toWindow`), never "origin + local offset": the IndoPak page is
  drawn through a scaled layer (`scaleDownToFitHeight`), and adding an origin ignores the scale
  — in landscape, where the page is drawn at about a third of its size, the popup landed ~700px
  beside the verse (`MushafLineTapScaleTest`). It closes on a touch outside it
  (`dismissAyahPopupOnTouch`, watched on the way in and not consumed, so the same swipe still
  scrolls the page — a scrim would have swallowed it), on a scroll, and on a page turn.
  `MushafAyahActions` hosts it for both Mushaf renderers and for the list.
- **`NimazReaderPositionRow`** (molecule, `:core:ui`, `components/molecules/NimazReaderPositionRow.kt`)
  says where you are **once**, in both the verse list and the Mushaf: a 44dp row of ‹ previous
  page, a label (`Juz 15 • Page 293`, or `Juz 1 • Pages 2–3` for a two-page spread) with a
  trailing `NimazIcons.Expand` that opens Go to, a THIN `NimazProgressTrack` through the current
  surah, and › next page. The arrows are `NimazNavArrowButton`s, ‹ is always the previous page in
  both modes, and they disable at pages 1 and 604. The label is one button whose content
  description is "Go to, Juz 15, Page 293". It replaced two bars — the list's `ReaderAnchorBar`
  and the Mushaf's `MushafPageBar` — and `Juz 15 · Page 293` used to be a badge on every ayah
  before either. It renders the **coordinate only**: the surah's name is in the app bar.
  Reading on **folds it to a 3dp `NimazProgressLine`**, scrolling back unfolds it, and in the
  Mushaf a tap on the page that nothing else took (a margin, a heading — a verse still opens its
  popup) toggles it. The row sits **above** the content in a `Column`, never over it, so folding it
  gives the text the height. Folding is `rememberNimazCollapseOnScroll()` /
  `NimazCollapseOnScrollState` (`foundation/reader/NimazCollapseOnScroll.kt`): a
  `NestedScrollConnection` that counts the travel the content *consumed* in one direction against
  a 12dp threshold, so a resting finger's jitter does not flicker it; `Modifier.onUnconsumedTap`
  beside it reports a tap on the Final pass only if no child consumed it and it did not move past
  touch slop. Height and opacity animate on `MaterialTheme.motionScheme`.
- In the Mushaf the **khatam page tick is a `NimazFab`** (filled `CheckCircle` in
  `NimazColors.Success` when read), the same FAB the list uses — the toggle and the Undo on
  unmark are unchanged; it left the page bar when the bar did. In the verse list a new Mushaf
  page is marked where it starts by **`QuranOrnamentalDivider(label = "Page 4 · Juz 1")`**,
  whose optional `label` replaces the floret with small capitals.
- **`ReaderGoToSheet`** (molecule, `components/molecules/ReaderGoToSheet.kt`) is what the label
  opens: one `NimazBottomSheet` of **linked boxes** that all name one verse — a Surah
  `NimazTextField` that searches by name or number (accents, spacing and the article ignored:
  `QuranSurahSearch` in `:core:domain`) with suggestions, then Verse, Page, Juz and Hizb as
  `NimazNumberStepper(size = COMPACT)`, two to a row at 360dp, each with "of N". Changing any box
  moves the target and the others follow; a `NimazSheetPreviewCard` shows the verse Go will land
  on, a "Where I was · 2:5" `NimazChip` puts every box back, and the footer button says
  "Go to 2:255". The mapping is the pure `QuranCoordinates` (`:core:domain`, from surah verse
  counts and the edition's `MushafPagination`; hizb starts are a constant) and the state is the
  view model's: `ReaderGoToState` on `QuranReaderUiState.goTo`, moved by `ReaderGoToEvent` through
  the pure reducer `ReaderGoTo.reduce`, with the preview text fetched best-effort. The screen does
  the going: it scrolls when the verse is loaded, loads the juz in juz mode, and otherwise opens
  `Route.QuranReader(surah, ayah)` in place of the current reader.
- **`NimazButton(trailingIcon = …)`** draws an icon after the label (hidden while loading), and
  **`NimazNumberStepperSize.COMPACT`** is the 40dp-button size for two steppers side by side in a
  sheet — the buttons keep their 48dp touch target, and the pill's inset drops to 2dp
  (`NimazNumberStepperDefaults.pillPadding(size)`).
- The ayah sheet is **actions only**, laid out as a `NimazSheetActionGrid` — two columns of wide
  pills, icon beside label. It used to reprint the verse and its translation above the actions;
  the reader tapped that verse to open the sheet and it is still on the screen behind it, so the
  copy pushed the actions down (off the first screenful entirely on a long verse with a
  translation) to confirm what the header's reference already states. Five icon-pills to a row
  also left roughly 64dp per label, which is where "Unbookmark" started ellipsising.
  The row-shaped `NimazSheetActionRow` (icon above label, up to five across) that was kept for
  three- and four-action sheets never got one, and was deleted with no caller; the grid is the
  only sheet action layout.
- **`NoteEditorSheet`** (molecule, `components/molecules/NoteEditorSheet.kt`) is the **one** note
  editor, shared by the Saved screen's bookmark menu and the reader's ayah sheet. The ayah sheet's
  Note action used to open **Tafseer** — the scholars' commentary, which is the neighbouring
  action — so the app had no way to write a note about a verse at all. A note lives on the verse's
  bookmark row (`QuranEvent.SetAyahNote` creates the mark if there isn't one), and the annotated
  subset is carried on `QuranReaderUiState.ayahNotes` so the editor opens on what is already
  written rather than on a blank field that would overwrite it. Its full-screen form is a
  `Dialog` with `decorFitsSystemWindows = false`: a dialog window fits the system bars by default,
  which left the dim behind it showing as grey bands over both bars (#800). An edge-to-edge
  dialog is its own window, so it sets its own bar-icon contrast — `NimazTheme` only sets the
  activity's.
- The reader's **reading-mode control** is an app-bar icon showing the current mode, not a row in
  the overflow next to Passages and Settings. **Two** modes, Translation and Mushaf — the 16-line
  and 15-line IndoPak editions are a *script* (`MushafScript`, a persisted `SettingsQuran`
  preference that also changes the page count), not a view of the same page, so script stays in
  reader settings. Offering it here as a third "mode" would mean two places writing one
  preference. `ScreenTags.QuranReaderModeMenu` tags the control. **When the bar is too narrow**
  for it — the khatam pill, this icon and `⋮` left the surah's name as "T…" at 360dp and 1.3x
  text — `readerTopBarFit` (in `QuranReaderScreen.kt`) measures the title and the pill against
  the bar's width and gives the title six characters first: both modes move into the `⋮`
  `NimazOverflowMenu` (current one `selected`). That is the only step: the khatam pill has had
  no icon to drop since it became a `NimazProgressPill`. `QuranReaderKhatamPillTest` pins the six
  characters, the mode being reachable from `⋮`, and "Al Quran" whole at 411dp.
- **A surah's juz is the juz of its first verse**, the same in every edition — never
  `pagination.juzForPage(surah.startPage)`: `Surah.startPage` is a *Madani* page number, and
  looked up in the IndoPak table it put Al-Mulk in juz 30 (#812). `surahOpeningJuz` (the
  Recommended cards) counts the verse through the surahs before it, falling back to the Madani
  table only when it has no whole Qur'an to count; `QuranRecommendedSurahsTest` checks all 114.

### 8.3 Segmented control (`NimazSegmentedControl`) and tree rows (`NimazTreeRow`)

- **`NimazSegmentedControl`** (atom, `components/atoms/NimazSegmentedControl.kt`) is the house
  segmented control, and the app now has exactly one. **It is for tabs**; choosing a value is
  `NimazOptionGroup` (§8, #830), and the `VALUE` purpose remains only for callers not yet moved. It is a recessed `surfaceContainer` tray with
  the selected cell **lifted** out of it as a raised `surface` pill. Deliberately not a
  filled-primary pill: several of these can appear on one screen, so spending the brand colour on
  every one of them leaves nothing left to mark the actual accent. The lift, not the hue, carries
  the selection. Labels ellipsise rather than wrap, keeping the tray one row high whatever a
  translation does to them, and `selectedIndex` is matched by equality rather than a bounds check,
  so an out-of-range (or null) index selects none of the cells — the deliberate way to express
  "nothing chosen yet" instead of crashing on it.

  It absorbed the two components that used to overlap it, which closes deviation 15 in §9. The
  Qur'an redesign's phase 1 added a third, `NimazSegmentedTabs` (the lifted tray), before
  `NimazSegmentedControl` had grown a view-switching mode; `NimazPillTabs` was the filled-primary
  view switcher on Tasbih, Names, Bookmarks, Khatam, Qibla, Themes, Tafseer and Tafseer chapters.
  Both are deleted. What each contributed survives as a parameter — `purpose` (`VALUE` /`VIEW`) for
  the semantics `NimazPillTabs` got wrong by announcing every choice as a tab, `width`
  (`FILL` / `WRAP`) for the intrinsic sizing its call sites in a shared row depended on, and the
  lift from `NimazSegmentedTabs`. Migrating the eight `NimazPillTabs` call sites is what makes the
  Qur'an redesign's "one control for all of them" true rather than aspirational.
- **`NimazTreeRow`** (molecule, `components/molecules/NimazTreeRow.kt`) is the tree row: depth-based
  indent ruling, RTL handling, an optional `NimazBadge` count, secondary/supporting text, trailing
  content, and a 48dp `NimazIconButton` chevron for expand/collapse. `SurahSubjectsScreen` uses
  it. The Topics browser and subject screen **stopped** using it in the 2026-09 redesign, which
  replaced the one indented tree with a shape per hierarchy (chapter cards, kind tiles, an A–Z
  concordance) and moved "what is under this" onto the subject screen as subtopic cards — the
  pieces are `components/organisms/TopicCards.kt` in `:feature:quran`, built on `NimazCard`,
  `NimazIconWell`, `NimazAssistChip`, `NimazProgressTrack`, `NimazAccordion` and `CitationRow`.
  `NimazAssistChip` grew `trailingText` (a count set in the brand colour) and `swatch` (a colour
  dot keyed to a chart above it) for the Themes card's branch chips, rather than the card
  hand-rolling a chip. (Its `tonal` variant, made for the reader's khatam pill, went when the
  pill became `NimazProgressPill`; nothing else used it.)
- **`NimazProgressPill`** (atom, `components/atoms/NimazProgressPill.kt`) is a pill that **is**
  its own progress bar: a `surfaceContainerHighest` track (one step above the reader's
  `surfaceContainer` glass group, which `surfaceContainerHigh` matches on the light theme) filling from the start with
  `primaryContainer` in proportion to `progress`, a straight fill edge clipped by the rounding,
  and the label — a percentage, bold `labelLarge` with tabular figures — on top. At 100% it is
  solid `primary` reading the localised `done` in `onPrimary`. The label colour is whichever of
  `onPrimaryContainer` and `onSurface` has the better *worst* contrast over fill and track
  (`NimazProgressPillDefaults.contentColor`), since a label straddles the fill edge; the tests
  hold all three pairings to 4.5:1 in both themes. 32dp tall, at least 72dp wide, a 48dp touch
  target, no icon. Its one user is the Quran reader's khatam pill (Q13, then owner-approved
  option A): the active khatam's progress in the top bar, read out as "Khatam 13% complete",
  that opens `KhatamDetail`. In the reader's glass action group it sits 14dp from the group's
  edge and 14dp from the next icon — the overflow icon's inset at the other end
  (`QuranReaderKhatamPillTest` measures all three).
- **`NimazIndexRail`** (molecule) is the A–Z strip beside a long alphabetical list. It follows the
  list (the `current` letter is filled, its neighbours swell) and scrubs: a drag hands each letter
  passed to `onSelect` with a haptic tick, skipping letters not in `available`, while a teardrop
  bubble whose tip sits on the letter's centre line shows the letter and a label. The bubble is
  laid out unbounded and zero-sized outside the rail — inheriting the 28dp rail's constraints is
  what crushed it — and every letter is its own "Jump to M" accessibility node. The Topics Index
  pairs it with `stickyHeader` letter headings that turn solid while pinned.
- **`QuranFrame`'s two variants have parted company.** `READER` — the mushaf page — takes the
  paper register: a `paper` ground inside a 16dp rounded card, a second `paperLine` keyline drawn
  **inside** it at 12dp, and the page number as a small `paper`-filled pill straddling that
  keyline's bottom edge in `frameGold`. Two nested rounded rectangles is how a printed mushaf
  frames its text block, and what the design prototype
  (`docs/superpowers/prototypes/2026-08-13-quran-mushaf-and-player.html`) draws; the earlier
  hairline-rule-plus-shamsa version put a rosette at the foot of every page, competing with the ۞
  and ع markers inside it that are actually carrying meaning. `STUDY` — Tafseer — keeps the
  illuminated gold-over-teal double border, the floret divider and the shamsa. Both mushaf
  renderers draw their Arabic in `paperInk` rather than `onBackground`, which is mixed for a card
  and not for cream. Two ornamental registers in one app is a deliberate cost (spec §5.9's "noted
  tension"), taken because the mushaf's job is to disappear behind the text and Tafseer's is to
  frame it.
- **`SurahHeading`** (molecule, `components/molecules/SurahHeading.kt`) opens a surah on the
  paper page *and* in the verse list — the one heading of both modes, described with the Quran
  ornaments above. It replaced `RuledSurahHeading`, the paper page's `paperLine` box washed with
  7% gold, when the owner chose the framed dark-green heading with printed-Mushaf details for both
  modes; the paper page keeps its own Basmala (`SurahHeadingBasmalah.PAGE`, in `paperInk`).
- **The verse item (`AyahItem`, `components/organisms/QuranAyahItem.kt`) flows** (the owner's
  Alt A): borderless, closed by a 70% hairline inset to its 15dp margins. The verse number lives
  only in the gold end-of-ayah ornament, as Arabic-Indic numerals — there is no Latin number, even
  with the translation hidden — and every verse is spoken as "Verse N" (`reader_verse_cd`). After
  the ornament, on the same line and glued to it with no-break spaces, come ۩, ع and the reader's
  bookmark / favourite / note as real icons. The Mushaf page and the verse item build that run
  through one helper, `appendAyahEndApparatus` + `ayahMarksInlineContent`
  (`components/molecules/AyahEndApparatus.kt`), so a marked verse reads the same in both modes —
  never re-build it inline. The words for the signs (sajdah, hizb quarter, rukūʿ) and the khatam
  tick sit in one row under the verse, drawn only when one applies.
- `QuranSurfaceColors` (`presentation/theme/QuranSurfaceColors.kt`) now also carries a **`paper`**
  register — `paper` / `paperLine` / `paperInk` — used **only** by the mushaf and 16-line reading
  modes. It is held apart from `pageSurface` and the rest of the app's `surface` tokens because
  the mushaf imitates a printed page while the rest of the Qur'an section moves to a flatter,
  cooler language; reusing `surface` there would make the page indistinguishable from an ordinary
  card. Light is a warm cream with a soft brown rule; dark keeps the app's existing deep teal
  ground so the page doesn't glare at night.
  It also carries the **verse highlight** for both mushaf renderers: `ayahHighlightFill` (the
  recited verse — a light wash of `primary`) and `ayahSelectedFill` (the verse whose popup is
  open — a stronger wash of the same `primary`; it was `tertiary`, a blue-violet that clashed with
  the teal page). Both renderers paint **one continuous band per line**, from the verse's
  first word on that line to its last, with no outline, behind the text (a new verse is a redraw,
  never a relayout). The words are dev's per-word mapping — every word whose verse is the one
  highlighted, plus its end marker ﴿n﴾, and never the ۩ / ع signs set beside it — and the band
  spans exactly those words' left-most to right-most edges; a verse is contiguous, so nothing else
  lies between them. The 16-line renderer reads the edges from its laid-out word boxes. The
  flowing one **cannot ask the platform**: Android stretches a justified line's spaces only when
  it draws, while `getPathForRange`, `getBoundingBox` and `getOffsetForPosition` measure the line
  unjustified (API 34's `Layout.getHorizontal` never calls `TextLine.justify`), so on a
  right-to-left line they fall short on the left. On 3.0.159 that left "غَيْرِ" — the last word
  of 1:7's first line — outside the band, laid the band over the previous verse's words, painted a
  strip under the page where the ع had wrapped, and sent a tap on 1:6's last word to 1:7.
  `MushafJustifiedGeometry` puts the stretch back (the line's spare width over its spaces, added
  once per space before each word; zero where a platform already reports justified positions),
  and both the band and the tap go through it. `MushafContinuousHighlightTest` holds the band to
  dev's per-word background spans on the real pages 1 and 50; `MushafLineHighlightTest` does the
  same for the 16-line pages 1 and 3. The old flat `primaryContainer` barely showed on the dark
  paper.
  The 16-line page is read whole: at the default Arabic size or below, `MushafLinePage` lays the
  page out at full width and, when its lines are taller than the frame, draws it scaled down
  evenly to the frame's height (`scaleDownToFitHeight`) rather than scrolling the last line under
  the frame's foot; it scrolls only when the reader asks for larger text than the page holds.
  Scaling is the last resort for short screens, not how an ordinary phone fits: the rows carry no
  gap between them (each already pads 2dp, and its words 2dp) and the page pads 4dp, which at
  411×891dp leaves page 3 about 9dp to spare at full width — it was drawn at 0.96 with the old
  2dp row gap and 8dp padding. `MushafLinePageFitTest` holds page 3's sixteen lines inside the
  frame at 411×891dp and requires them unscaled.
  The verse list uses the same popup and the same wash: the verse whose popup is open gets
  `ayahSelectedFill` behind its whole row (`AyahItem(isSelected)`, also announced as selected),
  and the popup is placed against that row's bounds by the same `popupPlacement` rule — above
  it when it fits, else below, never over it (`QuranReaderListPopupTest`).

---

### 8.3 Typography (`NimazTypography`)

Two Latin faces, split by what the text *does* — not by size:

| Scales | Face | Why |
|---|---|---|
| `display*`, `headline*`, `title*`, `label*` | **Outfit** | Geometric and tight. Carries anything read as structure or as a value: screen and card titles, section headings, prayer times, day numbers, button and chip labels. |
| `body*` | **Plus Jakarta Sans** | Wider apertures, easier in continuous prose. |

Arabic keeps its own families (`AmiriFontFamily`, `ScheherazadeFontFamily`, `IndoPakFontFamily`,
`NotoNastaliqUrduFontFamily`) — see `ArabicTextStyles`.

**Both Latin faces are variable fonts, and a variable font does not respond to `FontWeight` on its
own.** Declaring the same file once per weight registers entries that all resolve to the file's
*default instance*; for Outfit that default is the thin end of the axis, so for a long time
**nothing in the app rendered bold**, however loudly a call site asked. `variableFontFamily()` in
`theme/Type.kt` builds each family by mapping every weight to an explicit
`FontVariation.Settings(FontVariation.weight(…))`. Add a weight there, not by re-declaring the font.

### 8.4 The Qaida (children's reader)

The Qaida is built for children, around the shape of the data: 17 lessons, each a list of lines,
each line a row of cells, plus the 29 letters. The approved design is
`Nimaz-qaida-rebuild.png`; [`specs/qaida-journey/DESIGN.md`](specs/qaida-journey/DESIGN.md)
describes every screen.

- **Journey** (`QaidaHomeScreen`): a "Keep going" card (`keepGoingTarget`: the first unfinished
  lesson, else one whose third-star review is open today, else the last) and the course map,
  `QaidaCoursePath` (`:core:ui`) — every lesson a 72dp medallion with its title and stars; the
  current one says "You are here", a locked one "Finish lesson N". At **840dp and up** it is
  list-detail (`NavigableListDetailPaneScaffold`): the journey on the left, the open lesson on the
  right, one shared `QaidaReaderViewModel`.
- **Lesson** (`QaidaReaderScreen`): lines like a printed page (`qaidaLessonLines` /
  `QaidaLineCard`), cells in equal right-to-left columns sized by `qaidaLineColumns` from the width,
  the longest word and the font scale. The colour key sits at the top (`QaidaColourKey`).
- **A cell** opens `QaidaCellSheet` in a `NimazBottomSheet`: the sound huge, its letter (a button
  to the letter card, `QaidaLetterDetailSheet`) and where it is said, previous / next, and
  **"I read it"**, which counts the cell (`PractisedCell`). The speaker and "play line" appear only
  when the lesson's recordings are ready (`QaidaDownloadState.ready`) — **no recordings exist, and
  the whole flow works without them**; when they are published the same controls play them and a
  clip played to its end counts the cell (§1 of `SUBSYSTEMS.md`).
- **Stars and the finished lesson**: one star for half a lesson, two for all of it, three for
  reading half of it again on a later day (`QaidaProgressRules`, stored as in `SUBSYSTEMS.md` §5).
  The read that earns the second or third star sets `QaidaReaderViewModel.celebration`, which shows
  `QaidaCelebrationOverlay` once.
- **Settings** are a sheet (`QaidaSettingsSheet`) over whichever Qaida screen opened them.
- **On the device**, besides the `progress` rows: `QaidaJourneyStore` (`SharedPreferences`
  `qaida_journey_v2`) keeps the two learning settings and each lesson's resume cell. Builds before
  the rebuild also kept a self-check review schedule there (`cell_*`, `today_*`); nothing reads or
  writes it now, it is left where it is rather than migrated, and resetting the journey clears it.
- **Words**: lesson titles and line instructions are English-only in the content, so the app
  carries them in `feature/content/src/main/res/values*/qaida_journey.xml`, keyed by the content's
  stable lesson and line ids (`QaidaCopy`, `qaidaLessonTitle`, `qaidaLineInstruction`); an id this
  build does not know falls back to the data's English.

**One colour, one meaning — and only the mark a lesson teaches.** A cell's `highlight_group`
names what it teaches; `QaidaMarks` (`:core:domain`, pure) turns it into a `QaidaMark` and finds
the characters of the cell that carry it, and `QaidaMarkColors` (`theme/QaidaTheme.kt`) picks the
colour by the mark's *family*: red for "a" (fatha, fathatayn, standing fatha), blue for "i",
green for "u", orange for madd and leen, purple for sukoon, amber for shadda. Light and dark take
the 600 and 400 steps of each hue. `HarakatArabicText` paints those characters and nothing else.
`QaidaMarksTest` runs the rule over every one of the 525 shipped cells
(`core/domain/src/test/resources/qaida/qaida_cells_data_v11.tsv`, the whole `qaida_cells` table
of data-v11); `HarakatColouringTest` checks the pixels. Lessons 1, 2, 6, 9 and 17 ship no taught
mark (no group, or `word`), so they show no colour and no colour key.

## 9. Known deviations & tech-debt registry

This registry tracks divergences from the canonical patterns. Most have now been resolved
during the architecture-consistency pass; the **Resolved** table is kept as a record so the
fixes aren't accidentally reverted, and the **Open** table lists what remains. Agents must not
copy anything listed as Open.

> For a categorised, tick-box backlog of clean-architecture anti-patterns (with detection
> commands to re-scan for new instances), see
> [`CLEAN_ARCHITECTURE_CHECKLIST.md`](CLEAN_ARCHITECTURE_CHECKLIST.md).

### Resolved (do not regress)

| Area | What was fixed |
|------|----------------|
| One Quran ViewModel resolved by four destinations (#722) | **`QuranViewModel` split into `QuranHomeViewModel`, `QuranReaderViewModel`, `SurahInfoViewModel` and `QuranRecitationViewModel`.** It was resolved by `QuranHomeScreen`, `QuranBrowseScreen`, `QuranReaderScreen` and `SurahInfoSheetHost`, and `hiltViewModel()` scopes per back-stack entry — so every reader push built a fresh instance whose `init` started nine collectors, three of them (verse of the day, the khatam card, its completed count) for UI the reader never shows, while the Quran tab's instance carried the reader's page cache and audio. Reader invariants such as the #718 optimistic bookmark flip could only be tested by building the whole home surface. Each destination now resolves its own: the **home** (surahs, reading progress, verse of the day and its re-read on a translation change, the active-khatam card, bookmarks); the **reader** (`readerState`, `pageCache`, the Mushaf layout cache, audio through `QuranPlayback`, notes/bookmarks/favourites and khatam marks for the open target — and the surah list, which it labels verses with, now on `QuranReaderUiState.surahs`); **surah info** (`surahInfo`, the rukūʿ/sajdah structure, "Listen", and the surah list and pagination its span reads); and Browse's **recitation bar** (no collectors at all). Events split the same way — `QuranReaderEvent`, `SurahInfoEvent`, and `QuranRecitationEvent`, a sealed *sub*-interface of the reader's so the transport controls are one family both surfaces send. **No ViewModel reaches into another:** what two need — the edition's pagination (`mushafPaginationUpdates`), the transport-control handler (`QuranPlayback.handle`) and finishing a khatam (`KhatamAutoCompleter`, kept on both home and reader as the single class ran it on both) — lives in `QuranViewModelSupport.kt`, and the settings and favourites come from the `QuranPreferences` seam and `QuranUseCases` flows each observes itself. `QuranReaderViewModelEventsTest` pins that opening the reader starts none of the home's collectors; `QuranHomeViewModelTest` that the home still does. |
| Launch, navigation and small UI contracts (Dec 2026 audit, after #675) | **Cold-start entries no longer crash, and the first session no longer stacks tabs.** `PendingEntryEffects` was composed above `NavGraph`'s loading gate, so a widget tap, worship reminder or FCM tap that started the process navigated a controller with no graph and crashed; it is now composed after the `NavHost` and each effect waits for the graph. The start destination comes from `MainViewModel.startDestination` (read once, latched) instead of an activity-scoped `OnboardingViewModel`, and every tab switch pops to `Route.Home` by name — the start destination stays `Onboarding` all first session, and popping to it popped nothing. A launch intent is read once (not on recreation or a Recents relaunch; consumed extras stripped; `setIntent` in `onNewIntent`). An announcement is stored **only** by `NimazMessagingService.handleIntent`; `MainActivity` (exported) takes just the tapped id and follows the *stored* route, so another app can no longer plant a banner or an https link. Smaller: the celebration card's X dismisses that card (`HomeEvent.DismissCelebration`), onboarding navigates only once completion is saved and no longer reports cancellation as failure, the bar's labels are localised, pin toggles are one atomic DataStore edit that enforces the cap, `NimazCalendar`'s today and Home's dua of the moment follow the clock, and the prayer-row / pin-row / help-path-chip semantics say what they are. `PendingEntryEffectsTest`, `TopLevelNavigationHostTest`, `MainViewModelTest`, `LaunchEntriesTest`, `NimazMessagingServiceTest`, `PinnedShortcutToggleTest`, `OnboardingScreenTest`. |
| Script fonts as Google Downloadable Fonts (#743, supersedes #499) — **spiked and rejected** | **The three script faces stay bundled in `:core:ui`; do not reopen this without new evidence.** `noto_nastaliq_urdu.ttf` (Urdu translations and endonyms, `translationFontFamily`) and `scheherazade_new_{regular,bold}.ttf` (`QuranArabicFont.SCHEHERAZADE`, the reader and the Mushaf) are both in the Google Fonts catalogue, so `ui-text-google-fonts` could serve them through `GoogleFont.Provider("com.google.android.gms.fonts", …)` plus the GMS cert arrays. It was rejected on four findings. **(1) The saving is small:** the APK stores fonts deflated, so the 1,615,280 raw bytes cost **705,786 B** of download (360,858 + 183,783 + 161,145), **0.37%** of the 189.9 MB `assembleDebug` APK, whose largest entry is the 66 MB compressed `nimaz_prepopulated.db`. **(2) The saving exists only if the files are deleted,** which leaves a *different* face as the fallback (`FontLoadingStrategy.Async` renders the next face that is already available, then reflows). That fallback is what an offline first run gets, and so does every device without the GMS font provider (`isAvailableOnDevice` false), permanently: Urdu shown in Naskh under the 2.1× Nastaliq leading, and a Scheherazade choice in the font picker that silently shows Amiri. In an offline-first app that breaks the user's explicit choice. **(3) It would mis-fit the Mushaf:** `MushafLineLayout` measures the densest line once through `remember(lines, arabicFontFamily, measurer)`. An async font that resolves later keeps the same `FontFamily` instance, so the page stays sized to the fallback's metrics, and lines overflow or fall short until the page leaves composition. **(4) It cannot be tested here:** Robolectric has no font provider, so the only reachable test would assert the shape of the family, not that it renders. An on-demand dynamic-feature module has the same offline first-run problem, and Play Asset Delivery adds a Play dependency, which is worse. To trim size, look at `nimaz_prepopulated.db` first. |
| Home stranded in `:app` | **`:feature:home` extracted; `:app` is 27 files and 5,881 lines.** About half of `:app` was the Home screen, and nothing pinned it: no manifest entry, no `BuildConfig` field, no reference to the app's `R`, and not one import of `:app`-only code. It was there because #551's 22-PR stack ran out, not because it belonged — the `:feature:onboarding` case, extracted with no unpicking at all. Four of its components went to **`:core:ui`** rather than with it, because their names or families already claimed design-system membership while `:app` made them unreachable: `NimazCarousel` (a `Nimaz*` prefix), `WorshipEventCard` (sibling of `EventCard`, named beside it in §8), `JumuahCard`, `CountdownTimer`. Three pieces of #551 residue were deleted in the same branch: `QuranSurahBanner` (referenced by nothing), `TafseerNoteCard` (orphaned when `TafseerChaptersScreen` moved to `:feature:quran` and re-declared it privately — and still looking alive because it kept its test), and three `:app` tests that duplicated larger `:core:ui` ones. **Registering a feature module means four registries** — `PresentationSourceRoots`, two `inputs.dir` blocks in `app/build.gradle.kts`, `CrossFeatureViewModelGuardTest.MODULE_OF`, `coverageModules` — and `FeatureModuleRegistrationTest` names the ones you miss. §2.1 records the correction this made necessary: a manifest entry point pins nothing. |
| Keyboard pushed the window under the status bar (3.0.160) | **`MainActivity` had no `windowSoftInputMode`**, which a Compose window resolves to pan: on the khatam form the system slid the whole window up (top bar gone, stepper over the clock) while the bottom bar's `imePadding` added the keyboard's height again (Save mid-screen over a white gap), and the list — running under the bar with a bottom `contentPadding` — never scrolled the note into view. Fixed with `adjustResize` plus screen-level handling (§8, "The keyboard is the screen's to make room for"); `AddPresetScreen`, the zakat calculator and the Appearance / Search / Weekly / Worship reminder settings lists, which had relied on the pan, now pad for the keyboard themselves. `MainActivitySoftInputModeTest`, `KhatamFormKeyboardTest`, `NimazTextFieldKeyboardTest`, `AddPresetKeyboardTest`, `ZakatCalculatorKeyboardTest`, `SettingsNumberFieldKeyboardTest`. |
| Layer boundary (`domain` ⇸ everything else) | **The inward-pointing rule was enforced by review alone; it is now a compile error.** `presentation → domain → data` was true in the code and checked by nothing, because a single module cannot check it. `domain/` moved to **`:core:domain`**, a `kotlin-jvm` module: `data`, `presentation` and the Android SDK are simply not on its classpath. Two things that had to be inverted first, both in PR #577: the five `core.navigation.Route` imports, and `RescheduleNotificationsUseCase`'s constructor-injected `PrayerNotificationScheduler` — 910 LOC of `AlarmManager`/`NotificationCompat` behind what looked like a pure use case, which made the "zero Android imports" census true of *direct* edges only. Purity is held after the fact by `androidFreeClasspath` (§11), not by the one-off demonstration the issue originally asked for. `AP-1`, `AP-3`. |
| Prayer tracking had three write surfaces | **Prayer Times stopped writing.** The screen offered a tap-to-toggle that wrote `PRAYED ⇄ NOT_PRAYED` — and `PrayerTimesViewModel`'s own comment named it as the *third* place a prayer could be tracked, noting that a dashboard built on `prayer_tracked` would under-count even after the two sites #359 lists were fixed. Against the vocabulary the prayer-tracker redesign established (`NOT_RECORDED` is not `MISSED`; `LATE` and `QADA` are first-class) a binary toggle is destructive: tapping a prayer logged as `LATE` flattened it to `PRAYED` with no notice, and a second tap wrote `NOT_PRAYED`, which the tracker reads back as *nobody has said*. **Prayer Times answers *when*; the tracker answers what the reader did about it.** `TogglePrayer`, `togglePrayer()`, the `statuses` map and its `getPrayerRecordsForDate` subscription are gone — the last of those also stopped the screen recomputing a day's solar geometry on every prayer written anywhere in the app. Held by `PrayerTimesViewModelTest.no event writes a prayer record`, asserted over *every* event rather than the removed one. No Room migration, no `PrayerStatus` change, no sync or widget change; `PrayerTimeDisplay.prayerStatus` stays on the shared model because `HomeScreen` shows it. |
| Screen states | **Loading, empty and error were improvised per screen.** 25 hand-rolled spinners across 19 screens, 9 hand-rolled error blocks, 11 `UiState`s carrying an error no screen read, and three Qur'an screens that reported a failed load as an empty one. Resolved by the screen-states epic: the four states are now evaluated in one fixed order (§8), a failing `UiState` carries `UiError` (`@StringRes` copy, exception text in `details`), and `ScreenStateConventionTest` holds all three lines with empty backlogs. `AP-7.16`. |
| Use-case layer | `Hadith`, `Dua`, `Fasting`, `Prayer`, `Tasbih`, `Tafseer`, `Zakat` now have `XxxUseCases` wrappers; `PrayerTimes/PrayerTracker/Home/Settings/Location`, `Search`, `Bookmarks` ViewModels inject use cases instead of repositories. |
| Coroutine failure paths | **No ViewModel launches a bare coroutine any more.** All 229 raw `viewModelScope.launch` calls are `launchSafely(telemetry, feature, "label")` — `viewModelScope`'s `SupervisorJob` isolates siblings but does not contain a throw inside a child `launch`, so each of those was a potential crash that reported nothing. `KhatamViewModel` and `OnboardingViewModel` were still on the static `AppAnalytics`/`CrashReporter`; both now inject `Telemetry`. Sites that set `isLoading = true` clear it in `onFailure`; the rest are deliberately telemetry-only — see `CLEAN_ARCHITECTURE_CHECKLIST.md` AP-7.12 for the per-site test, which turns on whether a screen renders the error at all. |
| Home daily content | **Stale entry removed from Open.** §9 row 1 still claimed `HomeViewModel` injects `FastingDao`/`HadithDao`/`DuaDao`. It does not: it takes `FastingUseCases`/`HadithUseCases`/`DuaUseCases`, and the daily rotation goes through `GetDailyHadithUseCase`/`GetDailyDuaUseCase`. The fix landed with AP-4; only the registry was not updated. |
| Design-system drift left after the redesigns (Dec 2026 audit, fixes 4–7, 14, 15) | **Raw Material primitives and paired-nullable APIs, gone from outside `:core:ui`.** Sixteen `HorizontalDivider`/`VerticalDivider` calls became `NimazDivider` and the new `NimazVerticalDivider`, carrying each site's colour, thickness and alpha (`alpha` replaces the colour's own, so `outlineVariant.copy(alpha = 0.4f)` became `alpha = 0.4f`). Every raw `CircularProgressIndicator`/`LinearProgressIndicator` outside the Glance widgets became `NimazLoadingState` (with a new `spinnerSize` so a 24dp play-button spinner stays 24dp), `NimazProgressTrack`, the new determinate `NimazProgressRing`, or the new indeterminate `NimazProgressLine()` overload — which closes registry Open #14 ("four files still hand-roll `LinearProgressIndicator`"). The Qur'an player's scrubber moved onto a new `NimazSlider` atom, which `NimazSettingsSlider` now draws its track with. Notification and PDF colours come from `NimazPalette` via `.toArgb()`; the two PDF exporters' private hex palettes became one `PdfPalette`, and the per-prayer notification colours, which were Material's defaults, are now the in-app prayer hues. `NimazSettingsItem`'s `checked`/`onCheckedChange` pair became a separate overload and `PrayerSkyScene`'s `locationName`/`onBack`/`onSettings` became one `PrayerSkyNavigation`, so the half-wired states the `!!`s guarded cannot be written; no `!!` remains in a `:core:ui` component. `MainActivity` stopped injecting `SettingsRepository` and collecting nine flows with `collectAsState`: `MainViewModel` reads the new `AppChromeSettings` seam and exposes one `AppChromeState`, collected with `collectAsStateWithLifecycle` (as is the start destination, which `MainViewModel` now owns too — see the launch row above), and `StateCollectionGuardTest` now scans those two `:app` files too. Pinned by `NimazDividerTest`, `NimazSliderTest`, `NimazProgressRingTest`, `NimazProgressLineIndeterminateTest`, `NimazLoadingStateSpinnerSizeTest` and `MainViewModelTest`. |
| Settings seams | **`SettingsRepository` is no longer injected into feature ViewModels.** It is a flat preference store — 179 members, a `Flow` plus a setter per preference — so wrapping it in per-operation use cases the way `ZakatUseCases` wraps `ZakatRepository` would have meant ~179 one-line classes, the "use case that adds no value" the checklist warns about. Instead `domain/repository/settings/SettingsSeams.kt` declares twelve feature-scoped slices — `QuranPreferences`, `HadithDisplaySettings`, `DuaDisplaySettings`, `TasbihSettings`, `ZakatSettings`, `HijriSettings`, `SearchSettings`, `AiSettings`, `LocationSettings`, `LocationPickerSettings` (the Location screen's remembered tab), `MoreSettings`, `AppSettings` — and `SettingsRepository` **extends all twelve**. The DataStore implementation is untouched and `RepositoryModule` binds every seam to the same `PreferencesDataStore` singleton; what changes is reach. 13 ViewModels now declare the one feature's preferences they consume, `OnboardingViewModel` takes two, and `PrayerTimesViewModel`/`FastingViewModel` injected `SettingsRepository` without ever reading it — those params are gone. `SettingsViewModel` keeps the full repository: it *is* the settings feature and edits nearly every preference. **When adding a preference, put it on the seam its feature reads, not on `SettingsRepository` directly.** |
| ViewModel package layout | The layer was one flat package of 32 files, documented as deliberate. It is now `viewmodel/<feature>/` across 14 sub-packages, and §2/§4.1 **prescribe** that shape for new features rather than describing a move. The `HighLatitudeRule` enum that `SettingsViewModel` declared — shadowing the domain one, with different member spellings — is deleted; the domain type and its alias-tolerant `fromString` are used everywhere. |
| Zakat clean-arch leak | `ZakatRepository` now exposes the `ZakatHistoryEntry` domain model (promoted to `domain/model`); entity↔domain mapping lives in `ZakatRepositoryImpl`. |
| Calendar layer bypass | New `IslamicEventRepository` (+ impl mapping) and `IslamicEventUseCases`; `CalendarViewModel` no longer touches `IslamicEventDao`. |
| QaidaReader UDF | `QaidaReaderViewModel` now has a sealed `QaidaReaderEvent` + single `onEvent`; action methods are private; Qaida screens dispatch events. |
| Dead route | The orphaned `Route.MakeupFasts` declaration was removed (makeup fasts is a tab inside `FastTrackerScreen`). |
| Theming (Zakat) | Zakat screens use `NimazColors.Neutral900` / `NimazColors.ZakatColors.GoldAccent`; no raw color literals remain there. |
| Qur'an ayah projection duplicated eight times | **The reader's projection is one `@DatabaseView`, `ayah_with_text`** (schemaVersion 25), and it stopped computing what it now reads. It was written out eight times in `QuranDao`, differing only in the `WHERE`, and each copy carried two *range* joins (`a.id BETWEEN hq.start_ayah_id AND hq.end_ayah_id`, and the same for `rukus`) that SQLite cannot serve from an index, plus a `(SELECT surah_id, MIN(number) … GROUP BY surah_id)` subquery that re-grouped the whole `rukus` table on every call — including the single-verse lookup. Those four values are build-time columns on `ayahs` now, derived by nimaz-data (`data-v9`) and cross-checked there against the range tables; three equality joins remain and the eight queries are one-liners. First `@DatabaseView` in the project — note that a view is schema Room validates **verbatim** on open, so its SQL is assembled from one `const` and asserted by `AyahWithTextViewTest`. See `SUBSYSTEMS.md` §5. |
| Copy-pasted screens and widget scaffolding | **Four clones extracted, and each one had already drifted.** (1) The two Mushaf renderers shared a 93-line per-verse action host — tooltip, seven actions, translation sheet — now `MushafAyahActions` + `MushafAyahActionsState`; they keep only their layouts, which is all they ever really differed in. (2) Three catalog list screens and two detail screens became `CatalogList` and `CatalogDetailScreen`; the *ViewModel* layer was already generic (`CatalogViewModel<T>`), only the screens had been copied. The three destinations they framed have since become one — `Route.Names`, three tabs, one search box and one favourites area — so `CatalogList` is now a tab body rather than a whole screen. (3) The make-up-prayer list, reachable as a screen and as a tab, is one `QadaPrayerList`. (4) All six widget workers share `refreshWidget`. Registry Open #14 closes by recording that `AyahActionsBottomSheet`'s **retirement stands** — the audit proposed wiring it back in, but the shared host is extracted from the two renderers instead. See `SUBSYSTEMS.md` §0/§2 and `CLEAN_ARCHITECTURE_CHECKLIST.md`. |
| `FastTrackerScreen` at 1,779 lines, and the last two unseamed calculators | **A 340-line tab moved out, a calculation moved down, and the last `PrayerTimeCalculator()` removed.** `MakeupFastsContent` and its four helpers were a whole second screen living as private functions; they are `MakeupFastsTab.kt` now (the file drops to 1,434 lines). `calculateAyyamAlBeedDays` was business logic about the Hijri calendar inside a screen, calling `LocalDate.now()` at one of its two call sites and ignoring the user's `hijriDayOffset`; it is `GetDaysUntilAyyamAlBeedUseCase`, reads the clock through `TodayProvider`, takes the offset, and has tests — which is how registry Open #10 stops being true of one more helper. The offset arrives through a new narrow `HijriSettings` seam rather than the whole `SettingsRepository`, following `ZakatSettings` (#436). `WidgetsScreen` constructed a `PrayerTimeCalculator()` directly — the last such site anywhere; it is injected now. |
| Widgets computed with the calculation defaults | **Both prayer widgets went through `PrayerRepository` instead of `PrayerTimeCalculator`.** `NextPrayerWidgetDataSource` and `PrayerTimesWidgetDataSource` each called `getPrayerTimes(latitude, longitude)` and took all four defaults — Muslim World League, Shafi asr, no high-latitude rule, no per-prayer adjustments — the same shape of bug the five ViewModels above had, in the one place a user cannot see the settings that produced it. So the home screen showed one set of times and the app showed another, and nothing in either said why. They now take `PrayerRepository` and use `observeCalculationSettings()` + `getDaySchedule(date, settings)`, the same path `PrayerUseCases` wraps for the ViewModels; the widget layer takes the repository directly, as the data layer does, because a widget worker is not a ViewModel and has no `XxxUseCases`. Pinned by the two widget data-source tests, which assert the resolved settings reach the repository. |
| Alarms, the Home worship card and the widgets on three settings paths (#717) | **One settings path and one calculation entry point for every prayer time the app shows or alarms on.** `RescheduleNotificationsUseCase` rebuilt the calculation settings from `userPreferences` and six adjustment reads and passed six scalars to `PrayerAlarmScheduler`, whose implementation called `PrayerTimeCalculator` directly in three places; `NextWorshipResolver` did the same a third time; and both asked for the Sunnah night window **without** the per-prayer adjustments, which `PrayerRepository.getSunnahNightTimes` also dropped. So the next change to how a setting is parsed, defaulted or resolved would have landed in `observeCalculationSettings` only, and an adjusted reader's Tahajjud alarm already disagreed with Home. The port now takes a `PrayerCalculationSettings` (the use case reads `observeCalculationSettings().first()`); the scheduler and the resolver compute through `PrayerRepository.getDaySchedule` / `getSunnahNightTimes`, sharing one per-day builder (`domain/worship/dayWorshipTimesSource`); and `getSunnahTimes` measures the night between the adjusted Maghrib and next Fajr, identical to adhan2 when nothing is adjusted. "Which prayer is next" had the same shape — `nextPrayerIndexAt` for Home, the widgets' own `nextPrayerIndex`, an inline `firstOrNull` in the Next Prayer data source — and is now one function in `:core:common` with the surfaces' differences as named `NextPrayerRules` presets (Sunrise counts; after Isha rolls to tomorrow). **Rule:** compute a prayer time through `PrayerRepository` under a settings snapshot it produced; never call the calculator with settings read by hand. `PrayerRepositoryImplNightWindowTest` (failed before), `RescheduleNotificationsUseCaseTest`, `PrayerNotificationSchedulerTest`, `NextWorshipResolverTest`, `NextPrayerRulesTest`, `NextPrayerSelectionTest`. |
| Domain→data leak (`PageAyahRange`) | Added a `PageAyahRange` domain model; the Room projection is `PageAyahRangeRow` (mapped in `QuranRepositoryImpl`). `domain/` no longer imports anything from `data/`. |
| Home daily-content DAO coupling | `HomeViewModel` no longer injects `FastingDao`/`HadithDao`/`DuaDao`. Daily hadith/dua logic extracted to `GetDailyHadithUseCase`/`GetDailyDuaUseCase`; seeding moved into the repositories. No presentation ViewModel injects a DAO or `RepositoryImpl` anymore. |
| Theming (screens) | Raw `Color(0xFF…)` literals removed from ~20 feature screens into `NimazColors` tokens (exact hex; added `Success`/`Warning`/`Info`/etc. and `HadithCollectionColors`). Only bespoke design-token files remain (`tasbih/BeadDesign.kt`, `TasbihBeads.kt`, `onboarding/OnboardingArt.kt`). |
| Colour system (two-tier + centralised art) | Split colour into **Tier 1 `Palette.kt` (`NimazPalette`)** — the brand/semantic hue ramps (`Family+shade`) — and **Tier 2 `Color.kt` (`NimazColors`)** — semantic tokens that *reference* the palette. Removed 11 dead props (6 prayer `*GradientEnd`, `SajdaAyah`, `BookmarkSecondary`, `Voluntary`, `Late`, `Counter`); collapsed ~20 duplicate-hex groups to one palette entry each; migrated ~29 duplicate inline literals to pixel-exact tokens. Then **centralised ALL remaining art literals** out of component/screen files into the `theme/` package: `SkyColors.kt` (sky scene), `BeadColors.kt` (tasbih beads), `GlassColors.kt` (glass auroras), and `ArtColors.kt` (card/compass/names/onboarding/misc). **Zero static `Color(0xFF…)` literals remain outside `theme/`** (grep-verified; only computed-ARGB `Color(0x… or rgbLong)` forms remain). **No pixel changed** — structure/naming/dedup only; hues preserved verbatim. |
| Khatam realtime + duplication | Two nested-`collect` leaks removed: `QuranViewModel` nested `observeReadAyahIds(...).collect` **inside** `observeActiveKhatam().collect`, and since `collect` on a Room Flow never returns, the outer flow could never process a second emission — Home and the reader stayed pinned to the first active khatam until process death. `KhatamViewModel.loadKhatamDetail` likewise stacked a new, never-cancelled collector per call and left `isLoading` stuck true for a deleted khatam. Both now use `flatMapLatest`. The all-zeros `getKhatamStats()` stub became a real Flow. `observeJuzProgress` was added so `QuranJuzGrid` no longer recomputes juz progress client-side (two implementations that could drift). One-shot `Get*` use cases that had `Observe*` equivalents were **deleted rather than documented** — leaving both available is what let call sites silently opt into stale data. 14 inline private composables across the Khatam screens collapsed into 4 shared components (`KhatamProgressRing`/`KhatamProgressBar` atoms, `KhatamHeroCard`/`KhatamRowCard` molecules — `KhatamRowCard` and `KhatamCompactRow` share one private `KhatamRowShell` since #742, pinned by `KhatamRowsTest` — `KhatamJourneyTrail` organism) plus a `KhatamAccent` in the shape of `NamesAccent`. Create and Edit share one `KhatamFormScreen(mode)`. |
| Design system — semantic tones | Card surfaces no longer carry hand-rolled colours. `NimazCardTone` was renamed **`NimazTone`** and promoted to a vocabulary shared by `NimazCard` *and* `NimazBadge` (NEUTRAL/MUTED/ACCENT/PROMINENT/SUCCESS/WARNING/ERROR/TRANSPARENT), resolved in exactly two places — `NimazCardDefaults.tone()` and `NimazBadgeDefaults.colors()`. Every tone maps to an **opaque** Material role rather than a `surfaceVariant.copy(alpha = 0.4/0.5/0.6)` tint, so contrast is checked in both themes and `contentColorFor` yields a real `onXxx` for `LocalContentColor`. A `NimazCardLevel` (BASE/RAISED/NESTED) axis names the `surface`→`surfaceContainer`→`surfaceContainerHigh` ladder for NEUTRAL cards. ~14 feature areas (quran, khatam, prayer, fasting, settings, dua, hadith, tasbih, zakat, qaida, qibla, banners, about, search) were swept onto tones. See §8.1. |
| Design system — card separation | Separation is now chosen by **context**, not by fill: page-level `NEUTRAL` + `ELEVATED`; nested-in-a-card/sheet `OUTLINED` + `elevation = 0.dp`; selected-among-peers lets the fill carry state. `NimazSurfaceCard` (`surface` fill + 1.dp outline + 0 elevation) was **deleted** — in light mode `surface` and `background` are within a few percent luminance, so those cards barely read as cards. See §8.1. |
| Design system — one segmented control | **Three components drew the same inset pill row.** `NimazPillTabs` (organism, filled-primary, `Modifier.clickable`, `Role`-less) switched views on eight screens; `NimazSegmentedControl` (atom, icon per cell, per-cell tone, nullable selection, `Role.RadioButton`) chose a value on two; and the Qur'an redesign's phase 1 added a third, `NimazSegmentedTabs`, for the lifted-pill treatment the redesign wanted. Registry Open #15 had flagged the first two as a real risk of a caller reaching for the wrong one; the third made it worse. All three are now `NimazSegmentedControl`, with the differences that were real expressed as parameters — `purpose` (`VALUE` → `Role.RadioButton`, `VIEW` → `Role.Tab`) and `width` (`FILL` → equal shares, `WRAP` → sized to each label, which is what the Qibla, Tasbih, Themes and Bookmarks call sites needed) — plus the lift the redesign specified. `NimazPillTabs` and `NimazSegmentedTabs` are deleted along with their tests, and all eight call sites migrated. See §8.3. |
| Design system — badges/pills | `NimazBadge` absorbed the badge/pill/status-label family: `tone` × `NimazBadgeEmphasis` (FILLED/SOFT/OUTLINED/CUTOUT) × `NimazBadgeShape` (PILL/ROUNDED) × `NimazBadgeSize`, with `selected`/`selectedTone` collapsing the tab-pill pattern. `NimazLabelChip` (and its test) was deleted, as were the private duplicates `TabPill`, `CategoryTab`, `ExampleQuestionChip`, `CitedChip` and `CutoutBadge`. `BadgeType`/`StatusBadge` keep the Islamic domain palette as feature art via `NimazBadgeDefaults.feature()`. `NimazChip` and `NimazActionPill` were intentionally left alone — different jobs. See §8.2. |
| `PrayerTimeCalculator` injected into five ViewModels | `FastingViewModel`, `HomeViewModel`, `MonthlyPrayerTimesViewModel`, `NightWorshipViewModel` and `PrayerTimesViewModel` each injected the concrete `PrayerTimeCalculator` (then `core/util`, now `domain/prayer` in `:core:domain`). It is not a use case and not an interface, so it **cannot be faked** — every prayer-time path in five ViewModels was untestable without the real astronomical library, and the untestability was not theoretical: `FastingViewModel` called `getPrayerTimes(lat, lng)` and took **all four** calculation defaults, so Fast Tracker's suhoor and iftar ignored the user's method, school, high-latitude rule and per-prayer adjustments while Home honoured all four. Every one of those arguments has a default, so forgetting them compiled and produced plausible times for the wrong configuration. The seam is `PrayerRepository.observeCalculationSettings()` + `getDaySchedule(date[, settings])` + `getSunnahNightTimes(date[, settings])`, wrapped as `ObservePrayerCalculationSettingsUseCase`/`GetDayPrayerScheduleUseCase`/`GetSunnahNightTimesUseCase` in `PrayerUseCases`. `PrayerCalculationSettings` carries a **already-resolved** `ResolvedLocation`, so no caller can compute against the unset (0, 0). The four near-identical `combine` towers over six preference flows — and the three copies of `try { CalculationMethod.valueOf(s) } catch { MWL }` that came with them — collapse to one flow parsed once in the data layer. Pinned by `FastingPrayerSettingsTest`, which could not have been written before the seam existed. |
| Device seams — `Geocoder`, `FusedLocationProviderClient`, permissions, battery optimisation | `LocationViewModel` and `OnboardingViewModel` each built a `Geocoder` and a `FusedLocationProviderClient` from an injected `@ApplicationContext`, wrapped both in their own `suspendCancellableCoroutine`, branched on API 33 twice each, and flattened an `Address` into a display name with their own copy of the same four-way fallback. Neither ViewModel could be **constructed** on the JVM as a result — which is why both had zero tests, and why the location-search debounce shipped untested. `domain/repository/DeviceLocationRepository` (`currentCoordinates`/`search`/`reverseGeocode`), `PermissionChecker` and `PowerSettings` are the seams; `data/device/AndroidDeviceLocationRepository` is the single Android implementation, dispatching on the new `@IoDispatcher` so the knowledge that a geocode blocks lives where the geocode does. `LocationViewModel` is now Context-free and pinned by `LocationSearchDebounceTest`. `PowerSettings` also replaces the unchecked `getSystemService(POWER_SERVICE) as PowerManager` cast that both ViewModels ran from `init`. |
| Preferences abstraction | ViewModels no longer inject the `PreferencesDataStore` data class — they depend on the `domain/repository/SettingsRepository` interface (implemented by `PreferencesDataStore`, bound via `@Binds`). `UserPreferences` moved to `domain/model`. |
| 16-line Mushaf — dropped basmalah (7/7, #271) | The fidelity pass found `MushafLayoutMapper` collapsed a `line_number` group to its first row's type, so the **81 surahs** whose `surah_header` and `basmalah` ship on one `line_number` rendered header-only — the basmalah vanished. The mapper now emits each structural row as its own `MushafLine` (header then basmalah); ayah segments still concatenate. Pinned by `MushafLayoutFidelityTest` (real-data round-trip = 112 basmalah lines), `MushafLayoutMapperTest`, and `MushafLinePageTest`. |
| Mushaf pagination not script-aware (#325) | `MushafScript` supplied only a page *count*; every page→content mapping (the Page tab's juz table ending in a literal `604`, `ayahs.page`, `surahs.start_page`, a third copy of the Madani juz table in `QuranSurahListItem`) stayed Madani-only, so the 16-line layout still listed 604 tiles and khatam page progress/marking hit the wrong ayahs. The pure domain model `MushafPagination` is now the single source of truth for `totalPages`, page↔ayah lookups and juz page spans; it is derived per edition (`ayahs.page` vs `mushaf_layout_lines`) and re-derived reactively when the setting changes. The duplicate juz page tables were deleted. Pinned by `MushafPaginationTest`, `QuranPageGridTest`, `QuranJuzGridTest`. |
| Mushaf storage hardcoded to one edition | The line-accurate storage could only ever hold the 16-line IndoPak: the table was named `mushaf_layout_indopak16`, the glyph text lived in an `ayahs.text_indopak` **column**, and the layers tested for the edition by identity (`use16LineLayout = mushafScript == INDOPAK_16`, `when (script) { MADANI -> …; INDOPAK_16 -> … }`, `getIndopak16PageAyahRanges()`). Adding an edition therefore meant a schema change plus an edit at every branch site. Now `MushafScript` carries its own data (`totalPages`, `linesPerPage`, `textSource`, `isLineAccurate`) and storage is script-keyed — `mushaf_layout_lines(script, …)` + `mushaf_ayah_texts(text_source, ayah_id, text)` — so **an edition is data, not schema**: one enum entry plus its generated assets. Editions with identical glyphs share a text source (verified, not assumed). Migration `19_20`; pinned by `MushafScriptTest`, `MushafLayoutFidelityTest` (which iterates `MushafScript.entries`, so a new edition is covered automatically) and `MigrationTest.migrate18To20_…`. |
| Translation picker hardcoded to one entry | `QuranSettingsScreen` held a literal `listOf("Sahih International" to "sahih_international")` with a comment explaining how to hand-add more, while `QuranRepository.getAvailableTranslators()` — which had **no consumers** — derived a display name by `substringBefore(".")` on the id. The catalogue now lives in `domain/model/QuranTranslation.kt` (id, translator, language, RTL) in the shape of `QuranArabicFont`; the picker derives from it (`getAvailableTranslators()`, its only other reader, was removed unused), and `nz import --check` in the data repo fails if the Kotlin and corpus catalogues drift. 15 translations across 11 languages, all shipped in the content artifact since the lazy seeder retired at versionCode 385. |
| Arabic search matched nothing (#330) | `LIKE '%الله%'` returned **0 rows** for every Arabic query the app has ever run, and الله is in 1,746 verses. The corpus is fully vocalised (twelve codepoints where a keyboard gives six) and 77% of ayahs start with U+0671 ALEF WASLA — a different *letter* from U+0627, so stripping marks was never enough. It was invisible because an empty result list reads as "no results". Fixed by a folded FTS4 index **compiled into the content artifact** (`nimaz-data`#7) rather than built on-device, read by `data/local/search/ContentSearchIndex` through `@RawQuery` — the three tables are deliberately not Room entities, so they cost no identity hash and no migration. The folding is `domain/search/ArabicSearchNormaliser`, held to a generated fixture file shared with the data repository, because two implementations of one folding drift silently into "fewer results". FTS4 rather than FTS5: AOSP has never enabled the FTS5 module. See `SUBSYSTEMS.md` §5. |
| Four definitions of "no location set", one of them mixing coordinates | Onboarding has a Skip button and the location permission can be denied, so `(0, 0)` is reached in normal use — and twenty sites decided what that meant four different ways: `lat == 0 && lng == 0` (schedulers, bail), `lat != 0 && lng != 0` (Home, treat as unset), `lat != 0 \|\| lng != 0` (Qibla, treat as set), and **per-axis substitution** in both prayer-times ViewModels, `FastingViewModel` and three widget paths. The last is the outright defect: `latitude = if (lat != 0.0) lat else 53.3498` tests each axis alone, so a reader on the **equator** (Pontianak, Kismayo, Quito) kept their longitude and got Dublin's latitude, and one on the **prime meridian** (Accra, Greenwich, much of Algeria) kept their latitude and got Dublin's longitude — prayer times for a place nobody is. The disagreement mattered too: at `(0, 0)` the header asserted the hardcoded English string "Dublin, Ireland" over Dublin's times while the scheduler quietly declined to fire a single notification. `domain/model/PrayerModels.kt` now holds `FallbackLocation`, `isLocationSet` and `resolveLocation`, which falls back **whole** or not at all and rejects out-of-range/non-finite coordinates. The bail-out sites keep bailing — an adhan for a city the reader is not in is worse than no adhan — and `PrayerTimesUiState.isUsingFallbackLocation` lets the header show `location_using_default` instead of naming a city. Pinned by `ResolvedLocationTest`, whose last case scans the sources so the coordinate pair cannot be written out by hand again. |
| Qibla compass ignored magnetic declination | `QiblaCalculator.calculateQiblaDirection` returns a great-circle bearing from **true** north; `SensorManager.getOrientation` returns an azimuth from **magnetic** north. `QiblaViewModel` subtracted one from the other directly, so the needle was off by the local declination — near zero across western Europe (where it was invisible), but roughly -13° in New York, +15° in Seattle and Anchorage, +20° in Auckland and -25° in Cape Town. The "facing the qibla" confirmation has a **5°** threshold, so it fired while the reader was up to 25° off and refused to fire when they were correct. A `trueNorthMode` flag sat on `QiblaSettingsUiState`, defaulted to `true` and settable via `QiblaEvent.SetTrueNorthMode`, but **nothing read it**: the correction was designed and never wired. `QiblaCalculator.trueAzimuth`/`rotationToQibla` (pure, declination passed in) now do the reconciliation, fed by `android.hardware.GeomagneticField` at the resolved location and published as `QiblaUiState.magneticDeclination`. The correction is applied to the *azimuth*, not only to `rotationToQibla`, because `QiblaCompassWidget` derives both needles' screen angles straight from `animatedAzimuth`. Pinned by `QiblaCalculatorTest` — the feature previously had no tests at all. |
| Dates written in English order in every translation | Fifteen call sites each built their own `DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy")` (and a dozen variants). A pattern fixes the **field order**, not only the words, so all five shipped translations got English order with translated month names — German showed "Montag, Januar 5, 2026" where it writes "Montag, 5. Januar 2026", and Turkish put the weekday first where it writes it last. The two shared ones (`FULL_DATE_FORMATTER`, `MONTH_YEAR_FORMATTER`) were also top-level `val`s, so the formatter captured `Locale.getDefault()` at class-load; changing language in Settings recreates the activity but not the process, so those headers kept the *previous* language until the app was killed. `DateTimeExtensions.kt` now exposes `formatFullDate`/`formatLongDate`/`formatMediumDate`/`formatMonthYear`/`formatDayMonth`/`formatWeekdayDayMonth`/`formatWeekday`, each taking `locale: Locale = Locale.getDefault()` (read per call, formatter memoised per locale) and deriving its pattern from CLDR via `getLocalizedDateTimePattern`. Pinned by `DateTimeFormattingTest`, which asserts the ordering in German and Turkish and re-reads `res/values-*` so a new translation cannot ship uncovered. |
| Khatam streak always 0 | `khatam_daily_log` had exactly one writer, `logDailyProgress`, whose only reference anywhere was its own DI construction — nothing called it, so the table was empty on every install and both `currentStreak` and `longestStreak` were permanently 0 on the detail screen and in `KhatamStats`. The reading history was already on disk in the indexed `khatam_ayahs.read_at`, which **no query read**. `KhatamProgressCalculator.dailyLogsFrom` now buckets those stamps by local day and unions them with the table (`maxOf` per day, so a day in both sources doesn't double), fed by the new `KhatamDao.observeReadTimestamps`/`observeAllReadTimestamps`. Deriving rather than back-filling makes the streak correct for history, not just for reading done after the fix. Pinned by `KhatamProgressCalculatorTest`. |
| Settings screens showed a stale reciter / translation | `hiltViewModel()` scopes a ViewModel to the **nav back-stack entry**, so `QuranSettingsScreen` and the `SelectReciter`/`SelectTranslation` pickers it opens each ran their own `SettingsViewModel`. `loadSettings()` read every preference with a one-shot `.first()`, so the picker wrote DataStore and updated **its own** `_quranState` while the screen behind it kept the snapshot it took at construction — coming back showed the old reciter and the old translator until the screen was destroyed and rebuilt. `SettingsViewModel.observeQuranSettings()` now *collects* all twelve Quran preferences (three grouped `combine`s, because `combine` takes at most five typed flows) for the ViewModel's lifetime, the way `notificationSummary` already did for the notification rollup; DataStore is a singleton, so every instance sees the same live value whichever screen changed it. The optimistic `_quranState.update` in `onEvent` stays — it paints on the frame of the tap and the observer reconciles behind it. **That first fix covered only the Qur'an block**: the general (theme, language, Hijri offset), prayer (method, Asr, high-latitude rule, adjustments), notification, Dua and Hadith blocks were still `.first()` snapshots, so changing the theme or the calculation method on a sub-screen left the Settings hub behind it showing the old value. `loadSettings()` is gone: `observeSettings()` collects every block (grouped `combine`s, each `distinctUntilChanged` and `catchAndReport`ed on its own so one unreadable preference cannot stop the rest loading), with the same optimistic-update-then-reconcile shape. `SettingsObservedTest` pins it. See `SUBSYSTEMS.md` §6. |
| Arabic font size did nothing on the IndoPak editions | `MushafLineLayout` auto-fitted **each line independently**, shrinking from the requested size until it fit the width. The densest line of a 16-line page fits at none of the 18–42sp the slider offers, so every value collapsed onto the same width-determined size: the preference moved the Madani reader (`MushafContinuousText` uses it raw) and did nothing at all on the three IndoPak editions. It also meant lines on one page rendered at different sizes, which no printed Mushaf does. The page's densest line is now measured **once** at a reference size and `pageFitFontSize` (pure, `internal`, `MushafLinePageFitTest`) derives one size for the whole page — the fit-to-width size at the default preference, scaled proportionally from there. Above the default the page pans horizontally rather than shrinking back, because line accuracy is what the renderer exists for. See `SUBSYSTEMS.md` §5. |
| Hizb quarter marker on every verse, labelling four of them | `QuranAyahItem` rendered its quarter badge for every verse with a `rubNumber` — which is every verse, since `hizb_quarters` tiles 1..6236 — and then `when`-matched `rubNumber` against 1..4 as though it were the position within a hizb. It is the **global** quarter (1..240), so the four quarters at the very start of the Quran produced a label and the other 236 produced an empty string: no marker anywhere else in the book. `Ayah.quarterInHizb`/`hizbOfQuarter` derive the position and its hizb from the one counter (`AyahDivisionsTest`), and the `AyahWithText` projection now also carries each division's `start_ayah_id`, so a division a verse *begins* is distinguishable from one it merely falls inside — which is what a printed Mushaf marks. The `rukus` and `surah_structure` tables, shipped but read by nothing, drive a matching rukūʿ badge in the reader and a rukūʿ-count badge on `SurahListItem`. See `SUBSYSTEMS.md` §5. |
| Juz ayah boundaries wrong (#325) | `KhatamConstants.JUZ_AYAH_RANGES` had drifted — juz 7 off by one, juz 15-30 wrong by hundreds of ayahs (juz 30 started at 4090 instead of 5673) — so the Juz tab's khatam rings disagreed with the Khatam detail screen, which groups by the DB's `ayahs.juz`. Corrected and pinned by `KhatamJuzBoundariesTest`, which re-derives every boundary from the 114 surah ayah counts rather than restating the constant. |
| "Today" read straight from the clock in ten ViewModels | `TodayProvider` landed with the calendar/home rollover work, and twenty `LocalDate.now()` calls stayed behind it — six in ViewModel bodies (`Dua`, `Tasbih`, `Quran`, `PrayerTimes`, `PrayerTracker`, `Fasting`) and, worse, **nine as data-class defaults on UiState types**, which are evaluated once when the state object is constructed and never again. A `FastingCalendarUiState` built at 23:59 on 31 March stayed on March. Those defaults are now **required constructor parameters** — the compiler makes the ViewModel anchor the date through `TodayProvider`, which a test can fake and a midnight can move. `LocalDate.now()` appears nowhere in `presentation/viewmodel/` except in prose. |
| `AsrJuristicMethod` shadowing `AsrCalculation` | The presentation layer declared its own two-member Asr enum beside the domain's, with a hand-written `when` mapping between them — the same shape as the `HighLatitudeRule` shadow deleted above, and it survived that sweep. Deleted; `SettingsUiState`, `SettingsEvent` and `PrayerSettingsScreen` use `domain.model.AsrCalculation` directly, so the mapping table is gone rather than maintained. |
| `QaidaReaderViewModel` injected concrete data classes | It took `QaidaAudioManager` and, with `= null` defaults so tests could leave them out, `QaidaLessonAudioStore?` and `QaidaJourneyStore?` — every call a `?.`, every setting written to either the store or a session-only fallback, so the ViewModel had two code paths and tests only ever took the absent one. Now three `:core:domain` ports (`QaidaPlayback`, `QaidaLessonAudioRepository`, `QaidaJourneyRepository`, beside the `QaidaAudioState`/`QaidaLearningSettings` models), implemented and bound in `:feature:content`'s `ContentAudioModule` (rule 5); tests use mocks or `FakeQaidaJourney`. Its last public method beside `onEvent`, `resumeCell`, became state (`resumeCellId`); `savePosition`/`refreshCacheSize` had already become the `SavePosition`/`RefreshCacheSize` events. `LearnPrayViewModel` likewise injects `PrayerAudioPlayback`, not `PrayerAudioManager`. The journey file is unchanged — same `SharedPreferences` name and keys, so nothing migrates. |
| The audio engines were handed to screens whole | `QuranViewModel.audioManager` and `SettingsViewModel.adhanAudioManager` were public `val`s. The accepted pattern below permits a playback ViewModel forwarding the engine's `StateFlow` for live highlight and progress; it does not permit giving the screen `play`, `stop`, `setReciter` and `downloadAdhan` too — and `SelectReciterScreen` was calling `quranViewModel.audioManager.setReciter(...)` to preview a reciter, which no ViewModel test could reach. Both managers are `private`; the reciter preview is `QuranReaderEvent.PreviewReciter`, and `NotificationSoundScreen` reads three named `StateFlow`s (`adhanDownloadState`, `isAdhanPlaying`, `currentlyPlayingAdhan`) instead of the manager. |
| A calculation method the user did not choose, chosen silently | `SettingsViewModel` read the persisted method with `CalculationMethod.valueOf(...)` inside `catch (_: Exception)`, falling back to Muslim World League. `valueOf` is stricter than what the app persists — `fromString` accepts `"MWL"` and `"ISNA"` aliases — so a legitimately stored value could reset the user's method, and the exception carrying the only evidence was dropped. Now `CalculationMethod.parseOrNull` (which `fromString` delegates to) plus a `telemetry.error`, so the fallback still happens and is no longer silent. Same treatment for the high-latitude rule. |
| The longest form in the app lost on process death | `ZakatViewModel` held up to thirteen typed monetary figures in a `MutableStateFlow` and nothing else — no ViewModel in the app used `SavedStateHandle` — so a phone call during data entry returned the user to a blank form. The typed figures are mirrored into `SavedStateHandle` field by field (the state types are domain models; making them `Parcelable` to fit a `Bundle` would push a presentation storage concern into `domain/model`). Only input is saved — the result is recomputed on restore. |
| A ruling remembered only until the app was killed | The nisab basis rode in that same `SavedStateHandle`, which is a bundle, not storage: it survives process death and not a cold start. So the choice between the gold and silver nisab — thresholds roughly an order of magnitude apart, deciding whether zakat is owed at all — silently reverted to gold every time the app was fully closed. It is a `ZakatSettings` preference now (`zakat_nisab_type`), edited on `ZakatSettingsScreen` alongside the metal prices and the currency it belongs with, and observed by the calculator like the other three. |
| Four preferences rendered as if they were form fields | The nisab basis, both metal prices and the display currency sat in an accordion in the middle of `ZakatCalculatorScreen`, between the assets being typed and the liabilities about to be. Three of the four were already persisted preferences — looking up a gold rate is not part of calculating this year's zakat. They moved to `ZakatSettingsScreen` / `ZakatSettingsViewModel` (injecting the `ZakatSettings` seam, in the shape of `SearchSettingsScreen`), reachable from the calculator's top bar and the Settings hub. The calculator keeps a read-only row reporting the basis and its threshold — a reader who cannot see it cannot tell why the total says zero — and observes all four, so a settings change recalculates an open calculator through DataStore with no shared state between the ViewModels. |
| A Zakat error that only phones could see (#721) | `ZakatCompactContent` and `ZakatTabletContent` each re-declared the hero, subtotals, breakdown and action bar, and only the compact copy rendered `state.error` — so a failed calculation on a tablet showed nothing and offered no retry. Both layouts now take `state` + `onEvent` instead of the ViewModel and share `ZakatSummary`, `ZakatOutcome` (error, then breakdown) and `ZakatActions`; they differ only in arrangement. `ZakatCalculatorScreenTest` covers the error at tablet width. |
| Search result counts that disagreed with the results | `SearchStatsUiState` carried `quranCount`/`hadithCount`/`duaCount`/`surahCount` beside `totalResults`. `totalResults` counted `filteredResults`; the four counted the **unfiltered** per-corpus lists, so a HADITH filter over 3 hadith and 40 Qur'an matches reported `totalResults = 3` next to `quranCount = 40`. No screen read them, which is the only reason it never showed. Deleted rather than corrected — the filter chips already say which corpus is on screen. |
| Three forms that forgot what was typed on rotation (#704, #705, #741) | A `ViewModel` survives a configuration change; a composable's plain `remember` and its `LaunchedEffect` do not. `KhatamFormScreen` fired `StartCreate`/`StartEdit` from a `LaunchedEffect`, so every rotation blanked a new khatam or reloaded an edit from the stored row — `KhatamViewModel` now ignores a repeat of the form it already opened. `AddPresetScreen` kept its six fields in `remember`, borrowed the whole counter's `TasbihViewModel` to dispatch two events, and popped the entry in the same breath as dispatching the insert — clearing the `viewModelScope` the write ran in. It has its own `AddPresetViewModel` now: fields mirrored into `SavedStateHandle` (rotation and process death), the preset seeded once without overwriting what was typed during the read, and the screen leaving only on `saveComplete`, as the khatam form does. The reader's and Saved's note editors kept their draft in `rememberSaveable`, but the *host* decided whether the sheet existed with a plain `remember`, so the draft survived with nothing to show it; the hosts hold the open target as a saveable id. **Rule:** whatever decides that a form or sheet exists, and what it contains, must survive the same events as the draft — `rememberSaveable` or the ViewModel, never `remember`; and a form leaves on a committed write, never on a dispatched one. `KhatamViewModelTest`, `KhatamEditFormTest`, `AddPresetViewModelTest`, `AddPresetScreenTest`, `SavedScreenNoteRestorationTest`. |
| The reader thrown to the top of the surah on every return (#702) | Two effects in `QuranReaderScreen` ran on every new composition — back from Tafseer or Settings, a rotation — not only when their key changed. The load-on-enter effect re-dispatched `LoadSurah`, and `loadSurah` cleared the loaded surah and swapped the list for a spinner; the page-view effect saw `usePageView == false` (its restored value) as "just left Mushaf view" and scrolled to a saved list position that had never been written: item 0. `QuranReaderViewModel` now ignores a `LoadSurah`/`LoadJuz` *event* for the target already shown with its collector live (`isLiveTarget`) — a settings change still reloads through `loadSurah` directly, and leaving page view still reloads because a page took the target and cancelled the collector — and the page-view effect acts only when the value differs from the last one it saw (`lastPageView`, saveable). **Rule:** a `LaunchedEffect` is "this composition started with this key", never "the key changed"; act on a transition only when the previous value is held somewhere that survives. `QuranReaderPositionTest`, `QuranReaderViewModelPageLoadTest`. |
| The Mushaf popup deleting a bookmark it said was not there (#703) | The verse flows (`getSurahWithAyahs`, `getAyahsByJuz`, `getAyahsByPage`) come from the content database and read the bookmarked ids from the user database **once**, so a bookmark write never re-emitted them. The list view hid it with an optimistic update; the Mushaf pages render from `pageCache`, which nothing updated, so after the popup's own override was cleared it offered "Bookmark" on a bookmarked verse — and the toggle, which works from the database's truth, deleted it. The three flows now `combine` with `BookmarkDao.observeBookmarkedIds` (`withLiveBookmarks`), so the flag pass re-runs on a bookmark write while rows and translations are read only on the content flow's own emissions. **Rule:** a flow that joins two databases must observe both; a one-shot read inside `map` freezes that half. `QuranRepositoryImplMarksTest`, `BookmarkDaoTest`. |
| A reminder switch that armed nothing, and a reminder the prayer switch silenced (#700, #712) | The khatam form saved its Reminder switch and time onto the khatam row; the alarm is armed from the global preference that Settings › Notifications › Weekly edits, so a reminder switched on in the form never fired — **two sources of truth for one reminder, only one of them live**. The preference is now its own seam, `KhatamReminderSettings`, and the form edits it through `KhatamReminderUseCases` (seeded on open, written only when the reader touched the row, re-armed on change); the row's columns are kept for sync but read by nothing. Separately, `scheduleTodaysPrayerNotifications` returned early when prayer notifications were off or no location was set, before arming the khatam reminder — which needs neither — so both returns now arm it, and the midnight re-arm only when there is a reminder to re-arm. **Rule:** one setting, one store; a second screen that edits it goes through the same seam rather than keeping a copy. `KhatamReminderUseCasesTest`, `KhatamViewModelFormTest`, `PrayerNotificationSchedulerTest`. |

### Open (still to do — do not copy)

**Learn to Pray release gates:** all lesson UI, meanings, posture and audio strings have
complete keys in en/de/fr/id/ms/tr, without translation suppressions or non-translatable
declarations. Canonical Arabic and transliteration are explicitly present in every locale.
Human language review and qualified religious review remain required; resource coverage alone
does not validate either. Reviewed canonical recitations should move into the content artifact
before expanding this app-owned course.

The owner approved the female visual set: upper-chest stacked hands, hands-on-thighs bow,
natural compact sujud with tucked toes and slightly lifted elbows, and aligned sitting mat.
The bow's hand placement remains an editorial variant without a supporting reference; do not
attribute it to the male ruku narration. Product approval is not scholarly/anatomical sign-off.
Seven recitations have sourced streaming audio; seven unmatched passages are explicitly
unavailable pending exact recordings. See SUBSYSTEMS.md §1 for playback and source mapping.
Device review must cover playback, TalkBack, 200% fonts, rotation, light/dark and tablet.


| # | Area | Deviation | Canonical fix |
|---|------|-----------|---------------|
| 2 | Design system | `EventCard` (organism) and `IslamicEventCard` (molecule) both render occasion cards. `IslamicEventCard` migration onto `EventCard` and reconciling `HijriDateCalculator.EventType` with `EventOccasion` is deferred. | See `docs/superpowers/specs/2026-07-24-event-cards-and-celebration-routing-design.md` §8 for the spec. Migrate `IslamicEventCard` onto `EventCard` and unify event-type enums. |
| 3 | Theming | Bespoke per-item gradient palettes still hold raw `Color(0xFF…)` literals: `hadith/HadithCollectionScreen.kt` (`getBookGradient`, per-collection pairs) and `tasbih/BeadDesign.kt` (bead style gradients). These are centralized design tokens, not scattered ad-hoc colors. | Relocate into `NimazColors` (e.g. `HadithCollectionColors`, `TasbihBeadStyles`) preserving exact hex; do under visual review. |
| 4 | Design system | **A tone carries container + content, but not a border.** A card that needs a stroke therefore falls back to an explicit `colors = NimazCardDefaults.colors(container = …, border = …)` — 10 files do this today. This is the most likely re-entry point for colour drift. | Add a border to the tone resolver (e.g. a `bordered: Boolean` / `outline` argument on `NimazCardDefaults.tone()`), then convert those call sites back onto `tone`. |
| 5 | Design system | **`BadgeType` hardcodes English labels** (`BadgeType("Sahih", …)`, `"Not Fasted"`, …) as a plain `String` on the sealed class. That blocks `StatusBadge` adoption anywhere localized strings are required, so those places still hand-roll a badge. | Change `BadgeType.label` to a `@StringRes Int` resolved at the composable, add the strings to `strings.xml` (plus translations), and migrate the remaining hand-rolled status labels onto `StatusBadge`. |
| 6 | Design system | **`NimazCard`'s `OUTLINED` branch silently ignores `elevation`.** It renders Material's `OutlinedCard`, which has no elevation slot, so `NimazCard(style = OUTLINED, elevation = 0.dp)` compiles and does nothing (harmless today because 0.dp is what OutlinedCard already does — but `elevation = 4.dp` would also be a no-op). | Either honour `elevation` by routing OUTLINED through `Card(border = …)`, or make the parameter unrepresentable for that style. |
| 7 | Design system | **~47 call sites still pass `style = NimazCardStyle.FILLED` explicitly** and have not been triaged against the light-mode visibility problem (§8.1) — some are deliberate flat cards, some are probably page-level cards that should be `ELEVATED`. | Triage per screen under visual review; convert the page-level ones to `NEUTRAL` + `ELEVATED` and drop the redundant `style =` from the rest (FILLED is already the default). |
| 8 | Design system | **The tone/badge migration is verified by the Kotlin compiler and unit tests only.** No visual or on-device verification has been done, so a tone that resolves to the wrong role on a particular screen would not have been caught. | Walk the migrated screens in light *and* dark on a device (or drive the `NimazCard`/`NimazBadge` `@Preview` showcases, which render both themes) before this reaches a release branch. |
| 9 | Announcements | **Dismissed announcement IDs are never pruned.** `dismissed_announcement_ids` is a bare `Set<String>` with no expiry metadata, so the set grows unbounded. Expired announcements can theoretically resurface if re-sent after the expiry window passes and the app was never re-downloaded. | Add expiry timestamps to dismissed IDs (e.g. `Map<String, Long>` where value is the expiry epoch ms); prune entries past the threshold on `ObserveActiveAnnouncementUseCase` observes / app startup. |
| 10 | Prayers / calendar | **Hijri date offset inconsistency.** Only `HijriDateCalculator.today(offsetDays)` supports the user's `hijriDayOffset` preference; other helpers like `isTodayRamadan()`, `daysUntilNextRamadan()`, etc. ignore it. **Narrowed:** the Ayyam al-Beed countdown honours it as of `GetDaysUntilAyyamAlBeedUseCase`, and `HijriSettings` is the narrow seam that makes passing it to the next helper cheap. The Islamic calendar screen honours it too (C6): `CalendarViewModel` reads `HijriSettings` and passes `offsetDays` to every `CalendarUseCases` builder and projection, so its grid, selected-day Hijri date and event days agree with Home and the widgets. **Narrowed again:** the fasting tracker and the monthly prayer table now go through `UserHijriCalendar` (`:core:domain`, `domain/calendar/`), whose `hijriOf(date, offsetDays)` / `isRamadan(date, offsetDays)` / `ramadanDays(hijriYear, offsetDays)` take the offset as a **required** parameter — so `FastingViewModel` decides Ramadan day N, RAMADAN-vs-VOLUNTARY and the make-up fast by the user's calendar, and `MonthlyPrayerTimesViewModel`'s Ramadan badge, per-row Hijri dates and PDF/Ramadan export range move with the offset. What remains is the no-argument `HijriDateCalculator` helpers (`isTodayRamadan`, `daysUntilNextRamadan`, `daysRemainingInRamadan`) and `RamadanCountdown.startsOn`, which is the tabular start date. This can cause the offset to apply to event matching but not to other Hijri date displays. | Audit `HijriDateCalculator.*` methods that should accept the offset parameter (any that read "today" or compute relative dates); add `offsetDays` parameter to `Ramadan` helpers and pass it through call sites. |
| 11 | Quran / 16-line Mushaf | **Sajda & rukūʿ markers are not shown in the line-accurate views.** The shipped glyph text and layouts carry no sajda (۩) or rukūʿ (۞) glyphs or line types (verified in 7/7, #271), so `MushafLineLayout` renders the printed word glyphs faithfully but overlays no sajda/rukūʿ medallions. The metadata itself is no longer missing — sajda lives in `sajdas`, the sections in `rukus`, and the ayah-keyed reader (`QuranAyahItem`) now badges both, plus the hizb quarter, on the verse that opens each. The gap is the line-accurate renderer, which is keyed by printed line rather than by verse and so has nowhere to hang a per-verse badge. | Regenerate the IndoPak assets with sajda/rukūʿ spans (or a `sajda`/`ruku` `line_type`), map them in `MushafLayoutMapper`, and draw a marker in `MushafLineLayout`; extend `MushafLayoutFidelityTest` to pin the known sajda ayahs. Needs asset regeneration + visual review. |
| 12 | Quran / 16-line Mushaf | **A raw page number is not equivalent across Mushaf editions.** A page `Int` means a different slice of the Quran in the 604-page Madani scheme vs. the 548-page IndoPak-16 scheme (unrelated pagination). In-app navigation is safe as of #325: "Continue reading" resolves by surah/ayah (`ContinueReadingCard.onClick` → `onNavigateToQuranAyah(lastSurah, lastAyah)`, `lastReadPage` is display-only), and every in-app page surface — the Page tab grid, its juz sections, the surah page ranges, the jump-to-page field and the reader's page content — now resolves through the active edition's `MushafPagination` rather than the Madani tables. The one real gap is `AnnouncementRoutes.parameterisedAnnouncementRoute`'s `quran/page/N` deep link: it validates against `MushafScript.MAX_TOTAL_PAGES` (now 847, the largest edition) and the reader then clamps to the active edition's count, so it can't crash, but a server-sent page deep link can land the reader on unrelated content if the user's active script differs from the one the link was authored against. Accepted as v1 scope — announcement payloads are first-party/curated, not user input. | If this becomes user-facing (e.g. shared deep links), anchor `quran/page/N` by surah/ayah instead of raw page, or tag the page number with its edition in the route. |

| 13 | Quran / search | **An install made before the index shipped never gets one.** `createFromAsset` copies the artifact exactly once, and neither a Room migration nor a content patch can add a table — so the folded search index reaches fresh installs only. Those installs fall back to the `LIKE` queries, which is the search they already had: working for Latin scripts, empty for Arabic. The repositories ask `ContentSearchIndex.isAvailable()` rather than assuming, so nothing crashes and nothing lies. | Either build the index once in a background `WorkManager` job when it is missing (the folding is already in Kotlin; the cost is ~150k documents written off the critical path, and the reason the *previous* attempt failed was doing it synchronously at first launch), or accept that it lands with the next reinstall. Needs a decision, not just code. |
| 16 | Design system | **The app disagrees with itself about what `SUCCESS` and `WARNING` look like.** `NimazBadgeDefaults` maps them onto `colorScheme.tertiary` / `secondary`, which in this theme are **deep purple** and **brand gold**. `NimazSwitch` maps `SUCCESS` onto the green `NimazColors.Success`. `NimazToneColors` (the atom-layer resolver) takes the green/amber side, so the fasting screen's "Fasted" control matches its calendar legend. This was caught on an emulator after every gate passed green — a purple "Fasted" pill beside a green "Fasted" legend dot, which no test asserts about. | **Mostly converged.** Green/amber is canonical: `NimazBadgeDefaults`' `solid`/`container` use `NimazColors.Success`/`Warning`, and its `SUCCESS`/`WARNING` text colour now *delegates* to `NimazToneColors.foreground` (which resolves the light-mode ink — the prayer-tracker UX fix, with before/after renders of every badge tone). Remaining: delete the badge's private `solid`/`container` copies in favour of `NimazToneColors`. |

> **Accepted patterns (NOT deviations):**
> - **Mushaf editions and Quran translations shipped as seeded JSON assets, not in the prepackaged DB** (sub-task 2/7 of #263, extended when the catalogue grew to 4 editions + 15 translations) — **resolved at versionCode 385**. Each edition's glyph text + layout, and each translation's verses, were populated at runtime by `MushafLayoutSeeder` / `QuranTranslationSeeder` from `assets/quran/`, with the migrations creating only the empty tables. The alternative — regenerating `assets/database/nimaz_prepopulated.db` — was rejected at the time because it was a ~147 MB Git-LFS blob that `createFromAsset` copies **only on fresh install**, so baking the data in would (a) never reach existing installs and (b) grow the LFS asset by tens of MB. What dissolved the trade-off was the prepackaged DB ceasing to be a tracked blob: it is now a hash-pinned artifact fetched from **arshad-shah/nimaz-data**, regenerated per release, and `ContentPatchSeeder` carries corrections to existing installs. Both seeders and their ~30 MB of assets were retired (`docs/retirement.yaml`); `QuranRepositoryImpl` no longer seeds on read, and `seededTranslationId(...)` survives as `translationId(...)` for its catalogue normalisation alone. The line-accurate read path (`getMushafLayoutByPage` → `MushafLayoutMapper` → `MushafPageLayout` domain model → `GetMushafPageLayoutUseCase`) is unchanged and still keeps the layers clean. See `SUBSYSTEMS.md` §5/§7 and `DATA_RETIREMENT.md`.
> - **16-line renderer, now user-selectable & persisted** (sub-tasks 5/7 + 6/7 of #263, #270). The line-accurate renderer (`MushafLineLayout` + `MushafLinePage`) is integrated into the reader pager via the `ReaderMushafPage` helper, gated on `QuranReaderUiState.use16LineLayout`. As of 6/7 that gate is driven by a persisted preference: `SettingsRepository.quranMushafScript` (DataStore key `quran_mushaf_script`, a `MushafScript` enum-name string, default `MADANI`) is folded into `QuranReaderViewModel` state (then `QuranViewModel`'s), where `use16LineLayout` and `totalPages` are **computed from** `mushafScript` (single seam — no drift between "which renderer" and "how many pages"). The "Mushaf Script" dropdown in `QuranSettingsScreen` (`SettingsEvent.SetMushafScript`) writes it; the reader's pager count, dual-page spread count, and the Quran-home jump-to-page all read `state.mushafScript.totalPages` (604 vs 548), and deep-link page bounds validate against `MushafScript.MAX_TOTAL_PAGES`. It stays **off by default**, so the Uthmani/604 view is unchanged unless the user opts in. The renderer is covered by Compose previews and, as of 7/7 (#271), Robolectric render tests (`MushafLinePageTest`), a data-fidelity suite over the shipped assets (`MushafLayoutFidelityTest`), and a generated per-page pass/fail sheet (`docs/quran/16-line-fidelity-sheet.md`). See `SUBSYSTEMS.md` §5/§6.
> - **`LocalInAppUpdateManager` stays a CompositionLocal** — the Play in-app update flow needs an
>   `Activity` to start, so routing the manager through a ViewModel would put an Activity
>   reference in one, which is worse than the coupling it removes. The *decision* the About screen
>   makes from `UpdateState` is not exempt: which label, which icon, whether a tap does anything
>   used to be four parallel `when` expressions inside `UpdateStatusItem`, next to the lambda that
>   performed the click, so none of it could be asserted — including whether a **failed** check
>   was still tappable. That moved to `updatePrompt()`
>   (`presentation/viewmodel/about/UpdatePrompt.kt`) and is unit-tested. Only the manager handle
>   itself is reached through the composition. **An install that did not come from Play is
>   `UpdateState.NotFromPlay`, not `Error`**: Play answers a sideload or a debug build with
>   `ERROR_APP_NOT_OWNED`, and reporting that as a failure left About reading "Check failed" in
>   red for the install's whole life, and filed a crash report each time (#790).
> - **Flag emoji on the Location screen** — the Location screen renders country flags as emoji,
>   the one sanctioned exception to the "Material icons via `NimazIcon`, no emoji" rule (§7).
>   Bounded to curated cities in `CityCatalog.kt` / `LocationScreen.kt`; do not generalise.
> - Exposing multiple `StateFlow`s from one ViewModel for distinct sub-screens (list/detail) is
>   the house style (see `AsmaUlHusnaViewModel`). Do **not** "consolidate" them into one mega-state.
>   A detail on its own back-stack entry is the exception — it gets its own ViewModel (§4.1).
> - Audio-playback ViewModels (`QaidaReaderViewModel`, `QuranReaderViewModel`, `QuranRecitationViewModel`, `SettingsViewModel`)
>   forward the audio engine's `StateFlow` (`audioManager.state`, `adhanAudioManager.downloadState`)
>   to the UI for live highlight/progress/download state. This is an intentional, consistent
>   pattern for playback features — not a leak to "fix". **What is forwarded is the flow, never
>   the manager:** the manager itself is `private` in every one of them, and a screen that needs
>   to *drive* playback dispatches an event (see the §9 row on the audio engines above).
> - **`SyncViewModel` imports `data.sync.*`** — `ConnectionState`, `SyncSignal`, `SyncPayload`,
>   `SyncCategory`, `NearbyConnectionsManager` and the two transfer helpers. Accepted, for the
>   same reason as the audio engines: peer-to-peer transfer is a stateful transport session, not
>   a query, and `ConnectionState` is a sealed value type the screen renders directly. It is
>   deliberately the *only* such ViewModel; a new feature does not get one by pointing at this.
> - **Domain→`core.navigation.Route` coupling — RESOLVED.** `AnnouncementAction.NavigateToFeature` carried a `Route`, `ResolveAnnouncementRouteUseCase` took a `(String) -> Route?` resolver, `Proof` carried a `Route`, and `UnifiedBookmark` imported one it never used. Domain no longer names `Route` at all. `NavigateToFeature(routeKey: String)` carries the raw key and the use case takes an `isKnownFeatureKey: (String) -> Boolean` predicate, wired in `AnnouncementModule` as `{ announcementRoute(it) != null }` — nothing outside domain ever read the resolved value, so validating the key was the only real requirement. `Proof.target: ContentTarget` (`domain/model/ContentTarget.kt`) names the *content* — an ayah or a hadith id — and `ContentTarget.toRoute()` (`core/navigation/ContentTargetRoutes.kt`) maps it at the presentation edge, in `NavGraph`, so screens are free of the route graph too. The arrow now points inward: navigation depends on domain, never the reverse.
> - **Domain→Android via `PrayerNotificationScheduler` — RESOLVED.** `RescheduleNotificationsUseCase` constructor-injected `core.util.PrayerNotificationScheduler`, which pulls in `AlarmManager`, `Context`, `NotificationCompat`, `R` and `@ApplicationContext`. An import census of `domain/` never showed it, but the domain layer depended on Android **transitively**. It is now behind the `PrayerAlarmScheduler` port (`domain/repository/PrayerAlarmScheduler.kt`), a sibling of `WidgetRefresher` and `CompassSensors`; `PrayerNotificationScheduler` implements it and is bound in `RepositoryModule`. The method no longer has default argument values: the launch and reboot re-arms silently took them (MWL, Standard Asr, no adjustments, Friday reminder off), so every caller now goes through `RescheduleNotificationsUseCase` and an omission is a compile error. `preReminderMinutesByPrayer` / `enabledPrayerTypes` moved with it, from `core/util/PrayerNotificationPrefs.kt` to `domain/repository/PrayerNotificationPrefs.kt`: they were always pure `SettingsRepository` extensions over domain types, only misplaced.
> - **`announcement_route_rejected` fired from presentation, not domain** — the `announcement_route_rejected` analytics event is logged from `HomeViewModel`, not from `ResolveAnnouncementRouteUseCase`, to keep the domain layer free of `AppAnalytics` dependencies. HomeViewModel fires it when a non-empty announcement route resolves to `null` (unparseable or out-of-range).

---

## 10. Recipe — add a new feature end-to-end

1. **Domain models** — `domain/model/XxxModels.kt` (immutable data classes/enums).
2. **Repository interface** — `domain/repository/XxxRepository.kt` (domain types only).
3. **Room** — add `XxxEntity` (`entity/`) and `XxxDao` (`dao/`) in **`:core:database`**; register
   the DAO in `NimazDatabase` and provide it in `DatabaseModule`, which lives in that module now.
   Add a migration if the schema changes.
4. **Repository impl** — `data/repository/XxxRepositoryImpl.kt` in **`:core:data`** with
   `toDomain()/toEntity()` mapping. Bind it with `@Binds` in **`DataBindingsModule`**, in the same
   module — not in `:app`'s `RepositoryModule`, which now holds only bindings whose implementation
   cannot leave `:app`.
5. **Use cases** — `domain/usecase/XxxUseCases.kt` in **`:core:domain`** (wrapper + per-operation
   classes). Provide the wrapper with `@Provides` in `UseCaseModule`, in that module.
6. **ViewModel** — `presentation/viewmodel/XxxViewModel.kt` (`@HiltViewModel`, inject
   `XxxUseCases`, `StateFlow<XxxUiState>` + sealed `XxxEvent` + `onEvent`).
7. **Screen** — `presentation/screens/xxx/XxxScreen.kt`, collecting state with
   `collectAsStateWithLifecycle()` and reusing shared components + theme.
8. **Navigation** — add a `@Serializable` `Route.Xxx` and a `ScreenTags.XXX` entry in
   **`:core:navigation`**, then register the destination with
   `taggedComposable<Route.Xxx>(ScreenTags.XXX)` inside your feature's **`XxxGraph.kt`**, beside
   the screens it registers. Never in `NavGraph.kt` — that has registered nothing since PR 11 of
   #551 and only calls each feature's graph function — and never a bare `composable`, which
   leaves the screen untestable. `EveryRouteIsRegisteredTest` compares the declared and
   registered sets in both directions, so a missed registration is a red build rather than a
   blank screen.
9. **Telemetry** — inject `Telemetry` (never call `AppAnalytics`/`CrashReporter`; §6.1, enforced
   by `MonitoringSeamGuardTest`). Add `Feature.XXX` / `Action.XXX` constants to the catalog in
   the same commit as the call site. For anything a user waits on, add a `PerfMonitor.Traces`
   constant and start it in the same commit — `TraceCatalogueReachabilityTest` fails on a
   declared trace nothing calls. Pick the shape by what you are measuring: a `suspend` call is
   `telemetry.trace(Traces.XXX) { … }`; a `Flow` the screen collects for its lifetime is
   `flow.traceFirstEmission(telemetry, Traces.XXX)`, because a block trace around the collection
   measures how long the user *looked* at the screen. `SUBSYSTEMS.md` §9.1 has the full table.
10. **Tests** — unit-test the ViewModel (fake use cases, `RecordingTelemetry`) and the use cases
    (fake repository); DAO/repository tests where logic warrants. Tests live in the same module
    as their subject — `internal` is module-scoped, so a test left behind in `:app` stops
    compiling, which is the boundary telling you the coupling is real.
11. **Docs** — update the doc that owns the area **in the same commit** (`NAVIGATION.md` §3 for
    the route; `SUBSYSTEMS.md` §0 for any Service, Worker, widget, channel or DataStore file),
    then `python3 scripts/check_docs.py`.
12. **Verify** — `./gradlew :feature:xxx:check`, `./gradlew :app:compileDebugKotlin`,
    `./gradlew :app:testDebugUnitTest`. If you touched navigation, also
    `./gradlew :app:assembleDebugAndroidTest` — `FeatureNavigationTest` names `ScreenTags`
    constants directly, and none of the other gates compile `androidTest`.

### If the feature needs its own module

Steps 1–12 assume the feature lives in an existing `:feature:*`. A genuinely new product area
gets its own module, and that is **five** files plus four registrations — miss one of the four
and `FeatureModuleRegistrationTest` fails, which is why it exists:

1. `feature/xxx/build.gradle.kts` — apply `nimaz.android.feature`, set `namespace`, and depend on
   `:core:{domain,common,ui,navigation}`. Add `:core:data` **only** if you genuinely import from
   it; three modules currently declare a dependency they never use. A `@HiltWorker` also needs
   `ksp(libs.hilt.work.compiler)` in its own module — omitting it compiles and fails at *runtime*
   with `NoSuchMethodException`.
2. `include(":feature:xxx")` in `settings.gradle.kts` — the source of truth the registration test
   reads.
3. `implementation(project(":feature:xxx"))` in `app/build.gradle.kts`, since only `:app` may
   depend on a feature.
4. The four registrations: `PresentationSourceRoots.ALL` (or four cross-module scans stop
   covering it), `inputs.dir` in `app/build.gradle.kts` (or those scans stay `UP-TO-DATE` and
   never run), `coverageModules` (or reported coverage *rises* by measuring less), and
   `CrossFeatureViewModelGuardTest.MODULE_OF` (or its screens are exempt from the rule).
5. `XxxGraph.kt` — the `NavGraphBuilder` extension, called from `NavGraph.kt`.

Two things that cannot travel into a feature module: **`BuildConfig`** (a library's carries only
its own fields — take app identity as a constructor parameter, or read it via `LocalAppIdentity`)
and **the app's `R`** (with `nonTransitiveRClass=true`, `R.string.*` lives in `:core:ui`, so
import `com.arshadshah.nimaz.core.ui.R`). Where an implementation is genuinely pinned to `:app`,
move a **port** rather than the class — `AppUpdateController`, `QuranPlayback` and
`PrayerAlarmScheduler` are the three worked examples.

---

## 11. Build & verify

```bash
# Compile (runs KSP → validates Hilt + Room wiring). Fastest correctness gate.
./gradlew :app:compileDebugKotlin

# Unit tests
./gradlew :app:testDebugUnitTest      # or: ./gradlew test

# Lint — CI-blocking, and slow (~10 min). A lint *error* fails the PR check.
# It is the only gate that catches LocalContextGetResourceValueCall (a context.getString
# inside a composable, which will not re-resolve across a configuration change) and
# MissingTranslation (a new string missing from a shipped locale). A pass-through string
# with genuinely nothing to localise declares translatable="false" rather than shipping
# identical copies to five locales.
./gradlew :app:lintDebug

# Convention-plugin tests (Gradle TestKit). An included build's tasks only run when asked
# for by name, so this is NOT covered by :app:testDebugUnitTest.
./gradlew :build-logic:convention:test

# Full CI lane (convention-plugin tests + Gradle tests + lint), as run on PRs
bundle exec fastlane android test

# Debug APK
./gradlew assembleDebug
```

### Dependency updates

`.github/dependabot.yml` asks for version updates weekly, against `dev`, for Gradle (the
`libs.versions.toml` catalog), the Worker's npm packages and the GitHub Actions in
`.github/workflows` (#804). Minor and patch bumps come grouped into one PR per ecosystem; a
major bump comes alone. None merges itself: each goes through the full gate above, and a
PR that bumps Kotlin must bump KSP and the Compose compiler plugin with it (they move in
lock-step), or it is closed and done by hand. `:core:rail` is vendored
(`core/rail/RAIL_VERSION`): a Dependabot PR that touches it is closed and the fix made upstream.
A Dependabot run sees only *Dependabot* secrets, so the content-repo App secrets must exist there
too or `fetchNimazData` passes only on a Gradle-cache hit — see
[`CONTENT_REPO_AUTH.md`](CONTENT_REPO_AUTH.md#dependabot).

Requires JDK 21 and an Android SDK (compileSdk 37.2 — the `platforms;android-37.2` package). Set `sdk.dir` in `local.properties` or
`ANDROID_HOME`.

### Modules

Twenty-two modules plus `:baselineprofile` — the finished state of #551 (seven `:core:*`,
twelve `:feature:*` and `:app`), `:core:rail`, the vendored scrollbar library, and
`:feature:stats`, the first feature module written as one rather than extracted:

| Module | Plugin | What it holds |
|---|---|---|
| **`:core:domain`** | `nimaz.jvm.library` | The whole domain layer — models, repository *interfaces*, use cases, `domain/search`, and the four pure calculators domain depends on (`domain/time`, `domain/calendar`, `domain/worship`, `domain/prayer`). **Pure JVM: no AGP, no Android SDK on the classpath.** |
| **`:core:common`** | `nimaz.android.library` | `core/common` (formatting helpers with no feature attached), `core/monitoring` (the `Telemetry` seam and its Firebase wrappers) and `core/text` (`StringProvider`). Depends on `:core:domain` and Android. **Below `:core:ui`, so no `R`.** |
| **`:core:database`** | `nimaz.android.library` + `nimaz.android.hilt` | Both Room `@Database` classes, every entity and DAO, the migrations, the user-data slice, the content-artifact installer, and the exported `schemas/` with the `room.schemaLocation` arg that writes them. |
| **`:core:datastore`** | `nimaz.android.library` + `nimaz.android.hilt` | Both Preferences DataStore files — `PreferencesDataStore` and its `PreferenceCodec` registry, and the announcement store. Implements the fourteen `SettingsSeams` interfaces (`KhatamReminderSettings`, which the khatam form and the notification scheduler share, is the newest), which live in `:core:domain`, so a feature depends on the seam it needs rather than on this. |
| **`:core:data`** | `nimaz.android.library` + `nimaz.android.hilt` | Eighteen of the nineteen repository implementations, the `data/device`, `data/text` and `data/ai` slices, and the announcement store's repository. It is the only module that sees both `:core:database` and `:core:datastore`, which is what lets every other module depend on a `:core:domain` interface instead of on a DAO. |
| **`:core:ui`** | `nimaz.android.library` + `nimaz.android.compose` | The design system — 54 atoms, the generic `Nimaz*` molecules, `theme/`, `foundation/`, `presentation/model` and `core/share` — plus **`strings.xml` and its five translations, `colors.xml` and the eight fonts**. The first module to own `res/`, which is why every other module now spells resources `com.arshadshah.nimaz.core.ui.R`. |
| **`:core:navigation`** | `nimaz.android.library` + `nimaz.android.compose` | The route vocabulary — `Routes.kt`, `ScreenTags`, `taggedComposable`, `ContentTargetRoutes`, and the announcement and help deep-link grammars. Every feature module needs it to declare its destinations. **It may not import `presentation.screens`, `presentation.viewmodel` or `:core:ui`** — a `Route` carries a destination's identity, never its label. `NavGraph.kt` itself is still in `:app`; it is decomposed in PR 12. |
| **`:core:rail`** | `nimaz.android.library` + `nimaz.android.compose` | **Rail**, the Compose scrollbar library, vendored verbatim from `arshad-shah/rail` (commit in `core/rail/RAIL_VERSION`) so it can be validated in the real app before it is published. Compose foundation/UI/animation only. **Only `:core:ui` depends on it**, as `implementation`: screens use `NimazScrollbarBox`, never Rail directly. Do not edit it here — fix upstream and re-copy. |
| **`:feature:widget`** | `nimaz.android.library` + `nimaz.android.hilt` + `nimaz.android.compose` | The six Glance widgets, their receivers, the tick receiver and six Workers — plus their manifest entries, `widget_colors.xml`, the `ic_widget_*` drawables, the preview layouts, the provider descriptors and the seventeen strings nothing else uses. **The first feature module**, chosen because it has zero `presentation/` imports. |
| **`:feature:onboarding`** | `nimaz.android.feature` | The first-run flow — `screens/onboarding` and `viewmodel/onboarding`. **Extracted with nothing to unpick**, because `OnboardingViewModel` already took two settings *seams* and three domain ports rather than `SettingsRepository` and the Android APIs behind it. The reference shape for the modules still to come. |
| **`:feature:about`** | `nimaz.android.feature` | About, Help and More — one module, because they are one destination: `AdaptiveMoreScreen` puts all three in a single list-detail scaffold and `aboutGraph` registers every route for all three. Six couplings to `:app` had to be unpicked; its build file lists them. **AboutLibraries stays in `:app`** — the plugin reads the applying project's runtime classpath, so applying it here would silently shorten the licence list. |
| **`:feature:tools`** | `nimaz.android.feature` | The zakat calculator and its history — `screens/zakat`, `screens/tools` and `viewmodel/tools`. Nothing to unpick: `ZakatViewModel` reads the `ZakatSettings` seam, and its screens draw on `:core:common` and `:core:ui` only. At 1,368 lines of screens it is less than half of `:feature:about`'s 3,467, and `:feature:about` still needed six couplings resolved — size is not what decides this. |
| **`:feature:calendar`** | `nimaz.android.feature` | The Islamic calendar — one screen, one ViewModel, plus `IslamicEventCard`, which nothing else names. Small enough to question and it still earns a module: folding it into a neighbour would create the coupling the split exists to remove. `IslamicEvent` is a `:core:domain` model, so sharing it with `fasting`/`prayer`/`settings` is not a feature-to-feature edge. |
| **`:feature:search`** | `nimaz.android.feature` | Local library search and the opt-in Ask-with-Proof screen. **The only feature with a network dependency, and none of it is in the module** — the Worker client, its DTOs and `IntegrityTokenProvider` are `:core:data`, reached through `AiRepository`. Proof resolution reads Quran and Hadith content owned by other features, through repositories; `moduleBoundary` makes the alternative impossible. |
| **`:feature:content`** | `nimaz.android.feature` | The library — duas, hadith, qaida, the ninety-nine names, the names of the Prophet, the prophets, and the catalog shell they share. **Eight `screens/` packages in one module, because `viewmodel/content` is one package they all drive.** The concrete case behind "the module boundary follows the ViewModel axis, not the `screens/` axis". `QaidaAudioManager` came with it. |
| **`:feature:tracker`** | `nimaz.android.feature` | What the user *did*: prayer tracking, fasting and the tasbih counter, behind one `viewmodel/tracker`. **Six of `screens/prayer`'s nine files are here** — the ones driving `viewmodel/tracker`; the other three went to `:feature:prayer`, and `PrayerGraph.kt` split accordingly. |
| **`:feature:quran`** | `nimaz.android.feature` | The reader, khatam and bookmarks, plus the whole Mushaf rendering stack. (`TajweedParser` came here in PR 19 and went on to `:core:ui` in PR 21, when `QuranSettingsScreen` took `TajweedLegendSheet` to a second feature module.) The largest feature. **`QuranDao` stays in `:core:database`** — four repositories use it. **`QuranAudioManager` stays in `:app`**, behind the `QuranPlayback` port, because `MainActivity` holds one too. Its Quran surfaces have one ViewModel per destination since #722 — `QuranHomeViewModel`, `QuranReaderViewModel`, `SurahInfoViewModel` and `QuranRecitationViewModel` (Browse's player bar) — sharing only `viewmodel/quran/QuranViewModelSupport.kt`, never each other. |
| **`:feature:prayer`** | `nimaz.android.feature` | When each prayer *is* and which way to face: prayer times, the monthly table, qibla and the night-worship window — the counterpart to `:feature:tracker`. The only module with a camera dependency (`ArQiblaView`). **The adhan players and the prayer notification machinery are *not* here**: nothing in the move set names them, and their consumers are the settings surface plus `:app` init, so sending them here would have created the `:feature:settings -> :feature:prayer` edge #571 forbids. **`PrayerTimeCard` and `PrayerSkyScene` went down to `:core:ui`**, being read by `HomeScreen`/`HomeHero` at the time (Home no longer uses either; `PrayerTimeCard` has since been deleted). |
| **`:feature:settings`** | `nimaz.android.feature` | The last feature module: 24 screens, the 1,400-line `SettingsViewModel`, location and sync. **Five screens arrive from other features' directories** — `DuaSettingsScreen`, `HadithSettingsScreen`, `SelectReciterScreen`, `SelectTranslationScreen`, `LocationScreen` — every one dispatching `SettingsEvent`. **`data/sync` did *not* come**: it imports 21 DAOs and 14 entities, so it went to `:core:data`. `PrayerNotificationScheduler` stayed in `:app`, pinned by one `AppR.drawable` line; the three members this module calls became the `PrayerAlarmScheduler` / `PrayerNotificationTester` ports. |
| **`:feature:home`** | `nimaz.android.feature` | The Home screen — `HomeScreen`, `HomeGraph`, the `HomeViewModel` trio and ten Home organisms. Extracted with nothing to unpick, like `:feature:onboarding`. `NimazCarousel`, `WorshipEventCard`, `JumuahCard` and `CountdownTimer` went to `:core:ui` instead, because their names or families already claimed design-system membership. |
| **`:feature:stats`** | `nimaz.android.feature` | The Statistics page — `StatisticsScreen`, its area cards and details, `StatsGraph` and `StatisticsViewModel`. **Its own module because it reads six product areas** (prayer, fasting, Qur'an, tasbih, saved, learning, plus zakat), and putting it in any one of their modules would have made that feature the owner of the others' figures. It sees none of their code: every figure comes from `StatisticsUseCases` in `:core:domain`, whose repository runs read-only aggregate SQL in `:core:database`'s `StatisticsDao`. One route, `Route.Statistics(area, range)`, is both the summary and each area's detail, so a tracker can open the page on its own area knowing only a key. |
| **`:app`** | `nimaz.android.application` | **31 files, 6,237 lines — 4% of the codebase.** `MainActivity`, `NimazApp`, `NavGraph.kt`, six `core/di` modules, `core/init`, the notification stack (`PrayerNotificationScheduler`, `BootReceiver`, `PrayerRescheduler`, `NotificationContentHelper`, `PrayerAlarmTimes`), the two adhan Services, `QuranAudioService` and `LibraryRepositoryImpl`. **Exactly two things pin any of it**: `BuildConfig` (4 files — a library gets its own, carrying `DEBUG` but never the application identity or `AI_WORKER_BASE_URL`) and `com.arshadshah.nimaz.R` (7 files). **Being a manifest entry point is not one of them** — see §2.1. The home surface left in the `:feature:home` extraction; the four of its components whose names or families already claimed design-system membership (`NimazCarousel`, `WorshipEventCard`, `JumuahCard`, `CountdownTimer`) went to `:core:ui` rather than with it. |
| **`:baselineprofile`** | `com.android.test` | Generates `app/src/main/baseline-prof.txt`. Nothing depends on it at runtime and no product code lives there. |

Plus one **included build**, `build-logic`, which is not a module of the app — it produces the
convention plugins the modules are built with. See below.

**`:core:domain` is enforced, not merely intended.** Two things keep it pure:

1. **The compiler.** `kotlin-jvm` puts no Android SDK on the classpath, so
   `import android.content.Context` in a use case does not compile. That is the point of the
   module rather than a side effect of it.
2. **`androidFreeClasspath`**, registered by `nimaz.jvm.library` and wired into `check`. The
   compiler only rejects Android *types*; it says nothing about a future
   `implementation(libs.androidx.…)` line pulling in a JAR-packaged `androidx` artifact, which
   would resolve and compile perfectly well. The task walks every resolvable `*Classpath`
   configuration — including the test and test-fixture ones, so Robolectric cannot appear either
   — and fails on any component under `com.android`, `androidx` or `com.google.android`.

When domain needs something Android can do, invert it behind a domain port rather than reaching
for the platform: `WidgetRefresher`, `CompassSensors` and `PrayerAlarmScheduler` are the
existing shapes to copy (§2).

**`moduleBoundary` does the same job for the Android modules,** and is registered by
`nimaz.android.library` on every one of them. An Android library has Android on its classpath by
definition, so the rule worth enforcing there is the *direction* one from `SPEC.md` §4 —
**`:core:*` never depends on `:feature:*` or `:app`, and no `:feature:*` depends on another
`:feature:*`**. Nothing in the compiler objects to a sideways
`implementation(project(":feature:quran"))`; it just quietly rebuilds the mesh the epic exists to
remove. **A feature also never depends on the data layer** — `:core:data`, `:core:datastore`,
`:core:database`, or `:core:rail` (reached only through `:core:ui`). That rule is on the
*target*, so a feature module created tomorrow is covered without anyone editing a list; the one
real edge, `:feature:settings → :core:data` (§9), is named in `DATA_LAYER_EXCEPTIONS`. Before the
rule, three such edges sat in build files with no source using them. The task reads *declared*
project dependencies across every configuration and fails on one that points the wrong way.

**Both guards run on every PR, not only under `check`.** They are wired into `check`, but no CI
lane runs `check` — the fastlane `test` lane runs `testDebugUnitTest`, `coverageFloor` and
`lintDebug` — so until #707 neither guard ran in CI at all, and a forbidden edge merged green.
The lane now runs `moduleBoundary androidFreeClasspath` first, unqualified so a module added later
is covered without editing the lane; they compile nothing and fail in seconds. The docs lane's
`generate.py --check` enforces the same direction rule without a toolchain (§2.2).

**Shared test fakes cross the boundary through `testFixtures`,** not by duplication.
`:core:domain` publishes `src/testFixtures` — `FakeTodayProvider`, `FakeSearchSettings`,
`FakeStringProvider` and `RecordingWidgetRefresher` — and the consuming modules take
`testImplementation(testFixtures(project(":core:domain")))`. Both sides of a seam get one
definition of the fake for it, and the pattern is now regular enough to expect rather than
discover: **a fake of a `:core:domain` port is wanted by whichever module implements the port and
by whichever module drives it**, so it belongs beside the port rather than in either.

**A feature module talks to repositories, never to DAOs — and the boundary is what proves it.**
`:feature:widget` was the first one extracted, and the move found a widget injecting `PrayerDao`
and another constructing a `PrayerRecordEntity` to write a prayer record. Nothing objected while
both lived in `:app`; `:core:database` simply is not on a feature module's classpath, so the
compiler turned two silent layering violations into unresolved references. Both now use
`PrayerRepository`, which `:core:domain` already declared with exactly the operations needed — and
the rewrite narrowed the types as a side effect, replacing the string literals `"prayed"` /
`"not_prayed"` with `PrayerStatus`. **Expect one of these per feature module**, and route it
through the existing domain seam rather than adding `:core:database` as a dependency.

A feature must also not name a type in `:app`. The widgets opened the app with
`actionStartActivity<MainActivity>()`; they now resolve the launcher component from the package
manager, the same inversion `NavGraph`'s `restartApp` uses.

**A feature module's tests move with it, and a file-scanning test needs two things checked when
they do.** `:feature:widget` took all 59 of its unit tests out of `app/src/test`. Two of them
would have gone quietly wrong:

- `PrayerTrackerWidgetDataSourceTest` mocked `PrayerDao`, so it stopped compiling the moment its
  subject took `PrayerRepository`. Rewriting it against the repository made two assertions
  stronger for free — `PrayerStatus.entries` now enumerates the five non-prayed statuses the
  stringly-typed version had listed by hand (and got wrong: `LATE` and `NOT_PRAYED` were missing;
  #699 later made `LATE` *count* as prayed, through `PrayerStatus.countsAsPrayed`),
  and the "unknown prayer name" case became `SUNRISE`, a real sixth `PrayerName` that a careless
  `PrayerName.entries` in the data source would let the widget count.
- `WidgetGlyphGuardTest` scanned `src/main/java/com/arshadshah/nimaz/widget` **relative to the
  module directory**, a path that ceased to exist in `:app`. Its only floor was
  `dir.isDirectory` — a check that passes on the day the directory is empty and fails only on the
  day it is gone. It now asserts on files actually read (`MINIMUM_FILES`), which is the rule §9
  already carries: **assert on what the scan found, not on where it looked.**

**A `:app` test that reads another module's sources must be declared as an input of the test
task.** `AnalyticsReachabilityTest` scans four modules' UI roots; Gradle cannot infer that from a
file walk, so `app/build.gradle.kts` names `core/ui`, `core/navigation` and `feature/widget` via
`inputs.dir(...)`. Without it `testDebugUnitTest` stays `UP-TO-DATE` when the scanned sources
change and the assertion simply does not run — the failure that hid a broken `:core:common`
assertion through two full local sweeps.

**Cross-module source scans share one root list.** Four `:app` tests walk presentation sources
looking for something — a `NavController` outside a graph, a route declared but never registered,
an unreachable analytics branch, a cross-module `hiltViewModel()` — and each kept its own
hand-maintained list of roots. PR 14 moved four screen packages into two feature modules and
**three of the four failed at once**, every one reporting a shrunken scan rather than a real
problem. They now read `PresentationSourceRoots`, so **extracting a feature module means adding one
line**. They failed loudly only because each carries a floor; without one, three scans would have
quietly stopped covering the code they exist to cover.

**What a feature module needs from `:app`, and how to invert it.** Four shapes have now recurred,
and the answer differs by shape:

| Shape | Example | Resolution |
|---|---|---|
| App identity | `BuildConfig.VERSION_NAME`, `R.mipmap.ic_launcher_foreground` | The composition root states it once — `LocalAppIdentity`. A library's `BuildConfig` holds only its own fields and `nonTransitiveRClass` keeps the app's `R` off its classpath, so neither can travel. |
| An implementation that must stay in `:app` | `InAppUpdateManager` (holds an `Activity`) | Move the **port**, not the class: `AppUpdateController` in `:core:ui`, three of the class's seven members, implementation left behind. The same split as `WidgetRefresher` and `CompassSensors`, on the UI side. |
| A shared presentation helper | `SubtitleSpec`, `WorshipReminderContent` | Move it **down** to `:core:ui`, not across. Both were used by `:app` screens too. |
| Another feature's ViewModel | `SettingsViewModel` in `AdaptiveMoreScreen` | Delete it. `hiltViewModel()` scopes to the destination's `NavBackStackEntry`, so this never read the other feature's instance in the first place — see `CrossFeatureViewModelGuardTest`. |

**A shared `internal` test helper multiplies per module *and* per package — this one reached
twenty copies before it was fixed.** `setThemedContent` / `createComponentComposeRule` are ten
lines that existed five times in `:core:ui`, three times in `:app`, and twelve times across seven
feature modules; `:feature:prayer` alone carried four. Two properties compounded: the helpers were
`internal`, so no module could see another's, **and** they were imported by package, so one module
needed one per test package.

**PR 22 published them from `core/ui/src/testFixtures/` as public functions and all twenty
collapsed into one**, consumed by 130 test files through a single import — the way
`:core:domain`'s fakes already were. `testFixturesApi` rather than `implementation`, because
`createComponentComposeRule()` returns a `ComposeContentTestRule` and `setThemedContent` takes a
`@Composable` lambda, so every consumer needs both on its own compile classpath; that is the same
`api`/`implementation` distinction PR 15 got wrong on `WindowSizeClass`. Test fixtures stay off the
runtime classpath — verified against the debug APK's dex, which carries 48,809 references to
`androidx/compose/ui` and none to `androidx/compose/ui/test/junit4`.

The lesson is about *when*, not what. This was identified in PR 15 and deferred to PR 22 as a
guardrail change rather than a feature move. Deferring it cost fifteen further copies, each one
written by hand, and every feature module extracted in between paid for it. **A duplication that
grows once per PR should be fixed in the PR that first notices it.**

**A component test does not move with its subject on its own, and nothing says so until a member
turns `internal`.** PR 19 moved the Quran components into `:feature:quran` and left eleven of
their tests in `app/src/testDebug`. They kept compiling — the subjects were public and `:app`
depends on the feature — so every local gate was green. CI was not: two of those tests read
`computeJuzHeaderIndices` and `BottomActions`, which are `internal`, and `internal` does not cross
a module.

Two things made that worse than a one-off, and both are worth carrying forward:

- **Kotlin's incremental compiler does not re-check a file whose own module did not change.**
  `:app:compileDebugUnitTestKotlin` reported BUILD SUCCESSFUL locally against the exact sources CI
  rejected. Only `--rerun-tasks`, or a clean checkout, surfaced it. *A compile only checks what it
  recompiles* — the same shape as "an assertion only fires if its task runs", one layer down.
- **The same stranding was already sitting in two merged PRs**: fifteen files belonging to
  `:feature:content` and one to `:feature:tracker`, inert only because nothing they touch is
  `internal`. Nineteen files in total were swept back to their modules.

`FeatureTestsLiveWithSubjectTest` in `:app` now fails on it directly, before any visibility
narrows. It indexes every top-level declaration in every module's `src/main` and reports an `:app`
test that names symbols unique to exactly one feature module and none unique to `:app`. It counts
a symbol as named when the test imports it, writes it fully qualified, or shares its package —
three forms because two were load-bearing: `MushafLinePageFitTest` reaches `pageFitFontSize`,
declared in `MushafLineLayout.kt` rather than a file named after the test (**search the symbol,
not the file name**), and `CompassQiblaViewTest` imports nothing at all. Ambiguous names are
ignored, which is what keeps `layout`, `fill` and `Map` from attributing a test to a random
feature, and what leaves `ScreenStateConventionTest` — which reads every screen in the app by
design — alone.

**The general rule: when a subject moves, its test moves in the same commit.** A test that merely
still compiles is not evidence it is in the right module.

**A screen belongs to the module that owns the ViewModel it drives, not the one its directory
name suggests.** `DuaSettingsScreen` and `HadithSettingsScreen` sit in `screens/dua` and
`screens/hadith`, and both dispatch `SettingsEvent` on `SettingsViewModel` — so they stayed in
`:app` when the rest of those directories became `:feature:content`, and they register in
`settingsGraph` rather than `contentGraph`. They go to `:feature:settings` with their ViewModel.
The same axis rule that keeps eight screen packages together in `:feature:content` splits two
files out of it.

**`data/audio` is three features' audio in one directory, and they end up in three places.**
`QaidaAudioManager` moved into `:feature:content` — only `QaidaReaderViewModel` uses it, and
qaida audio does not belong in `:feature:prayer`. **Quran audio could not follow it into
`:feature:quran`**: `QuranAudioService` builds its media notification from
`R.drawable.ic_stat_nimaz` and a content intent aimed at `MainActivity`, and `MainActivity` holds
a `QuranAudioManager` of its own — one consumer above the feature and one inside it. The class
stays in `:app` behind the `QuranPlayback` port (13 of its 39 members), the same split
`AppUpdateController` and `CounterFeedback` use. Only the adhan players remain for PR 20.

**A public signature must not name a type the module keeps to itself.** `:core:ui` declares
`currentWindowSizeClass()` public, returning `androidx.window.core.layout.WindowSizeClass`, while
holding the artifact that supplies it as `implementation`. Every caller in a module that did not
separately declare the adaptive artifacts failed with *"Cannot access class WindowSizeClass"*.
`:feature:about` masked it by declaring them for its own list-detail scaffold; `:feature:tools` and
`:feature:calendar` do not, and found it. **A dependency whose types appear in this module's public
API is `api`, not `implementation`** — and a module that happens to redeclare the dependency will
hide the mistake, so the absence of complaints is not evidence.

**`@HiltWorker` needs its processor in the module that declares it, and forgetting it fails at
runtime.** `nimaz.android.hilt` supplies Dagger's compiler and deliberately leaves
`hilt-work-compiler` to the module that needs it. Without it the module compiles, its `check` is
green, and then `HiltWorkerFactory` has no entry for the class, so WorkManager reflects a
`(Context, WorkerParameters)` constructor an `@AssistedInject` worker does not have.
`HiltWorkerProcessorTest` fails the build for any module that gets this wrong.

**The nav graph is per-feature, and `NavGraph.kt` registers nothing.** Since PR 12 of #551 the 94
destinations live in eleven `NavGraphBuilder.<feature>Graph(navController)` extensions beside their
screens; `:app` keeps only the `NavHost` and the shell. A new destination goes in its feature's
graph. Two tests hold the line: `NavControllerConfinementTest` (a **screen** may not name a
`NavController` — `*Graph.kt` is the sole exemption, since a graph function *is* the wiring) and
`EveryRouteIsRegisteredTest` (the registered set equals the declared set, both directions, no
duplicates). The second exists because NAV-03 compares *totals*: a route dropped in one graph while
another is duplicated leaves the count at 94 and surfaces as a blank screen at runtime.

**A route names a destination; it must never reach for what draws it.** `:core:navigation`
depends on `:core:domain` and nothing above it — deliberately **not** on `:core:ui`. The test case
is `NamesTab`, which lived inside `NamesScreen.kt` and looked like presentation but whose own KDoc
says the ordinal *is* the deep-link contract: reorder it and every saved link and announcement
silently repoints. Its identity moved to `:core:navigation`; the `@StringRes label` each constant
carried stayed behind as a `when` in the screen, because keeping it would have bought a
navigation → ui edge for three strings — and that edge is very hard to remove once eleven feature
modules depend on both. `NavigationHasNoPresentationImportsTest` enforces all three exclusions.

**A symbol read across a module boundary is public API, and that is not the same as widening for
convenience.** `internal` in a single-module app meant "not part of the app's public surface",
which said nothing, because the app was the top. Splitting turns each such symbol into a compile
error that names a coupling nobody had written down — 30 of them in PR 10 alone. Where the
consumer legitimately lives in another module (`NimazToneColors` read by feature molecules, the
`QuranOrnamentGeometry` path builders drawn with by feature molecules, `PageSurahSeparator`
rendered by `QuranReaderScreen`), the fix is to make the declaration public and say why at the
declaration. Where the consumer is a **test**, the fix is to move the test to the module that owns
its subject — never to widen production visibility so a test in the wrong module keeps compiling.
PR 10 moved 62 component tests and `UiError` itself on that rule.

**What `:core:data` may hand out is checked.** The obvious rule — *repositories return domain
models* — needs no test: they implement interfaces declared in `:core:domain`, a `kotlin-jvm`
module, so an entity in one of those signatures does not compile. The rule that does need a test
is the quiet one, a *helper* whose signature carries a Room type: nothing in `:core:domain` is
involved, so nothing objects, and the leak only bites later when a feature module reaches for the
helper and drags a database type into presentation with it.
`PublicApiHasNoPersistenceTypesTest` walks `:core:data`'s sources, applies enclosing-container
visibility, and fails on a public `fun`/`val`/`var` whose signature names a `*Entity`, `*Row` or
`*Dao`. `MushafLayoutMapper` was such a leak and is now `internal`.

**Coverage is merged, and the merge is asserted.** `:app:jacocoTestReport` aggregates each
module's classes, sources and `test.exec`; `assertEveryModuleIsMeasured` in
`app/build.gradle.kts` fails the report if a listed module contributed no classes. Without that
floor, an extraction that forgot its jacoco wiring would make the reported percentage *rise*
while measuring less of the app — the exact failure mode #553 guards the doc scans against.
**Every module extracted from here on adds itself to `coverageModules`.**

### Convention plugins (`build-logic`)

`build-logic` is an included build (wired via `includeBuild("build-logic")` inside
`settings.gradle.kts`'s `pluginManagement` block) holding a single project, `:convention`. It
exists so that the build configuration every module shares is stated **once**:

| Plugin id | Applies | Carries |
|---|---|---|
| `nimaz.android.application` | `com.android.application` | compileSdk 37.2 (`COMPILE_SDK_MINOR`, which Compose 1.13 requires since #830; targetSdk unchanged), minSdk 29, Java 21, the `-Xannotation-default-target=param-property` compiler arg |
| `nimaz.android.library` | `com.android.library` | the same shared config, plus the `moduleBoundary` and `coverageFloor` guards wired into `check` |
| `nimaz.jvm.library` | `org.jetbrains.kotlin.jvm` | Java 21 + the JVM toolchain, no Android, and the `androidFreeClasspath` and `coverageFloor` guards wired into `check` — applied by `:core:domain` |
| `nimaz.android.compose` | `org.jetbrains.kotlin.plugin.compose` | `buildFeatures.compose = true`; reacts to whichever of `AppPlugin`/`LibraryPlugin` the module has |
| `nimaz.android.hilt` | `com.google.devtools.ksp`, `com.google.dagger.hilt.android` | `hilt-android` on `implementation`, `hilt-compiler` on `ksp` |
| `nimaz.android.feature` | the three above (library + compose + hilt) | the standard shape of a feature module |

`:app` applies `nimaz.android.application` + `.compose` + `.hilt`, so the plugins are exercised
by the real build rather than only by their tests.

They also carry the **coverage ratchet**. Every module that applies `jacoco` gets two tasks from
`Coverage.kt`:

- **`moduleCoverage`** — a JaCoCo report over that module's own classes, measured against the
  shared `COVERAGE_EXCLUSIONS`. The same list `:app:jacocoTestReport` uses, so a module's own
  number and the merged one describe the same classes.
- **`coverageFloor`** — reads that report back and fails when the module has slipped below what it
  was locked at. Wired into `check`, and run in CI by `fastlane android test` as an unqualified
  `coverageFloor`, which Gradle resolves in every project that has it.

A module joins the gate by declaring a floor in its own build file, and nothing central changes:

```kotlin
nimazCoverage {
    lineFloor.set(0.80)
    branchFloor.set(0.80)
}
```

A module with no floor still gets the report and no gate — which is what makes bringing the
modules up one at a time possible. The floor is a **ratchet**: it is raised when a module is
brought up to standard and never lowered to make a build green.

Two rules that are easy to break and expensive to debug:

1. **No convention plugin may apply `org.jetbrains.kotlin.android`.** AGP 9 compiles Kotlin
   through its built-in Kotlin support; applying the standalone plugin alongside it fails the
   build. `AndroidLibraryConventionPluginTest` asserts this as a negative.
2. **A convention plugin never depends on a task in another project.** Both halves of
   `fetchNimazData` live here — the task type `FetchNimazDataTask` and the lint/asset ordering
   (`GeneratedAssetOrdering` / `Project.orderAssetConsumersAfter(...)`) — but the task is
   *registered* in `app/build.gradle.kts`, because it belongs to the project that consumes the
   generated assets. A library reaching for `:app:fetchNimazData` would invert the dependency
   graph.

The plugins are covered by Gradle TestKit tests in
`build-logic/convention/src/test/kotlin/`, run with `./gradlew :build-logic:convention:test`
(also wired into the `fastlane android test` lane). They assert *effects* — the resolved
`compileSdk`, `minSdk`, Java level, compiler args, applied plugin set and task graph — rather
than the plugins' source.

### The configuration cache

`org.gradle.configuration-cache=true`, with `org.gradle.configuration-cache.problems=fail`.
Enabling it was #503; the numbers, the protocol they were measured under, and the before/after
comparison are in
[`specs/multi-module-migration/BASELINE.md`](specs/multi-module-migration/BASELINE.md).

`problems=fail` is the part worth keeping. A configuration-cache problem downgraded to a warning
is invisible in a green build: the build still works, it is merely slower, and nobody finds out
until someone wonders why. Failing means the PR that introduces the regression is the PR that
fixes it.

What that costs you when writing build logic — the four rules that broke it before:

1. **No `project` at execution time.** Inside a `@TaskAction` or a `doLast`, `Task.project` is
   not available. Use the task's own `logger`, and injected services
   (`ProviderFactory`, `ExecOperations`, `FileSystemOperations`) for the rest.
2. **No ad-hoc `doLast` that calls script-level helpers.** The closure captures the script
   object, which cannot be serialised — *"cannot serialize Gradle script object references"*.
   That single block is why the cache was off for a year. Write a typed task class.
3. **Read the outside world through providers**: `providers.gradleProperty(...)`,
   `providers.environmentVariable(...)`, `providers.fileContents(...)`. Two different reasons,
   worth keeping apart.
   *Correctness*, for **file contents**: a raw `File.readText()` or `JsonSlurper().parse(File)`
   at configuration time is **not** tracked, so a changed file does not invalidate the cached
   configuration and a stale value is used silently. `:app` reads `data.lock.json` this way for
   `CONTENT_ARTIFACT_SHA256`, and probes for `google-services.json` this way before applying the
   Firebase plugins — both decide what ends up in the shipped APK, so both had to move.
   *Consistency*, for **properties and environment variables**: Gradle already instruments
   `project.findProperty` and `System.getenv` at configuration time, so those were never broken.
   The provider form is the house style anyway, so that no reader has to work out which category
   a given read falls into. There are no remaining `findProperty` calls in `app/build.gradle.kts`.
   A `ProcessBuilder` is a third case — see the `ValueSource` note below.
4. **A secret is `@Internal`, never `@Input`.** Input values are written into the cache entry on
   disk. `FetchNimazDataTask.dataToken` is `@Internal` for this reason.

An external process that build logic genuinely needs — `gh auth token`, here — goes through a
`ValueSource` (`GhAuthTokenValueSource`), which is the sanctioned form: Gradle re-obtains it when
deciding whether a cached entry is still usable.

One landmine the provider rewrite very nearly stepped on, kept here because the next such
rewrite will meet it too. `Provider.orElse` falls through on **absence**, not on emptiness. The
credential chain (`NimazDataCredentials`) must therefore `filter { it.isNotBlank() }` **each**
source, not the combined result — a pull request from a fork cannot read repository secrets, so
`NIMAZ_DATA_TOKEN` there is *set and empty*, and a single trailing `isNotBlank` would
short-circuit the chain and fail the build with "no credential" without ever trying the other two
sources. `NimazDataCredentialsTest` holds that behaviour.

Two known non-participants, both deliberate. `signingConfigs` reads `System.getenv` — tracked, so
rotating a CI secret invalidates the entry, which is correct. And the fastlane deploy lane
rewrites `versionCode`/`versionName` in `app/build.gradle.kts` during the build, so that lane
invalidates the configuration cache by construction and never reuses it; there is nothing to fix
there.

### The baseline profile

```bash
./gradlew :app:generateBaselineProfile
```

Boots the `pixel6Api34` managed device (no emulator needs to be open, but it downloads a
system image the first time), runs `BaselineProfileGenerator` over cold start → Home →
Quran → surah list scroll → reader scroll, and writes the profile the release build then
compiles ahead of time.

Two things about it are deliberate:

- The generation variants (`nonMinifiedRelease`, `benchmarkRelease`) are re-signed with the
  **debug** key in an `androidComponents.finalizeDsl` block. The plugin copies them from
  `release`, whose keystore comes from the environment and exists only on CI, so without
  this the task fails for everyone running it locally — which is where it is most likely to
  be run. It must be `finalizeDsl`: the plugin assigns the signing config after the
  `buildTypes` DSL block, so a `configureEach` there is overwritten.
- Regenerating is **maintenance, not a gate.** A stale profile is less useful, never wrong.
  Regenerate after a change that moves the startup path or the reader.

### Compose compiler reports

`composeCompiler` writes metrics and reports to `app/build/compose_compiler/`. They are
diagnostics, not a gate — read `app-composables.csv` for restartable-but-not-skippable
functions before doing any recomposition work. As of 2026-08-10 there are **none**: 1,234
composables, 1,120 restartable, 0 non-skippable. Strong skipping (Kotlin 2.3) covers the
unstable-parameter case, so measure before assuming there is something to fix.

---

*Keep this document in sync with reality.* When you intentionally change a pattern, update
the relevant section here and the deviation registry in §9 — that is how we prevent drift.
</content>
</invoke>
