package com.arshadshah.nimaz.presentation.screens.quran

import com.arshadshah.nimaz.core.navigation.popBackStackFrom
import com.arshadshah.nimaz.core.navigation.navigateFrom
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.toRoute
import com.arshadshah.nimaz.core.navigation.Route
import com.arshadshah.nimaz.core.navigation.ScreenTags
import com.arshadshah.nimaz.core.navigation.taggedComposable
import com.arshadshah.nimaz.domain.model.BookmarkType
import com.arshadshah.nimaz.domain.model.TopicTree
import com.arshadshah.nimaz.presentation.screens.adaptive.AdaptiveKhatamScreen
import com.arshadshah.nimaz.presentation.screens.adaptive.AdaptiveQuranScreen
import com.arshadshah.nimaz.presentation.screens.bookmarks.SavedScreen
import com.arshadshah.nimaz.presentation.screens.khatam.KhatamDetailScreen
import com.arshadshah.nimaz.presentation.screens.khatam.KhatamFormScreen

/**
 * The 21 Quran destinations — the reader, the mushaf, tafseer, topics, khatam and bookmarks.
 *
 * Split out of `NavGraph.kt` in PR 12 of #551. That file registered all 94 destinations and
 * imported 69 screen composables, which meant every screen in the app was reachable from one
 * place — and no feature could move into its own module while that was true, because `:app`
 * would have had to import from all eleven feature modules at once.
 *
 * The bodies are unchanged; only their location is. `:app` keeps the `NavHost` and calls this.
 *
 * It takes a `NavController` rather than the `onNavigate` lambda #563 sketches because 11 of the
 * 158 `navigate` calls in these blocks pass a `NavOptionsBuilder` — `popUpTo`, `launchSingleTop` —
 * which `(Route) -> Unit` cannot express, and flattening them would change back-stack behaviour
 * silently. A graph function *is* navigation wiring, so holding the controller is what it is for;
 * the rule that matters is that a **screen** must not, which `NavControllerConfinementTest`
 * enforces.
 */
fun NavGraphBuilder.quranGraph(navController: NavController) {
    taggedComposable<Route.Quran>(ScreenTags.Quran) { backStackEntry ->
        AdaptiveQuranScreen(
            onNavigate = { navController.navigateFrom(backStackEntry, it) },
            onBack = { navController.popBackStackFrom(backStackEntry) },
            onNavigateToSearch = { navController.navigateFrom(backStackEntry, Route.GlobalSearch) },
            onNavigateToTopics = { navController.navigateFrom(backStackEntry, Route.QuranTopics) },
            onNavigateToBrowse = { navController.navigateFrom(backStackEntry, Route.QuranBrowse()) },
            onNavigateToSaved = { navController.navigateFrom(backStackEntry, Route.QuranSaved) },
            onNavigateToSettings = { navController.navigateFrom(backStackEntry, Route.SettingsQuran) },
            onNavigateToKhatam = { navController.navigateFrom(backStackEntry, Route.KhatamList) },
        )
    }

    taggedComposable<Route.QuranBrowse>(ScreenTags.QuranBrowse) { backStackEntry ->
        val args = backStackEntry.toRoute<Route.QuranBrowse>()
        QuranBrowseScreen(
            initialInfoForSurah = args.infoForSurah,
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onNavigateToSurah = { surah ->
                navController.navigateFrom(backStackEntry, Route.QuranReader(surah))
            },
            onNavigateToJuz = { juz -> navController.navigateFrom(backStackEntry, Route.QuranJuz(juz)) },
            onNavigateToPage = { page -> navController.navigateFrom(backStackEntry, Route.QuranPage(page)) },
            onNavigateToAyah = { surah, ayah ->
                navController.navigateFrom(backStackEntry, Route.QuranReader(surah, ayah))
            },
            onOpenBackground = { surah ->
                navController.navigateFrom(backStackEntry, Route.SurahBackground(surah))
            },
            onOpenPassages = { surah ->
                navController.navigateFrom(backStackEntry, Route.SurahPassages(surah))
            },
            onOpenSubjects = { surah ->
                navController.navigateFrom(backStackEntry, Route.SurahSubjects(surah))
            },
            onNavigateToReciters = { navController.navigateFrom(backStackEntry, Route.SelectReciter) },
        )
    }

    // Quran screens
    taggedComposable<Route.QuranReader>(ScreenTags.QuranReader) { backStackEntry ->
        val args = backStackEntry.toRoute<Route.QuranReader>()
        QuranReaderScreen(
            surahNumber = args.surahNumber,
            initialAyahNumber = args.ayahNumber,
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onNavigateToQuranSettings = { navController.navigateFrom(backStackEntry, Route.SettingsQuran) },
            onNavigateToTafseer = { surah, ayah ->
                navController.navigateFrom(backStackEntry, Route.Tafseer(surah, ayah))
            },
            onNavigateToPassages = { surah, ayah ->
                navController.navigateFrom(backStackEntry, Route.SurahPassages(surah, ayah))
            },
            onNavigateToSubjects = { surah ->
                navController.navigateFrom(backStackEntry, 
                    if (surah != null) Route.SurahSubjects(surah) else Route.QuranTopics
                )
            },
            onNavigateToReciters = { navController.navigateFrom(backStackEntry, Route.SelectReciter) },
            onNavigateToKhatam = { id -> navController.navigateFrom(backStackEntry, Route.KhatamDetail(id)) },
            onNavigateToNextSurah = { nextSurah ->
                navController.navigateFrom(backStackEntry, Route.QuranReader(nextSurah)) {
                    popUpTo<Route.QuranReader> { inclusive = true }
                }
            },
            // Go to (or a page arrow) landing in another surah: the same hop, at a verse.
            onNavigateToAyah = { surah, ayah ->
                navController.navigateFrom(backStackEntry, Route.QuranReader(surah, ayah)) {
                    popUpTo<Route.QuranReader> { inclusive = true }
                }
            },
        )
    }

    taggedComposable<Route.TafseerChapters>(ScreenTags.TafseerChapters) { backStackEntry ->
        TafseerChaptersScreen(
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onOpenNote = { note ->
                navController.navigateFrom(backStackEntry, Route.Tafseer(note.surahNumber, note.ayahNumber, note.tafseerId, note.highlight?.startOffset))
            },
            onOpenTafseer = { surah, ayah ->
                navController.navigateFrom(backStackEntry, 
                    Route.Tafseer(
                        surahNumber = surah,
                        ayahNumber = ayah
                    )
                )
            }
        )
    }

    taggedComposable<Route.Tafseer>(ScreenTags.Tafseer) { backStackEntry ->
        val args = backStackEntry.toRoute<Route.Tafseer>()
        TafseerScreen(
            surahNumber = args.surahNumber,
            ayahNumber = args.ayahNumber,
            sourceId = args.sourceId,
            highlightOffset = args.highlightOffset,
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onNavigateToTopic = { topicId ->
                navController.navigateFrom(backStackEntry, Route.QuranTopicDetail(topicId))
            }
        )
    }

    taggedComposable<Route.SurahBackground>(ScreenTags.SurahBackground) { backStackEntry ->
        val args = backStackEntry.toRoute<Route.SurahBackground>()
        SurahBackgroundScreen(
            surahNumber = args.surahNumber,
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onOpenAyah = { surah, ayah ->
                navController.navigateFrom(backStackEntry, Route.QuranReader(surah, ayah))
            },
            onOpenTopic = { topicId ->
                navController.navigateFrom(backStackEntry, Route.QuranTopicDetail(topicId))
            }
        )
    }

    taggedComposable<Route.SurahPassages>(ScreenTags.SurahPassages) { backStackEntry ->
        val args = backStackEntry.toRoute<Route.SurahPassages>()
        SurahPassagesScreen(
            surahNumber = args.surahNumber,
            currentAyah = args.currentAyah,
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onOpenAyah = { surah, ayah ->
                navController.navigateFrom(backStackEntry, Route.QuranReader(surah, ayah))
            }
        )
    }

    taggedComposable<Route.SurahSubjects>(ScreenTags.SurahSubjects) { backStackEntry ->
        val args = backStackEntry.toRoute<Route.SurahSubjects>()
        SurahSubjectsScreen(
            surahNumber = args.surahNumber,
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onOpenTopic = { topicId, tree ->
                navController.navigateFrom(backStackEntry, 
                    Route.QuranTopicDetail(topicId, tree.wire, args.surahNumber)
                )
            },
            onBrowseAllSubjects = { navController.navigateFrom(backStackEntry, Route.QuranTopics) }
        )
    }

    taggedComposable<Route.QuranTopics>(ScreenTags.QuranTopics) { backStackEntry ->
        QuranTopicsScreen(
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onOpenTopic = { topicId, tree ->
                navController.navigateFrom(backStackEntry, Route.QuranTopicDetail(topicId, tree.wire))
            }
        )
    }

    taggedComposable<Route.QuranTopicDetail>(ScreenTags.QuranTopicDetail) { backStackEntry ->
        val args = backStackEntry.toRoute<Route.QuranTopicDetail>()
        QuranTopicDetailScreen(
            topicId = args.topicId,
            tree = TopicTree.fromWire(args.tree),
            fromSurah = args.fromSurah,
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onOpenAyah = { surah, ayah ->
                navController.navigateFrom(backStackEntry, Route.QuranReader(surah, ayah))
            },
            // The surah travels with every lateral move — a subtopic, a related
            // subject, a cross-link in the prose. Dropping it one hop in would put the
            // reader back where this whole change started, one screen later.
            onOpenTopic = { topicId, tree ->
                navController.navigateFrom(backStackEntry, 
                    Route.QuranTopicDetail(topicId, tree.wire, args.fromSurah)
                )
            }
        )
    }

    taggedComposable<Route.QuranPage>(ScreenTags.QuranPage) { backStackEntry ->
        val args = backStackEntry.toRoute<Route.QuranPage>()
        QuranReaderScreen(
            pageNumber = args.pageNumber,
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onNavigateToQuranSettings = { navController.navigateFrom(backStackEntry, Route.SettingsQuran) },
            onNavigateToTafseer = { surah, ayah ->
                navController.navigateFrom(backStackEntry, Route.Tafseer(surah, ayah))
            },
            onNavigateToPassages = { surah, ayah ->
                navController.navigateFrom(backStackEntry, Route.SurahPassages(surah, ayah))
            },
            onNavigateToSubjects = { surah ->
                navController.navigateFrom(backStackEntry, 
                    if (surah != null) Route.SurahSubjects(surah) else Route.QuranTopics
                )
            },
            onNavigateToReciters = { navController.navigateFrom(backStackEntry, Route.SelectReciter) },
            onNavigateToKhatam = { id -> navController.navigateFrom(backStackEntry, Route.KhatamDetail(id)) }
        )
    }

    taggedComposable<Route.QuranJuz>(ScreenTags.QuranJuz) { backStackEntry ->
        val args = backStackEntry.toRoute<Route.QuranJuz>()
        QuranReaderScreen(
            juzNumber = args.juzNumber,
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onNavigateToQuranSettings = { navController.navigateFrom(backStackEntry, Route.SettingsQuran) },
            onNavigateToTafseer = { surah, ayah ->
                navController.navigateFrom(backStackEntry, Route.Tafseer(surah, ayah))
            },
            onNavigateToPassages = { surah, ayah ->
                navController.navigateFrom(backStackEntry, Route.SurahPassages(surah, ayah))
            },
            onNavigateToSubjects = { surah ->
                navController.navigateFrom(backStackEntry, 
                    if (surah != null) Route.SurahSubjects(surah) else Route.QuranTopics
                )
            },
            onNavigateToReciters = { navController.navigateFrom(backStackEntry, Route.SelectReciter) },
            onNavigateToKhatam = { id -> navController.navigateFrom(backStackEntry, Route.KhatamDetail(id)) }
        )
    }

    taggedComposable<Route.QuranSaved>(ScreenTags.QuranSaved) { backStackEntry ->
        SavedScreen(
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            initialFilter = BookmarkType.QURAN,
            onNavigateToQuranAyah = { surah, ayah ->
                navController.navigateFrom(backStackEntry, Route.QuranReader(surah, ayah))
            },
            onNavigateToHadith = { bookId, hadithNumber ->
                navController.navigateFrom(backStackEntry, Route.HadithByNumber(bookId, hadithNumber))
            },
            onNavigateToDua = { duaId ->
                navController.navigateFrom(backStackEntry, Route.DuaReader(duaId))
            },
        )
    }

    taggedComposable<Route.HadithBookmarks>(ScreenTags.HadithBookmarks) { backStackEntry ->
        SavedScreen(
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            initialFilter = BookmarkType.HADITH,
            onNavigateToQuranAyah = { surah, ayah ->
                navController.navigateFrom(backStackEntry, Route.QuranReader(surah, ayah))
            },
            onNavigateToHadith = { bookId, hadithNumber ->
                navController.navigateFrom(backStackEntry, Route.HadithByNumber(bookId, hadithNumber))
            },
            onNavigateToDua = { duaId ->
                navController.navigateFrom(backStackEntry, Route.DuaReader(duaId))
            },
        )
    }

    // Khatam screens
    taggedComposable<Route.KhatamList>(ScreenTags.KhatamList) { backStackEntry ->
        AdaptiveKhatamScreen(
            onNavigate = { navController.navigateFrom(backStackEntry, it) },
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onNavigateToCreate = { navController.navigateFrom(backStackEntry, Route.KhatamCreate) },
        )
    }

    taggedComposable<Route.KhatamDetail>(ScreenTags.KhatamDetail) { backStackEntry ->
        val args = backStackEntry.toRoute<Route.KhatamDetail>()
        KhatamDetailScreen(
            khatamId = args.khatamId,
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onNavigateToRead = { surahNumber, ayahNumber ->
                navController.navigateFrom(backStackEntry, Route.QuranReader(surahNumber, ayahNumber))
            },
            onNavigateToEdit = { khatamId ->
                navController.navigateFrom(backStackEntry, Route.KhatamEdit(khatamId))
            }
        )
    }

    // Create and edit share one screen; a null id means "create".
    taggedComposable<Route.KhatamCreate>(ScreenTags.KhatamCreate) { backStackEntry ->
        KhatamFormScreen(
            khatamId = null,
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) }
        )
    }

    taggedComposable<Route.KhatamEdit>(ScreenTags.KhatamEdit) { backStackEntry ->
        val args = backStackEntry.toRoute<Route.KhatamEdit>()
        KhatamFormScreen(
            khatamId = args.khatamId,
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) }
        )
    }

    // Bookmarks
    taggedComposable<Route.AllBookmarks>(ScreenTags.AllBookmarks) { backStackEntry ->
        SavedScreen(
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onNavigateToQuranAyah = { surah, ayah ->
                navController.navigateFrom(backStackEntry, Route.QuranReader(surah, ayah))
            },
            onNavigateToHadith = { bookId, hadithNumber ->
                navController.navigateFrom(backStackEntry, Route.HadithByNumber(bookId, hadithNumber))
            },
            onNavigateToDua = { duaId ->
                navController.navigateFrom(backStackEntry, Route.DuaReader(duaId))
            },
        )
    }
}
