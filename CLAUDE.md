# Nimaz — agent guide

Nimaz is an offline-first Android Islamic companion app: **Kotlin + Jetpack Compose**,
**Clean Architecture** (`presentation → domain → data`) with **MVVM + UDF**, Hilt DI, Room,
DataStore, type-safe Navigation Compose.

**The Gradle module split (#551) is complete.** Twenty modules plus `:baselineprofile` —
seven `:core:*`, twelve `:feature:*`, and `:app` reduced to **31 files / 6,237 lines**, 4% of the
codebase. What is left in `:app` is `MainActivity`, `NimazApp`, `AppInitializer`, `NavGraph.kt`,
the adhan players and prayer-notification machinery, `QuranAudioManager`, AboutLibraries, and the
seven Hilt bindings pinned to one of those.

**Exactly two things pin code to `:app`**, and it is worth knowing which, because only these two
are real:

- **`BuildConfig`** — a library module gets its *own* `BuildConfig` carrying `DEBUG`, but never the
  application identity or fields like `AI_WORKER_BASE_URL`. Four files: `AiModule`,
  `AnnouncementModule`, `ContentArtifactModule`, `MainActivity`.
- **The app's `R`** (`res/drawable`, `res/xml`, `res/layout`, `themes.xml`) — travels only if the
  resources travel with it. Seven files, including `BootReceiver` and
  `PrayerNotificationScheduler`.

**A manifest entry point is *not* one of them.** An Android library module has its own
`AndroidManifest.xml`, merged into the app's at build time — `feature/widget/src/main/AndroidManifest.xml`
declares six `<receiver>` entries and has since PR 9. A `Service` or `BroadcastReceiver` can live
in a feature module; what keeps the ones in `:app` there is the app's `R`, not the manifest.

The eighteen modules that came out of it, and what each one owns:

- **`:core:rail`** (`core/rail/`) — **not** part of #551: Rail, the Compose scrollbar library,
  vendored verbatim from `arshad-shah/rail` (commit in `core/rail/RAIL_VERSION`) to validate it
  in the real app. Only `:core:ui` depends on it; screens use **`NimazScrollbarBox`**, never
  `com.arshadshah.rail` directly. Fix bugs upstream and re-copy — never edit it here.

- **`:core:domain`** (`core/domain/`) — the whole domain layer, a pure JVM module. No Android SDK
  on its classpath, so `import android.*` there is a compile error, and `androidFreeClasspath`
  (wired into `check`) fails on any `androidx` artifact someone adds later.
- **`:core:common`** (`core/common/`) — `core/common` formatting helpers, `core/monitoring` and
  `core/text`. An Android library, and **below `:core:ui`, so nothing in it may reference `R`** —
  a string resolved outside a composable goes through `StringProvider`. `moduleBoundary` (wired
  into `check` on every Android module) fails if a `:core:*` module depends on `:app` or a
  `:feature:*`.
- **`:core:database`** (`core/database/`) — both Room databases, entities, DAOs, migrations and
  the exported `schemas/`. **`room.schemaLocation` lives here**, and the migration/DAO
  instrumented tests deliberately stay in `app/src/androidTest` because CI runs exactly one
  androidTest APK. `ExportedSchemaIdentityTest` pins both identity hashes.
- **`:core:datastore`** (`core/datastore/`) — both DataStore files. **A screen or ViewModel
  must never construct `PreferencesDataStore` itself** — read through the `SettingsSeams`
  interface for the feature. A renamed preference key is silent, permanent data loss, so
  `preference-keys.golden` records all 109 and removals need a `retired-preference-keys.txt`
  entry.
- **`:core:data`** (`core/data/`) — eighteen of the nineteen repository implementations plus the
  `data/{device,text,ai,announcement,widget,platform}` slices. The only module that sees both
  `:core:database` and `:core:datastore`, which is what lets everything else depend on a
  `:core:domain` interface instead of a DAO. **A helper here must not put a `*Entity`, `*Row` or
  `*Dao` in a public signature** — make it `internal` (as `MushafLayoutMapper` is) or map to a
  domain model first; `PublicApiHasNoPersistenceTypesTest` fails on it. A class that wants
  `BuildConfig` cannot have it — a library's `BuildConfig` holds only its own fields — so take the
  value as a constructor parameter and pass it from a `:app` Hilt module, as `AiModule` does for
  `IntegrityTokenProvider`.
- **`:core:ui`** (`core/ui/`) — the design system: 54 atoms, the generic `Nimaz*` molecules,
  `theme/`, `foundation/`, `presentation/model`, `core/share`, plus `strings.xml` + its five
  translations, `colors.xml` and the eight fonts. **It owns `R.string.*` now.** With
  `nonTransitiveRClass=true` a module's `R` holds only its own resources, so presentation code
  imports **`com.arshadshah.nimaz.core.ui.R`**; `com.arshadshah.nimaz.R` keeps only the widget and
  notification surface (`res/xml`, `res/drawable`, `res/layout`, `res/mipmap-*`, `themes.xml`,
  `widget_colors.xml`). Ten files need both and alias the app's as `AppR`. Component tests live
  in `core/ui/src/testDebug` with their own Robolectric pin.
- **`:core:navigation`** (`core/navigation/`) — `Routes.kt`, `ScreenTags`, `taggedComposable`,
  `ContentTargetRoutes`, and the announcement/help deep-link grammars. **Never imports
  `presentation.screens`, `presentation.viewmodel` or `:core:ui`** — a `Route` carries a
  destination's identity, never its label, which is why `NamesTab` moved here while its
  `@StringRes` stayed in the screen. `NavGraph.kt` is still in `:app`, but registers nothing —
  the 94 destinations live in eleven `<Feature>Graph.kt` extensions beside their screens.
- **`:feature:widget`** (`feature/widget/`) — the six Glance widgets, their receivers, the tick
  receiver and six Workers, with their own manifest entries, `widget_colors.xml`, drawables,
  preview layouts, provider descriptors and seventeen strings. **The first feature module.** A
  feature module has no `:core:database` on its classpath: talk to a repository, never a DAO, and
  never name a type in `:app` (the widgets resolve the launcher component rather than naming
  `MainActivity`).
- **`:feature:onboarding`** (`feature/onboarding/`) — the first-run flow. **Nothing had to be
  unpicked to extract it**, because its ViewModel already took settings *seams* and domain ports
  rather than `SettingsRepository` and Android APIs. Copy this one.
- **`:feature:about`** (`feature/about/`) — About, Help and More, which are one destination
  (`AdaptiveMoreScreen` shows all three; `aboutGraph` registers all their routes). Six couplings
  to `:app` had to be unpicked — see its build file. **AboutLibraries stays in `:app`**: the
  plugin reads the *applying project's* runtime classpath, so applying it in a feature module
  silently shortens the licence list. `LicenceCatalogueTest` floors the entry count at 200
  (272 today).

- **`:feature:content`** (`feature/content/`) — the library: duas, hadith, qaida, the names, the
  prophets and the catalog shell. **Eight `screens/` packages, because `viewmodel/content` is one
  package they all drive** — the module boundary follows the ViewModel axis, not `screens/`. The
  same rule sends `DuaSettingsScreen` and `HadithSettingsScreen` the other way: they drive
  `SettingsViewModel`, so they stay in `:app` and register in `settingsGraph`.
- **`:feature:quran`** (`feature/quran/`) — the reader, khatam, bookmarks, the Mushaf stack and
  the Mushaf stack. **`QuranDao` stays in `:core:database`** (four repositories use it) and
  **`QuranAudioManager` stays in `:app`** behind the `QuranPlayback` port, because `MainActivity`
  holds one too. Four settings screens (`Dua`, `Hadith`, `SelectReciter`, `SelectTranslation`)
  sit in feature directories but drive `SettingsViewModel`, so they stay in `:app` and register
  in `settingsGraph` until PR 21, which took them.
- **`:feature:tracker`** (`feature/tracker/`) — prayer tracking, fasting and tasbih, behind one
  `viewmodel/tracker`. **Six of `screens/prayer`'s nine files live here** (the tracking ones);
  the other three are `:feature:prayer`, and `PrayerGraph.kt` split along the same line.
- **`:feature:prayer`** (`feature/prayer/`) — prayer times, the monthly table, qibla and the
  night-worship window: when each prayer *is*, to `:feature:tracker`'s what the user *did* about
  it. The two share `PrayerRepository` through `:core:domain`. **The adhan players (`AdhanPlaybackService`, `AdhanDownloadService`) and the prayer
  notification machinery stayed in `:app`** — `AdhanAudioManager`, which downloads and previews
  the sounds, is in `:core:data` — nothing in this module names them, and their real
  consumers are the settings surface (`SettingsViewModel`, the three notification screens) plus
  `AppInitializer`, so moving them here would have created a `:feature:settings` →
  `:feature:prayer` edge in the very next PR. **"Where a file sounds like it belongs" is not
  "where its consumers are"** — the same trap as the components rule below, one layer down.
  `PrayerTimeCard` and `PrayerSkyScene` went to `:core:ui`, not here, because `HomeScreen` and
  `HomeHero` read them at the time; Home has since stopped using both, and `PrayerTimeCard`, left
  with no caller, was deleted. This is the only module with a camera dependency (`ArQiblaView`).
- **`:feature:settings`** (`feature/settings/`) — the last feature module: 24 screens, the
  1,400-line `SettingsViewModel`, plus location and sync. **Five screens arrive here from other
  features' directories** (`DuaSettingsScreen`, `HadithSettingsScreen`, `SelectReciterScreen`,
  `SelectTranslationScreen`, `LocationScreen`) — every one dispatches `SettingsEvent`, which is
  the ViewModel axis cutting the other way for the last time. **`data/sync` did *not* come with
  `SyncViewModel`**: it imports 21 DAOs and 14 entities directly, so it lives in `:core:data`,
  the only module that can hold it. **`PrayerNotificationScheduler` stayed in `:app`**, pinned by
  one line — `AppR.drawable.ic_stat_nimaz` — so the three members this module calls became the
  `PrayerAlarmScheduler` and `PrayerNotificationTester` ports. It is the one module in the epic
  that generates its **own** `BuildConfig`: `SyncViewModel` reads `DEBUG`, which is a library's
  own field, unlike the application identity `IntegrityTokenProvider` has to take as a parameter.
- **`:feature:tools`** (`feature/tools/`) — the zakat calculator and its history.
- **`:feature:search`** (`feature/search/`) — library search and the opt-in Ask-with-Proof screen.
  Nothing network-facing lives here: the Worker client is `:core:data`, reached through
  `AiRepository`. **`AI_WORKER_BASE_URL` and `PLAY_INTEGRITY_CLOUD_PROJECT_NUMBER` are read only
  in `core/di/AiModule`**, in `:app` — a library's `BuildConfig` has neither. The feature is
  **off by default** and `AiOptInDefaultsTest` pins that.
- **`:feature:calendar`** (`feature/calendar/`) — the Islamic calendar, plus `IslamicEventCard`
  (calendar-only; the Zakat hero went to `:core:ui` instead, because `ZakatSettingsScreen` in
  `:app` reads it too — **"used by the feature" is not "used only by the feature"**, which has now
  caught five PRs in a row: widget strings, about strings, these components, four content
  components, and `PrayerTimeCard`/`PrayerSkyScene`).

- **`:feature:stats`** (`feature/stats/`) — the Statistics page: one route,
  `Route.Statistics(area, range)`, that is both the summary and each area's detail. Not part of
  #551 — the first feature module written as one. It reads every area through
  `StatisticsUseCases`, never another feature's code, so nothing it shows is owned by the feature
  that records it.

- **`:feature:home`** (`feature/home/`) — the Home screen: `HomeScreen`, `HomeGraph`, the
  `HomeViewModel` trio and ten Home organisms. **The twelfth feature module, and the one #551
  stopped short of** — nothing pinned it to `:app`, so extracting it needed no unpicking at all,
  like `:feature:onboarding`. Four components did *not* come with it and went to `:core:ui`
  instead, because their names or families already claimed design-system membership:
  `NimazCarousel` (a `Nimaz*` prefix in a module nothing can import), `WorshipEventCard` (sibling
  of `EventCard`, named beside it in rule 8), `JumuahCard` and `CountdownTimer`. **Registering a
  new feature module means four registries, not one** — `PresentationSourceRoots`, the two
  `inputs.dir` blocks in `app/build.gradle.kts`, `CrossFeatureViewModelGuardTest.MODULE_OF`, and
  `coverageModules`; `FeatureModuleRegistrationTest` names any you miss.

Two rules a feature module makes into compile errors, both worth knowing before you write one:
**a `@HiltWorker` needs `ksp(libs.hilt.work.compiler)` in its own module** — omitting it compiles
fine and fails at *runtime* with `NoSuchMethodException`, which is why `HiltWorkerProcessorTest`
exists — and **`BuildConfig` and the app's `R` cannot travel**, so app identity arrives through
`LocalAppIdentity` and an `:app`-only implementation moves as a *port* (`AppUpdateController`),
never as the class.

What is still in `app/…/core/util/` — `BootReceiver`, `PrayerRescheduler`, `InAppUpdateManager`,
`PrayerNotificationScheduler`, `PrayerAlarmTimes`, `NotificationContentHelper` — is held there by
the app's **`R`** (`BootReceiver` and `PrayerNotificationScheduler` name `AppR.drawable`), and the
rest by being their consumers. **Not by the manifest**: a library module declares its own, as
`:feature:widget` does. Moving this cluster is a real option for a later epic, and it means moving
the drawables and `res/xml` with it. See `docs/ARCHITECTURE.md` §2. A move does **not** change package names, so imports read the same either
side of a module boundary. Two consequences worth knowing before you edit:

- **Kotlin will not smart-cast a `val` from another module.** `if (ayah.translation != null)
  Text(ayah.translation)` no longer compiles across the boundary — bind a local first.
- **A fake used on both sides goes in `core/domain/src/testFixtures/`**, not copied into each.

## Read this first

The `docs/` folder is the source of truth. **[`docs/README.md`](docs/README.md) is the index** —
it says which doc owns which area. **[`docs/DOCUMENTATION.md`](docs/DOCUMENTATION.md) is the
contract** — it says what you must update, and it is enforced on every PR.

**For the current module graph and data paths, read the generated system map** —
[`docs/system-map/SYSTEM_MAP.md`](docs/system-map/SYSTEM_MAP.md) (or `system-map.json` beside it):
every module with its plugins, size and coverage floors, every `project(…)` edge, boundary
violations and edges with no import evidence, entry points, Hilt bindings, and each ViewModel's
path down to Room/DataStore/network — all parsed from the code, so it beats this file's prose when
they disagree. **When you change wiring** (an edge, a plugin, a floor, a manifest entry, a binding,
a ViewModel constructor, a route registration, a database or DataStore file), run
`python3 scripts/system_map/generate.py` and commit the result; CI's `--check` fails otherwise.
See `docs/ARCHITECTURE.md` §2.2.

Read the doc that owns the area before you change it, and update it **in the same commit**:

- **[`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md)** — layer patterns, DI, navigation, theming,
  diagrams, the new-feature recipe, and the tech-debt registry (§9). The architectural source of truth.
- **[`docs/NAVIGATION.md`](docs/NAVIGATION.md)** — the route graph, the full route reference, the
  announcement route grammar, and the help deep-link grammar.
- **[`docs/SUBSYSTEMS.md`](docs/SUBSYSTEMS.md)** — audio, widgets, background work, notifications,
  database/migrations, preferences, content delivery, prayer-time calc, sync, init/monitoring, and
  FCM announcements. §0 is the inventory of every Service, Worker, widget, DataStore file and
  notification channel the app ships.
- **[`docs/CLEAN_ARCHITECTURE_CHECKLIST.md`](docs/CLEAN_ARCHITECTURE_CHECKLIST.md)** — tick-box
  anti-pattern backlog with detection commands.
- **[`docs/ai-ask-with-proof.md`](docs/ai-ask-with-proof.md)** — the opt-in "Ask with Proof" AI
  search feature: the Cloudflare Worker (`worker/`), the `search-assist` capability contract,
  local proof resolution, the smart local search, settings/consent, cost model, and the manual
  setup runbook.

When adding a feature, copy an existing one that follows the patterns — good references:
`AsmaUlHusna`, `Prophet`, `Khatam`, `Quran`.

> **AI / Worker map:** the "Ask with Proof" feature adds a Cloudflare Worker in **`worker/`**
> (capability-registry backend with a single `search-assist` capability, deployed by
> `.github/workflows/worker_deploy.yml`) and an Android slice under `data/ai/`,
> `domain/model/{AiModels,CitationId,LibrarySearch}`, `domain/repository/AiRepository`,
> `domain/usecase/ai/AskWithProofUseCase`, `domain/usecase/SearchLibraryUseCase` (smart local
> search, also the non-AI path), `core/di/AiModule`, the `Ask*`/`SearchSettings*`
> ViewModels/screens, and `Route.SearchSettings`. One Worker call per question (only the question
> text leaves the device); cited Quran and Hadith refs are resolved locally into proof cards. It
> is **off by default**. See `docs/ai-ask-with-proof.md`.

> Naming: the app is **Nimaz** and the package is **`com.arshadshah.nimaz`**. The
> `docs/archive/nimaz-pro-*.md` files are historical design/planning artifacts (they say
> "Nimaz Pro" / `com.nimazpro.app`) — background only, never current truth. The same goes for
> `docs/superpowers/{plans,specs}/`: dated per-change records, written once and never updated.

## Documentation is part of the work

**A change is not finished until the doc that owns the area is updated in the same commit.**
Not a follow-up, not an issue — the same commit. The full ownership matrix, house style, diagram
standard and check list live in **[`docs/DOCUMENTATION.md`](docs/DOCUMENTATION.md)**; read it
once, then use the summary below.

**23 of these obligations are enforced mechanically.** Run this before you finish — it is
seconds, needs no Android toolchain, and also runs on every PR
(`.github/workflows/docs_check.yml`):

```bash
python3 scripts/check_docs.py           # all checks; --only NAV|SUB|DOC to narrow
```

It fails on: an undocumented `Route` *and* a documented route that no longer exists; a stale
destination count; a destination wired without a `ScreenTags` tag; an undocumented announcement
or help deep-link key (both directions); an undocumented Service, Worker, widget, notification
channel or DataStore file; a schema version that disagrees with `NIMAZ_DATABASE_VERSION`; an
undocumented FCM payload key, announcement type or celebration event; a doc missing its header
block, its index entry or its contents list; and any broken link or anchor between docs.

Diagrams are checked separately (needs Node, so it is its own step):
`npm install --no-save mermaid jsdom && node scripts/check_mermaid.mjs`.

The obligations, in short:

- Add/remove/rename a `Route`, or wire a destination → **`docs/NAVIGATION.md`** §3 (and the §2
  mermaid map if the high-level shape changed; validate it). Wire it with
  `taggedComposable<Route.X>(ScreenTags.X)`, never a bare `composable`.
- Add/change an announcement route key or a help deep-link key → **`docs/NAVIGATION.md`** §4/§5.
- Add/rename a Service, Worker, widget, notification channel or DataStore file → the
  **`docs/SUBSYSTEMS.md`** §0 inventory **and** the owning section.
- Change a subsystem's behaviour (audio, widgets, workers, notifications, DB schema/migrations,
  DataStore, content delivery, prayer-time calc, sync, init/monitoring, FCM) → the relevant
  section of **`docs/SUBSYSTEMS.md`**.
- Change a layer pattern, DI convention, or resolve/introduce a deviation → update
  **`docs/ARCHITECTURE.md`** (and its §9 registry).
- Fix or discover a clean-architecture anti-pattern → tick / add to
  **`docs/CLEAN_ARCHITECTURE_CHECKLIST.md`**.
- Add a doc → give it the standard header block, add it to **`docs/README.md`** and to the
  ownership matrix in **`docs/DOCUMENTATION.md`** §1.
- Change the DB schema → update **`docs/SUBSYSTEMS.md`** (§5, including the schema-version
  line). Shipped **content** is no longer
  in this repo: it lives in **arshad-shah/nimaz-data** and arrives as a fetched artifact.
  The per-feature content seeders that used to carry it were all retired at versionCode 385, and
  `ContentPatchSeeder` — their generic replacement — was retired in turn at schemaVersion 24.
  A release now reaches existing installs by **replacing the content database**
  (`ContentArtifactInstaller`), which is possible because that database stopped holding user data
  at schemaVersion 23. The ledger is **`docs/retirement.yaml`** (one entry, `git-history-purge`,
  is still open and needs explicit human sign-off — see `docs/DATA_RETIREMENT.md`).

## Non-negotiable rules

1. Dependencies point inward: **domain never imports `data`** (no Room entity/DAO/DataStore);
   presentation never imports entities/DAOs.
2. ViewModels inject **`XxxUseCases`**, not repositories or DAOs.
3. ViewModels expose `StateFlow<XxxUiState>` (immutable `data class`) + a single
   `onEvent(event: XxxEvent)` (sealed interface). No exposed `MutableStateFlow`/`LiveData`.
   Every coroutine has a failure path that lets cancellation through: `launchSafely` for a
   launch, `catchAndReport` before every `.stateIn(…)`, and `runCatchingCancellable` (never
   `runCatching`) around a suspend call — `docs/ARCHITECTURE.md` §4.1.
4. Repositories return **domain models**; map at the data layer (`Entity.toDomain()` /
   `Model.toEntity()`).
5. **A binding lives in the module that owns the implementation.** `@Binds` for interface→impl,
   `@Provides` for `XxxUseCases`, `@Singleton` in `SingletonComponent` — but *where*: repository
   binds in **`:core:data`** (`DataBindingsModule`), settings seams in **`:core:datastore`**
   (`SettingsBindingsModule`), DAOs in **`:core:database`** (`DatabaseModule`), `XxxUseCases` in
   **`:core:domain`** (`UseCaseModule`, which is why that module depends on `hilt-core` — the JVM
   half, so `androidFreeClasspath` still passes). `:app`'s `RepositoryModule` went from 905 lines
   to 109 and holds only the seven bindings whose implementation is pinned to `:app` by
   `MainActivity`, a manifest entry point, or the app's `R`. Adding one there because that is
   where DI used to live is the mistake to avoid.
6. Navigation is type-safe: add a `@Serializable` `Route`, a `ScreenTags` entry, and a
   `taggedComposable<Route.X>(ScreenTags.X)` in **its feature's `<Feature>Graph.kt`** — never in
   `NavGraph.kt`, which has registered nothing since PR 12 of #551, and never a bare `composable`,
   which leaves the screen untestable. (Not every `Route` is a screen — some features are tabs
   inside a parent screen; validate before wiring.) `EveryRouteIsRegisteredTest` compares the
   registered *set* against the declared one, both directions; a missing registration is a blank
   screen at runtime, not a build error.
   Navigate from a graph with `navController.navigateFrom(backStackEntry, …)` /
   `popBackStackFrom(backStackEntry)`, never a bare `navigate`/`popBackStack()`: a double tap's
   second call lands mid-transition and popped Home too (#706, `GraphNavigationIsGuardedTest`).
7. No hardcoded `Color(0xFF…)` in screens — use `MaterialTheme.colorScheme.*` / `NimazColors.*`
   and reuse `presentation/components` (atoms/molecules/organisms).
8. **Interactive UI comes from the design system — never hand-rolled.** A button is `NimazButton`
   (icon-only: `NimazIconButton`), **not** a `Text`/`Box`/`Surface` + `Modifier.clickable`. A
   whole-card tap target is `NimazCard(onClick = …)` (or `NimazMenuItem` for list rows), **not** a
   `Modifier.clickable` wrapped around the card — a wrapping `.clickable` paints a **sharp-cornered
   ripple** that ignores the card radius. `.clickable` on *inner* elements (a `Text`, an icon, a
   sub-row) is fine. For `EventCard`/`WorshipEventCard`, pass `onClick`/`onClickLabel`. Rows in a
   `NimazMenuGroup` are separated with **`NimazMenuDivider()`** (`inset = false` where there is no
   icon column), never a hand-measured `NimazDivider`; every arrow/chevron comes from
   **`NimazIcons`** (`Forward` for "this row opens something"), never a per-call-site
   `ArrowForward`/`ChevronRight`/`KeyboardArrowRight`. See `docs/ARCHITECTURE.md` §8 (the
   `NimazButton`/`NimazCard`/`NimazMenuDivider`/`NimazIcons` bullets).

## Verify before finishing

```bash
./gradlew :app:compileDebugKotlin     # runs KSP → validates Hilt + Room wiring
./gradlew :app:testDebugUnitTest
./gradlew :core:domain:check          # domain tests + androidFreeClasspath — seconds, no Android
./gradlew :core:common:check          # module tests + moduleBoundary + its own lint
./gradlew :core:database:check        # Room identity hashes + moduleBoundary
./gradlew :core:datastore:check       # preference-key golden + moduleBoundary
./gradlew :core:data:check            # repository tests + public-API leak guard + moduleBoundary
./gradlew :core:ui:check              # design-system component tests + moduleBoundary + its lint
./gradlew :core:navigation:check      # route vocabulary + the no-presentation-imports guard
./gradlew :feature:widget:check       # the widgets + moduleBoundary + its own lint
./gradlew :feature:onboarding:check   # the first-run flow
./gradlew :feature:about:check        # about/help/more
./gradlew :feature:tools:check        # zakat
./gradlew :feature:calendar:check     # Islamic calendar
./gradlew :feature:search:check       # search + Ask with Proof
./gradlew :feature:content:check      # the library — eight screen packages
./gradlew :feature:tracker:check      # prayer tracking, fasting, tasbih
./gradlew :feature:quran:check        # reader, khatam, bookmarks
./gradlew :feature:prayer:check       # prayer times, qibla, night worship
./gradlew :feature:settings:check     # settings, location, sync
./gradlew :feature:home:check         # the Home screen
./gradlew :feature:stats:check        # the Statistics page
./gradlew :app:jacocoTestReport --dry-run   # see below — seconds, and catches a whole class of red CI
./gradlew lintDebug                   # SLOW and CI-blocking — every module, not just :app
python3 scripts/check_docs.py         # docs still describe the code (no toolchain needed)

# Only when a Route, a ScreenTags entry or a screen's signature changed:
./gradlew :app:assembleDebugAndroidTest
```

**None of the first four compile `androidTest`.** `FeatureNavigationTest` names `ScreenTags`
constants directly, so removing or renaming one leaves the instrumented source set broken while
all four gates stay green — a branch that goes out clean locally and red on the emulator. If you
touched navigation, build `androidTest` too.

**The configuration cache turns a build-script mistake into a failed build, and `--dry-run`
is how you find one cheaply.** `gradle.properties` sets `configuration-cache=true` with
`problems=fail`, so a task action that captures a build-script *function* or an instance of a
build-script *class* fails the build with *"cannot serialize Gradle script object references"* —
at cache-**storage** time, which happens whether or not the task's own dependencies can run. That
matters here because several gates (`jacocoTestReport`, `assembleRelease`) depend on
`fetchNimazData`, which needs a credential for the private content repo; without one those tasks
never execute locally and the mistake reaches CI. `--dry-run` still configures the build and
stores the cache entry, so it catches the problem in seconds with no credential. Inside a
`doLast`, capture plain values — `String`, `List<Pair<String, String>>`, a `Provider` — and
inline the logic rather than calling a helper declared in the same script.

**`lintDebug` is a real gate, not an optional extra.** `fastlane/Fastfile`'s `test` lane runs
`:app:testDebugUnitTest` *and* `:app:lintDebug` — the same two tasks listed above — so every PR
check fails on a lint **error**, and lint catches a class of defect the other three cannot:
`LocalContextGetResourceValueCall` (a `context.getString`
inside a composable, which does not re-resolve across a configuration change) and
`MissingTranslation` (a new string absent from a shipped locale). Neither breaks a build or a test.
It is slow, and running it is still cheaper than a red `dev`.

Requires JDK 21 + Android SDK (compileSdk 37.2); set `sdk.dir` in `local.properties` or
`ANDROID_HOME`. Develop on a feature branch; do not push to `dev` without explicit approval.

## Known deviations & cleanup backlog

Resolved vs open deviations are tracked in **§9 of `docs/ARCHITECTURE.md`**. A tick-box backlog
of clean-architecture anti-patterns to chip away at (with detection commands) lives in
**[`docs/CLEAN_ARCHITECTURE_CHECKLIST.md`](docs/CLEAN_ARCHITECTURE_CHECKLIST.md)** — do not copy
open items; fix them and tick the box.
</content>
