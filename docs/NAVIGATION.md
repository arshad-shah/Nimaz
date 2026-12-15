# Nimaz — Navigation Map

> **Owns:** the route graph, the full route reference, the announcement route grammar, the help
> deep-link grammar, and the screen-tag contract.
> **Update when:** you add, rename or remove a `Route`; wire or unwire a destination in
> `NavGraph.kt`; add a `ScreenTags` entry; or change an announcement route key or a help
> deep-link key.
> **Verified by:** `python3 scripts/check_docs.py --only NAV` (checks `NAV-01` … `NAV-10`).
> **Related:** [`ARCHITECTURE.md` §7](ARCHITECTURE.md#7-navigation) for the patterns,
> [`SUBSYSTEMS.md` §12](SUBSYSTEMS.md#12-engagement-announcements-fcm) for where announcement
> keys come from, [`DOCUMENTATION.md`](DOCUMENTATION.md) for the update contract.

---

## Contents

1. [How navigation works](#1-how-navigation-works)
2. [Graph](#2-graph)
3. [Route reference](#3-route-reference)
4. [Announcement route grammar](#4-announcement-route-grammar)
5. [Help deep-link grammar](#5-help-deep-link-grammar)
6. [Worship reminder destinations](#6-worship-reminder-destinations)
7. [Adding / changing a route — checklist](#7-adding--changing-a-route--checklist)

---

## 1. How navigation works

Navigation is **type-safe**: a `@Serializable sealed interface Route`
(`core/navigation/Routes.kt`) plus `taggedComposable<Route.X>` wiring in
`core/navigation/NavGraph.kt`. Typed arguments are read with
`backStackEntry.toRoute<Route.X>()`; you never build or parse a string path.
Bottom navigation is the `BottomNavDestination` enum.

**Four files own the whole surface**, and they move together — but since PR 11 of #551 they no
longer live in the same Gradle module. The paths below are **package** paths, which a module move
does not change; on disk, everything except `NavGraph.kt` is now under `core/navigation/`
(the `:core:navigation` module), while `NavGraph.kt` stays in `app/` until PR 12 decomposes it.
The split is the point: every feature module needs the route *vocabulary* to declare its
destinations, and none of them should need the `NavHost`.


| File | Owns | Cross-check |
|---|---|---|
| `core/navigation/Routes.kt` | the `Route` sealed interface — every destination that exists | `NAV-01`, `NAV-02` |
| `core/navigation/NavGraph.kt` | the `NavHost` and the app shell — **no destinations since PR 12** | — |
| `presentation/screens/<feature>/<Feature>Graph.kt` × 12 | the destinations, one extension per feature | `NAV-03`, `NAV-04` |
| `core/navigation/ScreenTags.kt` | the stable test tag per destination | `NAV-05` |
| `core/navigation/AnnouncementRoutes.kt` + `HelpDeepLink.kt` | the two **external** entry grammars | `NAV-06` … `NAV-10` |
| `core/navigation/TopLevelNavigation.kt` | `asTab` / `navigateFromOutside` / `navigateInApp` — a link to a tab switches tabs | `TopLevelNavigation*Test` |
| `app/…/core/navigation/LaunchEntries.kt` + `PendingEntryEffects.kt` | what an opening intent asks for, and where each entry lands | `LaunchEntriesTest`, `PendingEntryEffectsTest` |

### The start destination, and the entries from outside

**The start destination is decided once.** `MainViewModel.startDestination` reads the first-run
flag (`AppSettings.onboardingCompleted`) a single time and latches `Route.Home` or
`Route.Onboarding`; `NavGraph` shows a loading state until it has, and only then composes the
`NavHost`. It must never change under a live host — a `NavHost` handed a new start destination
rebuilds its graph and drops the back stack — so finishing onboarding does not move it:
Onboarding pops itself onto Home (`popUpTo(Onboarding) { inclusive = true }`). That leaves a first
session whose graph *starts* on a destination no longer on the back stack, which is why every tab
switch — the bar, `navigateToTab`, and a link to a tab through `navigateFromOutside` — pops to
**`Route.Home` by name**, never to `graph.findStartDestination()`. Popping to the start
destination popped nothing on that first session and stacked every tab: `[Home, Quran, Tasbih,
Home]`, two `HomeViewModel`s, a Back that walked every tab ever touched
(`TopLevelNavigationHostTest`).

**Outside entries wait for the graph.** `MainActivity` reads its opening intent into
`LaunchEntries` and sets a pending value (`pendingRoute`, `pendingIslamicCalendar`,
`pendingAnnouncementRoute`, `pendingQuranSurah`); `PendingEntryEffects` turns each into
navigation. On a cold start those are set in `onCreate`, before the `NavHost` exists, so
`PendingEntryEffects` is composed *after* the host in `NavGraph` and each effect also suspends
until the controller has a graph. Composed above the loading gate, it navigated a controller with
no graph and crashed the launch — every widget tap, worship reminder and announcement tap that
had to start the process (`PendingEntryEffectsTest`, the cold-start cases).

**An intent is read once.** `LaunchEntries.read` returns nothing when the activity is being
recreated (`savedInstanceState != null` — a rotation or a process restore re-delivers the intent
that opened it) or was launched from Recents (`FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY`), and strips
the extras and action it consumed; `onNewIntent` calls `setIntent`. Before, a rotation re-ran the
calendar widget's navigation over wherever the reader had gone since.

**A tapped announcement is an id.** `MainActivity` is exported, so its extras can come from any
app; it never stores an announcement from them, and follows only the route of the announcement
`NimazMessagingService` stored, when the tapped id matches it — see §4 and
[`SUBSYSTEMS.md` §12.1](SUBSYSTEMS.md#121-delivery-model).

### The graph is eleven files, not one

`NavGraph.kt` was 1,420 lines: it imported 69 screen composables and registered all 94
destinations, which meant **every screen in the app was reachable from one file**. No feature could
move into its own module while that was true, because `:app` would have had to import from all
eleven feature modules at once. PR 12 of #551 split it; the file is now 281 lines holding the
`NavHost`, the navigation-suite shell and eleven calls — twelve since `:feature:stats` added
`statsGraph`:

| graph | destinations |  | graph | destinations |
|---|---:|---|---|---:|
| `quranGraph` | 19 | | `aboutGraph` | 7 |
| `contentGraph` | 20 | | `searchGraph` | 4 |
| `settingsGraph` | 20 | | `toolsGraph` | 2 |
| `trackerGraph` | 12 | | `calendarGraph` | 2 |
| `prayerGraph` | 5 | | `onboardingGraph` | 1 |
| `statsGraph` | 1 | | `homeGraph` | 1 |

> Five of these rows were wrong until #625 — `quranGraph` and `contentGraph` were listed as 21,
> `settingsGraph` as 16, `trackerGraph` as 11 and `prayerGraph` as 8. The **total** was right, which
> is exactly why nothing caught it: NAV-03 checks the 94 against `Routes.kt`, not the split. They
> were corrected by counting `taggedComposable<Route.` per file with `check_docs.py`'s own
> comment-stripping helper, after `ContentGraphTest` asserted 19 destinations against a graph
> documented as holding 21. Recount the same way before editing a row here.

Each takes a `NavController` — not the `onNavigate: (Route) -> Unit` lambda the issue sketched,
because 11 of the 158 `navigate` calls in those blocks pass a `NavOptionsBuilder` (`popUpTo`,
`launchSingleTop`) that a `(Route) -> Unit` cannot express; flattening them would change
back-stack behaviour silently. A graph function *is* navigation wiring, so holding the controller
is its job. A **screen** must not, and `NavControllerConfinementTest` enforces that — it exempts
`*Graph.kt` and nothing else.

**Adding a destination now means adding it to its feature's graph**, not to `NavGraph.kt`.
`EveryRouteIsRegisteredTest` compares the *set* of registered routes against the `Route`
declarations, in both directions, and fails on a duplicate. NAV-03 compares totals, so it cannot
see a route dropped in one graph while another is duplicated — which is exactly the shape a
copy-paste across eleven files produces, and it fails as a blank screen at runtime rather than a
build error.

**Test hooks.** Every destination is wired via the `taggedComposable<Route.X>` helper — which was
`private` inside `NavGraph.kt` and now lives in `core/navigation/TaggedComposable.kt`, because a
helper every feature module must call cannot be private to the app —
which wraps the screen in a full-size container carrying a stable `ScreenTags.X` tag; bottom-nav
items carry `ScreenTags.bottomNav(BottomNavDestination.title)` — the destination's stable English
key, **not** the label on screen, which is a `@StringRes` resolved in the reader's language
(`nav_tab_home`, `quran`, `nav_tab_tasbih`, `nav_tab_qibla`, `more`). The labels were hard-coded
English until the audit after #675; the icon carries no `contentDescription`, because the label
beside it already names the tab. Instrumented UI tests assert *which screen is shown*
by these tags rather than by on-screen text, so they survive copy and locale changes. A bare
`composable<Route.X>` is a bug — `NAV-04` fails the build for it.

**Route-scoped input is applied once per entry (#719).** A destination's composition is
disposed when another is pushed and rebuilt on Back and on rotation, while its ViewModel lives
on — so a `LaunchedEffect` that forwards a route argument or preset re-fires every time. The
ViewModel guards it instead: `SearchEvent.ApplyEntryFilter`, `BookmarksEvent.ApplyEntryFilter`
and `TasbihEvent.OpenPreset` apply once, and `SearchEvent.ApplyAiTerms` once per
`AskUiState.answerSeq`. Without that, Back reset the reader's filter or dhikr.

---

## 2. Graph

### 2.1 Top-level map

The five bottom-nav roots and what hangs off each. `More` is the hub for everything that is not
one of the four primary surfaces.

```mermaid
flowchart LR
    Onboard([Onboarding]) --> Home

    subgraph BN["Bottom navigation"]
        direction TB
        Home[Home]
        QuranHub[Quran]
        TasbihHub[Tasbih]
        Qibla[Qibla]
        More[More]
    end

    Home -->|worship card| NW["Night worship /<br/>Dua / Fasting"]
    Home -->|event card| Celebration["Celebration CTA<br/>(announcement route)"]

    QuranHub --> Q["Quran cluster<br/>§2.2"]
    TasbihHub --> T["Tasbih screens"]
    More --> H["Hadith"] & D["Dua"] & P["Prayer"] & F["Fasting"]
    More --> Z["Zakat / Calendar"] & Names["Names & Prophets"] & Kh["Khatam"] & Qaida["Qaida"]
    More --> Misc["Bookmarks · Global search · Night worship"]
    More --> S["Settings §2.3"]
    More --> LearnToPray["Learn to Pray"]
```

### 2.2 Content clusters

```mermaid
flowchart LR
    subgraph Q["Quran"]
        QuranHub[Quran] --> QuranBrowse & QuranSaved & QuranSearch
        QuranHub --> QuranTopics & TafseerChapters
        QuranBrowse --> QuranReader & QuranPage & QuranJuz
        QuranBrowse --> SurahBackground & SurahPassages & SurahSubjects
        QuranReader --> Tafseer & SurahPassages & SurahSubjects
        SurahSubjects --> QuranTopicDetail & QuranTopics
        TafseerChapters --> Tafseer
        QuranTopics --> QuranTopicDetail
        SurahBackground --> QuranTopicDetail
        Tafseer --> QuranTopicDetail
        QuranTopicDetail --> QuranTopicDetail
    end

    subgraph H["Hadith"]
        HadithHome --> HadithBook --> HadithChapter --> HadithReader
        HadithHome --> HadithSearch & HadithBookmarks & HadithSettings
        HadithHome --> HadithByGrade
        HadithBookmarks --> HadithByNumber
    end

    subgraph D["Dua"]
        DuaHome --> DuaCategory --> DuaReader
        DuaCategory --> DuaOccasion --> DuaReader
        DuaHome --> DuaFavorites & DuaSearch & DuaSettings
    end

    subgraph NW["Night worship"]
        NightWorship --> QuranReader2["QuranReader (67)"] & DuaCategory2["DuaCategory (35)"] & HadithReader2["HadithReader"]
    end

    subgraph Names["Names & Prophets"]
        NamesScreen["Names (3 tabs)"] --> AsmaUlHusnaDetail & AsmaUnNabiDetail & ProphetDetail
        NamesScreen --> Favourites
        Favourites --> AsmaUlHusnaDetail & AsmaUnNabiDetail & ProphetDetail
    end

    subgraph Kh["Khatam"]
        KhatamList --> KhatamDetail & KhatamCreate
        KhatamDetail --> KhatamEdit
    end

    subgraph Qaida["Qaida"]
        QaidaHome --> QaidaReader & QaidaLetters
    end
```

### 2.3 Practice & settings clusters

```mermaid
flowchart LR
    subgraph P["Prayer"]
        PrayerTracker --> QadaPrayers
        PrayerTimes
        MonthlyPrayerTimes
    end

    subgraph F["Fasting"]
        FastingHome --> FastingTracker & MakeupFasts
    end

    subgraph T["Tasbih"]
        TasbihHome --> TasbihCounter & TasbihPresets & TasbihStats & TasbihHistory & TasbihAddPreset
        TasbihPresets --> TasbihAddPreset
    end

    subgraph Z["Zakat / Calendar"]
        ZakatCalculator --> ZakatHistory & SettingsZakat
        IslamicCalendar --> IslamicMonth
    end

    subgraph S["Settings"]
        Settings --> SettingsPrayerCalculation & SettingsAppearance & SettingsLanguage
        SettingsPrayerCalculation --> PrayerTimesHelp
        Settings --> SettingsLocation & SettingsQuran & SettingsWidgets & SettingsSync
        Settings --> SettingsZakat
        Settings --> SettingsNotifications & SettingsHelp & SettingsAbout
        SettingsNotifications --> SettingsNotificationsPrayers & SettingsWorshipReminders
        SettingsNotifications --> SettingsNotificationsWeekly & SettingsNotificationsSound
        SettingsNotifications --> SettingsNotificationsDiagnostics
        SettingsQuran --> SelectReciter & SelectTranslation
        SettingsHelp --> HelpTopicDetail & HelpGuide
        SettingsAbout --> Licenses --> LicenseDetail
        GlobalSearch --> SearchSettings
    end
```

> These graphs show **primary reachability**, not every edge — most screens can also be reached
> via announcement routes, help deep links and cross-feature actions. The complete, authoritative
> list of destinations is §3; the complete list of external entry points is §4 and §5.

---

## 3. Route reference

All routes live in `core/navigation/Routes.kt` and are wired in the eleven feature graph
extensions (`NavGraph.kt` calls them; it registers nothing itself)
(95 `composable<Route.X>` destinations). `data object` = no args; `data class` = typed args.
Every route below also has a `ScreenTags` entry of the same name.

### 3.1 Bottom navigation (`BottomNavDestination`)
| Route | Args | Screen |
|-------|------|--------|
| `Home` | — | HomeScreen |
| `Quran` | — | QuranHomeScreen on a phone. On a tablet (`AdaptiveQuranScreen`) the list pane is Browse, which carries Quran home's ways out in its top bar (Search, then Saved, Khatam, Subjects and Quran settings in an overflow) and passes surah info's Background, Passages and Subjects on to `SurahBackground` / `SurahPassages` / `SurahSubjects` |
| `Tasbih` | — | TasbihHomeScreen |
| `QiblaNav` → `Qibla` | — | QiblaScreen |
| `More` | — | MoreScreen (hub) |

### 3.2 Quran
| Route | Args | Screen |
|-------|------|--------|
| `QuranReader` | `surahNumber: Int, ayahNumber: Int = 1` | QuranReaderScreen |
| `QuranPage` | `pageNumber: Int` | QuranPageScreen (mushaf) |
| `QuranJuz` | `juzNumber: Int` | QuranJuzScreen |
| `QuranSearch` | — | QuranSearchScreen |
| `QuranBrowse` | `infoForSurah: Int? = null` | QuranBrowseScreen — **the** way to find a place in the Qur'an, **juz first**: the 30 juz in order (`QuranStructure.juzSections`, from the content database's `juzs` table via `GetJuzHeadingsUseCase`), each under a slim **sticky** heading — number tile, "Juz N", its opening words (the first two words of its first verse, juz 1 named by 2:1 as printed mushafs do) — that opens `QuranJuz` when tapped. Under it, a surah that *begins* in the juz gets its full row (medallion, names, Makkah/Madinah, "286 verses · pages 2–49" or "verses 1–141 of 286 · pages 2–21" when it runs on, the 48dp info button) and opens `QuranReader`; a surah carried over from the juz before gets a slim "continued" row ("2:253–286 · pages 42–49") that opens `QuranReader` **at that verse**. 135 rows over the whole Qur'an. The fast-scroll bubble names "Juz N · surah"; tablets keep the headings full width and set each juz's rows two to a line, the two rows of a line one height (the taller one's — a floor, never a cap, so nothing wraps out of view). One field that parses a name, a number, `juz 15` and `page 299` alike (`QuranSearchQuery`). Replaces the Surah/Juz/Page sub-tabs that lived inside `Quran`; page stops being a browse tab because it was never an index, it was the door to a reading *mode*. `infoForSurah` raises the surah-info sheet on arrival, which is where the `quran/surah/{n}/info` announcement key lands now that surah info is a sheet rather than a screen |
| `QuranSaved` | — | SavedScreen — everything the user has marked, filtered on two axes: **what** (Qur'an / Hadith / Dua) and **how** (bookmarked / favourited / annotated). App-wide rather than Qur'an-scoped because the store always was — `bookmarks` is one table keyed by `(kind, target_id)` — so scoping it down would strand a reader's hadith and dua marks. Absorbs the retired `QuranBookmarks` and the Qur'an home's old Favorites tab |
| `SurahBackground` | `surahNumber: Int` | SurahBackgroundScreen — the surah's long-form background, read continuously under a sticky index of `SurahOverviewGroup` pills. Its own destination because the longest is 47 KB of prose |
| `SurahPassages` | `surahNumber: Int, currentAyah: Int? = null` | SurahPassagesScreen — the passage outline, up to 282 rows. `currentAyah` is supplied when it is opened **from the reader**, so the passage containing that verse is marked and scrolled to; null from surah info, where there is no such place to be |
| `TafseerChapters` | — | TafseerChaptersScreen — the surah picker that fronts the commentary; the `tafseer` announcement key and the `tafseer` help deep link both land here |
| `Tafseer` | `surahNumber: Int, ayahNumber: Int = 1` | TafseerScreen |
| `SurahSubjects` | `surahNumber: Int` | SurahSubjectsScreen — **the surah-scoped subject list**, ordered by how many of *this* surah's verses each subject takes. Its own destination rather than `QuranTopics` with an argument, because it answers a different question: the browser walks a hierarchy from its roots, this is a flat list of what these verses are cited under. Reached from surah info's "Subjects in this surah" and from the reader's overflow whenever a surah is on screen — both of which used to open `QuranTopics` at the top of the thematic tree, the same twenty roots whichever surah you came from. Offers `QuranTopics` at the bottom for the general question |
| `QuranTopics` | — | QuranTopicsScreen — the subject browser. **One route for the whole tree:** it expands in place and `QuranTopicsViewModel` holds the expanded set and the focus, so opening four levels and closing them again is one back-stack entry, not four. Reachable from the Qur'an home's browse card, from `SurahSubjects`, and from the reader's overflow in page/juz mode before a surah has resolved |
| `QuranTopicDetail` | `topicId: Int, tree: String = "thematic", fromSurah: Int? = null` | QuranTopicDetailScreen. `tree` is a `TopicTree.wire` value rather than the enum, because a route argument needs a `NavType`; an unrecognised value falls back to the thematic tree. `fromSurah` is the surah the reader arrived from: it filters nothing, but that surah's citations are pinned to the top of the list and badged, and it **travels with every lateral move** — subtopic, related subject, `topic:` cross-link — so the surah is not dropped one hop in. Reachable from `SurahSubjects`, from the browser, from a `topic:` link in a surah's background, from the Tafseer screen's topic chips, and **from itself** |
| `SelectReciter` | — | SelectReciterScreen |
| `SelectTranslation` | — | SelectTranslationScreen |

### 3.3 Hadith
| Route | Args | Screen |
|-------|------|--------|
| `HadithHome` | — | HadithCollectionScreen |
| `HadithBook` | `bookId: String` | HadithBookScreen |
| `HadithChapter` | `bookId: String, chapterId: String` | HadithChapterScreen |
| `HadithReader` | `hadithId: String` | HadithReaderScreen |
| `HadithByNumber` | `bookId: String, hadithNumber: Int` | HadithReaderScreen |
| `HadithByGrade` | `grade: String` (a `HadithGrade` name) | HadithReaderScreen — every hadith in the collection carrying that grade, read as one list, with the grade's label standing in for the chapter title. Reached from the "Browse by grade" pills on the collection screen; opened as `HadithReaderTarget.ByGrade` |
| `HadithSearch` | — | HadithSearchScreen |
| `HadithBookmarks` | — | HadithBookmarksScreen |
| `HadithSettings` | — | HadithSettingsScreen |

### 3.4 Dua
| Route | Args | Screen |
|-------|------|--------|
| `DuaHome` | — | DuasCollectionScreen |
| `DuaCategory` | `categoryId: String` | DuaCategoryScreen |
| `DuaOccasion` | `occasion: String` (a `DuaOccasion` name; an unknown value falls back to `GENERAL`) | DuaOccasionScreen — every dua filed under one occasion, across the curated categories. Reached by tapping the occasion under a dua's title in a category list; the only producer of `DuaListEvent.LoadOccasion` |
| `DuaReader` | `duaId: String` | DuaReaderScreen |
| `DuaFavorites` | — | DuaFavoritesScreen |
| `DuaSearch` | — | DuaSearchScreen |
| `DuaSettings` | — | DuaSettingsScreen |

### 3.5 Prayer
| Route | Args | Screen |
|-------|------|--------|
| `PrayerTimes` | — | PrayerTimesScreen |
| `PrayerTracker` | — | PrayerTrackerScreen |
| `QadaPrayers` | — | QadaPrayersScreen |
| `MonthlyPrayerTimes` | — | MonthlyPrayerTimesScreen |

### 3.6 Fasting
| Route | Args | Screen |
|-------|------|--------|
| `FastingHome` | — | FastTrackerScreen |
| `FastingTracker` | — | FastTrackerScreen |
| `MakeupFasts` | — | MakeupFastsScreen |

> **`Route.MakeupFasts` is back**, and this note is kept rather than deleted because it used to
> say the opposite. Make-up fasts was a standalone route, became a tab inside `FastTrackerScreen`,
> and is a route again as of the 2026-08 fasting redesign: the tab row was the only thing keeping
> the tracker from being one uninterrupted scroll, and two tabs is a poor price for that. The
> pendulum has swung twice; if it is ever pushed back, say why here.

### 3.7 Night worship
| Route | Args | Screen |
|-------|------|--------|
| `NightWorship` | — | NightWorshipScreen |

> **Reached from the Home worship card** (Tahajjud / Witr) **and from More → Daily Practice →
> Night Worship**, so the hub is usable outside the reminder window too. The other nine reminder
> types route to screens that already existed — see §6.
>
> The hub itself deep-links onward to `QuranReader(67)` (Al-Mulk), `DuaCategory(35)` (Witr & night
> prayer duas) and `HadithReader` (Bukhari 1145). It holds an **in-memory** rakah tally only:
> nothing is persisted, so there is no new entity, DAO or migration.

### 3.8 Tasbih
| Route | Args | Screen |
|-------|------|--------|
| `TasbihHome` | — | TasbihHomeScreen |
| `TasbihCounter` | `presetId: Long? = null` | TasbihCounterScreen |
| `TasbihPresets` | — | TasbihPresetsScreen (`ChooseDhikrScreen`). The counter itself no longer navigates here: its dhikr header opens the same `ChooseDhikrContent` as a sheet over the counter (`ChooseDhikrSheet`), so choosing a dhikr never leaves Tasbih. The route stays for its deep link (`tasbih/presets`) and any other entry point |
| `TasbihStats` | — | TasbihHistoryScreen (its stats header) |
| `TasbihHistory` | — | TasbihHistoryScreen |
| `TasbihAddPreset` | `presetId: Long? = null` | AddPresetScreen — creates a custom dhikr when `presetId` is null, edits that one when it is set. One destination rather than two near-identical forms |

### 3.9 Zakat, Qibla, Calendar
| Route | Args | Screen |
|-------|------|--------|
| `ZakatCalculator` | — | ZakatCalculatorScreen |
| `ZakatHistory` | — | ZakatHistoryScreen |
| `SettingsZakat` | — | ZakatSettingsScreen — the nisab basis, the metal prices it is priced from, and the display currency. Reached from the calculator's top bar and from the Settings hub; on a wide screen the hub renders it as a detail pane (`SettingsDetailPane.ZAKAT`) instead of navigating |
| `Qibla` | — | QiblaScreen |
| `IslamicCalendar` | — | IslamicCalendarScreen |
| `IslamicMonth` | `month: Int, year: Int` | IslamicCalendarScreen (opened on that Hijri month; `CalendarViewModel` reads the args from `SavedStateHandle`) |

### 3.10 Qaida (children's Arabic reader)
| Route | Args | Screen |
|-------|------|--------|
| `LearnToPray` | — | LearnToPrayScreen — More → Learning; preparation, an explicit two-rak‘ah walkthrough, and lesson completion. Each step's recitations, audio notes and sources open in a sheet from the pinned *What to say* card. Citations emit `ContentTarget` to the graph, which uses `toRoute()` to open the existing Qur’an/hadith reader; Back retains the lesson position and figure. It never records a performed prayer. |
| `QaidaHome` | — | QaidaHomeScreen |
| `QaidaReader` | `lessonId: Int` | QaidaReaderScreen |
| `QaidaLetters` | — | QaidaLettersScreen |

### 3.11 Names & Prophets
| Route | Args | Screen |
|-------|------|--------|
| `Names` | `tab: Int = 0` | AdaptiveNamesScreen → NamesScreen |
| `Favourites` | — | FavouritesScreen |
| `AsmaUlHusnaDetail` | `nameId: Int` | AsmaUlHusnaDetailScreen |
| `AsmaUnNabiDetail` | `nameId: Int` | AsmaUnNabiDetailScreen |
| `ProphetDetail` | `prophetId: Int` | ProphetDetailScreen |

`Names` replaces `AsmaUlHusnaList`, `AsmaUnNabiList` and `ProphetsList` — three destinations,
three More entries, three search boxes and three all/favourites filter rows for what a reader
thinks of as one place. `tab` is a `NamesTab` **ordinal** rather than the enum, because a route
has to serialise into a deep link; reordering `NamesTab` therefore repoints every saved link,
and an out-of-range index falls back to the first tab rather than crashing.

`Favourites` is reached from the Names top bar and is deliberately not per-catalogue: it is
sectioned by what the item is, so consolidating the rest of the app's favourites (duas, ayat,
hadiths all carry an `isFavorite`) adds a section rather than a screen.

### 3.12 Khatam
| Route | Args | Screen |
|-------|------|--------|
| `KhatamList` | — | KhatamListScreen |
| `KhatamDetail` | `khatamId: Long` | KhatamDetailScreen |
| `KhatamCreate` | — | KhatamFormScreen (`khatamId = null`) |
| `KhatamEdit` | `khatamId: Long` | KhatamFormScreen (`khatamId = id`) |

`KhatamDetail` is also opened from the Quran reader (`QuranReader`, `QuranPage`, `QuranJuz`, and
the tablet's detail pane): the khatam pill in its top bar opens the active khatam
(`onNavigateToKhatam`, Q13).

`KhatamCreate` and `KhatamEdit` render the same `KhatamFormScreen`; a null id means create.
`KhatamEdit` is reached from the edit row in the detail screen's top-bar menu, and also hosts
archive/delete, which previously lived behind an undiscoverable long-press on the list.

The overview's top-bar add action opens create; its active card exposes separate reading and
view-plan actions. Only the active plan can enter the reader from its detail. An inactive plan
first offers an explicit activation action, and reading becomes available after the observed
active state updates, so marks are not accidentally attributed to a different plan.

### 3.13 Settings
| Route | Args | Screen |
|-------|------|--------|
| `Settings` | — | SettingsScreen |
| `SettingsPrayerCalculation` | — | PrayerCalculationSettingsScreen |
| `PrayerTimesHelp` | `section: String? = null` | PrayerTimesHelpScreen — "How prayer times work": the calculation method, Asr and high-latitude settings explained, with the user's own choices marked "Yours" and the Fajr/Isha angle table read from the calculator (`methodTwilight`). Opened from each prayer picker's "How it works", which closes the picker first; `section` (`method`, `asr`, `high_latitude`) is where it scrolls to |
| `SettingsNotifications` | — | NotificationSettingsScreen (hub → subscreens; #301) |
| `SettingsNotificationsPrayers` | — | PrayerNotificationsScreen (5 prayers · pre-adhan · sunrise; #301) |
| `SettingsWorshipReminders` | — | WorshipRemindersScreen (extended worship reminders: Tahajjud, Suhoor, Iftar, adhkar …; #300) |
| `SettingsNotificationsWeekly` | — | NotificationWeeklyScreen (Jumu'ah · Khatam; #301) |
| `SettingsNotificationsSound` | — | NotificationSoundScreen (adhan · muezzin · vibration · DND; #301) |
| `SettingsNotificationsDiagnostics` | — | NotificationDiagnosticsScreen (device checks · test · reset; #301) |
| `SettingsAppearance` | — | AppearanceSettingsScreen |
| `SettingsLanguage` | — | LanguageSettingsScreen |
| `SettingsLocation` | — | LocationSettingsScreen |
| `SettingsQuran` | — | QuranSettingsScreen |
| `SettingsWidgets` | — | WidgetsScreen |
| `SettingsSync` | — | SyncScreen |
| `SettingsAbout` | — | AboutScreen |
| `SettingsHelp` | — | HelpScreen |
| `HelpTopicDetail` | `topicId: String, itemId: String? = null` | HelpTopicDetailScreen. `itemId` is one of the topic's questions to open already answered and scrolled into view (for a link about one question, e.g. `prayer_times`/`pt_q_highlat`, and for a Help search hit on a question); null from the topic grid. `topicId` is read by `HelpTopicViewModel` from the destination's `SavedStateHandle`, not passed to the screen |
| `HelpGuide` | `guideId: String` | HelpGuideScreen — from a topic's guide row, or straight from a Help search hit on a guide. `guideId` is read by `HelpGuideViewModel` from the `SavedStateHandle` |
| `Licenses` | — | LicensesScreen |
| `LicenseDetail` | `coordinate: String` | LicenseDetailScreen — the library's Maven coordinate (`androidx.compose.ui:ui`), its unique key in the bundled catalogue. `LicenseDetailViewModel` reads it from its `SavedStateHandle` |

### 3.14 Search, bookmarks & onboarding
| Route | Args | Screen |
|-------|------|--------|
| `GlobalSearch` | — | SearchScreen — the unified library search, and the entry point for "Ask with Proof" |
| `SearchSettings` | — | SearchSettingsScreen — consent + configuration for the opt-in AI search (see [`ai-ask-with-proof.md`](ai-ask-with-proof.md)) |
| `AllBookmarks` | — | BookmarksScreen |
| `Onboarding` | — | OnboardingScreen — five pages: Welcome, Prayer Times, Learn to Pray, Progress, Setup. The system back gesture returns to the previous page; Skip jumps to Setup; Let's begin on Setup completes once. |

### 3.15 Statistics
| Route | Args | Screen |
|-------|------|--------|
| `Statistics` | `area: String? = null`, `range: String? = null` | StatisticsScreen (`:feature:stats`) — read-only figures from every area the user records in, over a rolling window (7, 30 or 365 days, or all time; 30 by default). With no `area` it is the summary, one card per area ever used; with `area` (`StatsArea` key, lowercase: `prayer`, `fasting`, `quran`, `tasbih`, `saved`, `learning`, `zakat`) it is that area's detail. An unknown key opens the summary. `range` is a `StatsRangeKind` name, so a summary card opens its detail on the window the summary was showing. Reached from the first row of More › Daily practice and the `statistics` pinned shortcut |

---

## 4. Announcement route grammar

`core/navigation/AnnouncementRoutes.kt` turns the `route` (and `route2`) value of an FCM
announcement payload into a `Route`. It is **allowlist-only**: the Firebase console never sends a
serialized `Route`, so an old app version safely ignores a key it does not recognise — the banner
hides its CTA instead of navigating somewhere unexpected. See
[`SUBSYSTEMS.md` §12](SUBSYSTEMS.md#12-engagement-announcements-fcm) for the payload itself.

**Who resolves what.** The domain layer only *validates*: `ResolveAnnouncementRouteUseCase` takes
an `isKnownFeatureKey: (String) -> Boolean` predicate (wired in `AnnouncementModule` as
`{ announcementRoute(it) != null }`) and yields `AnnouncementAction.NavigateToFeature(routeKey)`
carrying the raw key. `NavGraph` re-resolves that key with `announcementRoute(key)` and navigates.
Domain therefore never names a `Route` — but the two halves must agree, or a banner shows a CTA
that goes nowhere (or hides one that would have worked), so
`AnnouncementCtaJourneyTest` asserts the predicate and the allowlist agree for **every** static key,
reading the keys out of `AnnouncementRoutes.kt` rather than from a hand-copied list.

**A tapped notification follows the stored route, not the intent's.** The `route` a
notification tap acts on is read from the announcement `NimazMessagingService` stored from the FCM
delivery, and only when the tap's `id` matches it (`LaunchEntries.routeForTappedAnnouncement`).
The tap intent's own `route` extra is ignored: `MainActivity` is exported, and an https value
there could have come from any installed app.

```mermaid
flowchart TD
    K["payload route value"] --> N{"blank?"}
    N -->|yes| None["AnnouncementAction.None<br/>(no CTA)"]
    N -->|no| U{"starts with https://?"}
    U -->|yes| Url["AnnouncementAction.OpenUrl<br/>→ ACTION_VIEW"]
    U -->|no| Norm["trim, strip leading/trailing '/'"]
    Norm --> S{"static allowlist<br/>exact match? §4.1"}
    S -->|hit| Nav["AnnouncementAction.NavigateToFeature(routeKey)<br/>NavGraph re-resolves the key"]
    S -->|miss| G{"parameterised grammar<br/>match + in range? §4.2"}
    G -->|hit| Nav
    G -->|miss| Rejected["null → CTA hidden<br/>+ analytics announcement_route_rejected"]
```

**Tabs stay tabs.** A key that resolves to a bottom-bar tab — or to a route that duplicates one,
`TasbihHome` (`tasbih`) and `Qibla` (`qibla`) — is opened as a **tab switch**
(`navigateFromOutside` → `Route.asTab()`, `core/navigation/TopLevelNavigation.kt`), exactly as
tapping the tab does. Pushed as ordinary screens they hid the bottom bar, which shows only on the
five `BottomNavDestination` routes, and Tasbih has no back button of its own. Every other key lands
on top of Home. Help deep links, the Home Tasbih shortcut and the More screen go through the same
rule (`navigateInApp`).

**Normalisation.** The key is trimmed and stripped of leading/trailing `/`, then matched
**case-sensitively**. An empty key, a malformed key, or an integer outside its documented range
all resolve to `null`: `announcementRoute(key)` never throws, and the announcement still renders —
only its CTA disappears.

### 4.1 Static allowlist (exact matches, checked first)

| Key | Route |
|---|---|
| `home` | `Home` |
| `quran` | `Quran` |
| `quran/search` | `QuranSearch` |
| `quran/bookmarks` | `QuranSaved` |
| `quran/browse` | `QuranBrowse` |
| `tafseer` | `TafseerChapters` |
| `hadith` | `HadithHome` |
| `hadith/search` | `HadithSearch` |
| `hadith/bookmarks` | `HadithBookmarks` |
| `dua` | `DuaHome` |
| `dua/favorites` | `DuaFavorites` |
| `dua/search` | `DuaSearch` |
| `tasbih` | `TasbihHome` |
| `tasbih/presets` | `TasbihPresets` |
| `tasbih/stats` | `TasbihStats` |
| `tasbih/history` | `TasbihHistory` |
| `qibla` | `Qibla` |
| `prayer/times` | `PrayerTimes` |
| `prayer/tracker` | `PrayerTracker` |
| `prayer/stats` | `Statistics` with `area = "prayer"` — the central page on its Prayer area. It opened `PrayerStats` until that screen was removed |
| `prayer/qada` | `QadaPrayers` |
| `prayer/monthly` | `MonthlyPrayerTimes` |
| `fasting` | `FastingHome` |
| `fasting/tracker` | `FastingTracker` |
| `fasting/stats` | `Statistics` with `area = "fasting"` — the central page on its Fasting area. It opened `FastingStats`, a third route over the fasting tracker, until that was removed |
| `zakat` | `ZakatCalculator` |
| `zakat/history` | `ZakatHistory` |
| `calendar` | `IslamicCalendar` |
| `qaida` | `QaidaHome` |
| `qaida/letters` | `QaidaLetters` |
| `khatam` | `KhatamList` |
| `names` | `Names` |
| `names/allah` | `Names` (Allah tab) |
| `names/prophet` | `Names` (Prophet ﷺ tab) |
| `prophets` | `Names` (Prophets tab) |
| `favourites` | `Favourites` |
| `bookmarks` | `AllBookmarks` |
| `search` / `search/ask` | `GlobalSearch` |
| `search/settings` | `SearchSettings` |
| `settings` | `Settings` |
| `settings/appearance` | `SettingsAppearance` |
| `settings/language` | `SettingsLanguage` |
| `settings/location` | `SettingsLocation` |
| `settings/prayer-calculation` | `SettingsPrayerCalculation` |
| `settings/widgets` | `SettingsWidgets` |
| `settings/sync` | `SettingsSync` |
| `settings/about` | `SettingsAbout` |
| `settings/help` | `SettingsHelp` |
| `settings/notifications` | `SettingsNotifications` |
| `settings/notifications/worship` / `settings/worship` | `SettingsWorshipReminders` (#300) |
| `settings/notifications/prayers` | `SettingsNotificationsPrayers` (#301) |
| `settings/notifications/weekly` | `SettingsNotificationsWeekly` (#301) |
| `settings/notifications/sound` | `SettingsNotificationsSound` (#301) |
| `settings/notifications/diagnostics` | `SettingsNotificationsDiagnostics` (#301) |
| `settings/notifications/troubleshooting` | `SettingsNotificationsDiagnostics` — retained alias; the screen was renamed and this key is already published (#301) |

### 4.2 Parameterised grammar (pattern-matched after the allowlist)

| Key pattern | Route | Accepted values |
|---|---|---|
| `quran/surah/{n}` | `QuranReader` | `n` 1–114 |
| `quran/surah/{n}/ayah/{m}` | `QuranReader` | `n` 1–114, `m` 1–300 (a permissive upper bound — the reader clamps to the surah's real ayah count) |
| `quran/surah/{n}/info` | `QuranBrowse` | `n` 1–114. Surah info is a sheet now, not a screen, so the key resolves to Browse with the sheet raised — an announcement already on a device must still land where it meant to |
| `quran/page/{n}` | `QuranPage` | `n` 1–`MushafScript.MAX_TOTAL_PAGES` (847). Validated against the **largest** edition so a page link resolves regardless of the reader's active script; the reader then clamps to that script's count — 604 Madani, 548 IndoPak-16, 610 IndoPak-15, 847 IndoPak-13 (#270) |
| `quran/juz/{n}` | `QuranJuz` | `n` 1–30 |
| `tafseer/{n}` | `Tafseer` | `n` 1–114 (surah) |
| `tafseer/{n}/ayah/{m}` | `Tafseer` | `n` 1–114, `m` 1–300 |
| `dua/category/{id}` | `DuaCategory` | non-blank category id (string) |
| `dua/reader/{id}` | `DuaReader` | non-blank dua id (string) |
| `hadith/book/{id}` | `HadithBook` | non-blank book id (string) |
| `hadith/book/{id}/chapter/{cid}` | `HadithChapter` | non-blank book + chapter id (string) |
| `hadith/{id}` | `HadithReader` | non-blank hadith id, **excluding** the reserved segments `book`, `search`, `bookmarks` (which belong to the rules above and to the allowlist) |
| `tasbih/counter` | `TasbihCounter` | no preset (starts a free count) |
| `tasbih/counter/{presetId}` | `TasbihCounter` | preset id (Long) |
| `prayer/tracker/{tab}` | `PrayerTracker` / `QadaPrayers` | tab index 0–10, kept for shipped announcements written before the tab row was removed; `1` resolves to `QadaPrayers`, everything else to `PrayerTracker` |
| `qaida/lesson/{n}` | `QaidaReader` | lesson number ≥ 1 |
| `calendar/{month}/{year}` | `IslamicMonth` | month 1–12, Hijri year (any Int) |
| `names/allah/{n}` | `AsmaUlHusnaDetail` | name id 1–99 |
| `names/prophet/{n}` | `AsmaUnNabiDetail` | name id 1–99 |
| `prophets/{id}` | `ProphetDetail` | prophet id 1–99 |
| `khatam/{id}` | `KhatamDetail` | khatam id (Long) — note this is a **local** row id, so it only resolves on the device that created that khatam |

**Rules for extending this grammar.**

1. Add the key to `staticAnnouncementRoute` (preferred — cheapest and least ambiguous) or to
   `parameterisedAnnouncementRoute`, and add its row above **in the same change**. `NAV-06` and
   `NAV-07` fail the build otherwise, in both directions.
2. Range-check every integer parameter. An unbounded `toIntOrNull()` lets a console typo push a
   user into a screen that then has to defend itself.
3. Never remove or repurpose a shipped key. Old announcements can still be sitting in a user's
   DataStore; a repurposed key silently sends them somewhere else. Add a new key instead.
4. If a new segment would collide with a free-form id (as `hadith/{id}` does), add it to the
   relevant reserved-segment set — `RESERVED_HADITH_SEGMENTS` is the worked example.
5. Add a case to `AnnouncementRoutesTest` covering both the happy path and one rejected value.

---

## 5. Help deep-link grammar

`core/navigation/HelpDeepLink.kt` maps a `deeplink` key in the bundled `help.json` content onto a
`Route`, so a help step can say "open this screen for me". It is the same allowlist shape as §4 —
exact match only, no parameters, unknown keys resolve to `null` and the step simply renders
without its jump button.

| Key | Route |
|---|---|
| `home` | `Home` |
| `settings` | `Settings` |
| `prayer_settings` | `SettingsPrayerCalculation` |
| `notifications` | `SettingsNotifications` |
| `worship_reminders` | `SettingsWorshipReminders` |
| `location` | `SettingsLocation` |
| `language` | `SettingsLanguage` |
| `appearance` | `SettingsAppearance` |
| `quran_settings` | `SettingsQuran` |
| `widgets` | `SettingsWidgets` |
| `qibla` | `Qibla` |
| `calendar` | `IslamicCalendar` |
| `fasting` | `FastingTracker` |
| `tasbih` | `TasbihHome` |
| `hadith` | `HadithHome` |
| `dua` | `DuaHome` |
| `tafseer` | `TafseerChapters` |
| `khatam` | `KhatamList` |
| `zakat` | `ZakatCalculator` |
| `prayer_tracker` | `PrayerTracker` |
| `qada` | `QadaPrayers` |
| `qaida` | `QaidaHome` |

> The two grammars are deliberately **separate namespaces**: help keys are snake_case and
> authored alongside the help content, announcement keys are path-shaped and typed into the
> Firebase console. Do not alias one to the other — a shared table would mean a console typo
> could reach a help-only screen and vice versa.

---

## 6. Worship reminder destinations

`core/navigation/WorshipDestinations.kt` is the single source of truth mapping each
`WorshipReminderType` onto the screen its Home card and its notification open (the notification
via `BootReceiver.EXTRA_OPEN_WORSHIP` → `MainActivity` → `NavGraph`'s `pendingRoute`), and is asserted
exhaustively by `WorshipDestinationsTest` — so a new reminder type cannot ship without a
destination. Only `NightWorship` was added for it (§3.7); the other types route to screens that
already existed. See [`SUBSYSTEMS.md` §4](SUBSYSTEMS.md#4-prayer-time--adhan-notifications) for
how the reminders themselves are scheduled.

---

## 7. Adding / changing a route — checklist

1. Add a `@Serializable` entry to `Route` in `core/navigation/Routes.kt` (`data object` for
   no-arg, `data class` for typed args; give args sensible defaults).
2. Add a `const val X = "screen_x"` to `core/navigation/ScreenTags.kt`.
3. Wire it with `taggedComposable<Route.X>(ScreenTags.X) { backStackEntry -> … }` in its
   feature's `<Feature>Graph.kt` (`NavGraph.kt` registers nothing); read typed args with
   `backStackEntry.toRoute<Route.X>()`.
   **Never** a bare `composable<Route.X>` — the screen would be untestable.
4. Put the screen under `presentation/screens/<feature>/`.
5. Navigate via the typed route object, **from the destination's entry**:
   `navController.navigateFrom(backStackEntry, Route.X(...))`, and back with
   `navController.popBackStackFrom(backStackEntry)` (`navigateInAppFrom` for `navigateInApp`).
   Each drops a call whose destination is no longer on top of the back stack — the second tap of
   a double tap, landing while the first one's transition still shows the outgoing screen. A bare
   `navigate`/`popBackStack()` popped Home along with the screen above it, leaving a blank
   NavHost (#706). `GraphNavigationIsGuardedTest` fails on a bare call in a feature graph.
6. If it should be reachable from a help step, add a key to `core/navigation/HelpDeepLink.kt`
   **and** to §5.
7. If it should be reachable from a pushed announcement, add a key to
   `core/navigation/AnnouncementRoutes.kt` **and** to §4, following the five rules there.
8. **Update this file** — add the route to the right table in §3, and to the §2 diagram if the
   high-level map changed. Validate the Mermaid.
9. Remember: **not every `Route` is a full screen** — some features are tabs/sections inside a
   parent screen (e.g. makeup fasts inside `FastTrackerScreen`). Don't add a `composable` for
   those, and don't leave an orphaned `Route` declaration either.
10. Run `python3 scripts/check_docs.py --only NAV`. It fails on an undocumented route, a
    documented route that no longer exists, a stale destination count, an untagged destination, a
    missing `ScreenTags` entry, and an undocumented announcement or help key — in both directions.

*Keep this file honest — a route that isn't in §3 is a documentation bug, and CI treats it as one.*
