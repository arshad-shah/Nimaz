package com.arshadshah.nimaz.presentation.screens.content

import com.arshadshah.nimaz.core.navigation.popBackStackFrom
import com.arshadshah.nimaz.core.navigation.navigateFrom
import com.arshadshah.nimaz.core.navigation.toRoute

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.toRoute
import com.arshadshah.nimaz.core.navigation.NamesTab
import com.arshadshah.nimaz.core.navigation.Route
import com.arshadshah.nimaz.core.navigation.ScreenTags
import com.arshadshah.nimaz.core.navigation.navigateInAppFrom
import com.arshadshah.nimaz.core.navigation.navigateToTab
import com.arshadshah.nimaz.core.navigation.taggedComposable
import com.arshadshah.nimaz.domain.model.DuaOccasion
import com.arshadshah.nimaz.domain.model.HadithGrade
import com.arshadshah.nimaz.presentation.screens.adaptive.AdaptiveDuaScreen
import com.arshadshah.nimaz.presentation.screens.adaptive.AdaptiveHadithScreen
import com.arshadshah.nimaz.presentation.screens.adaptive.AdaptiveNamesScreen
import com.arshadshah.nimaz.presentation.screens.asma.AsmaUlHusnaDetailScreen
import com.arshadshah.nimaz.presentation.screens.asmaunnabi.AsmaUnNabiDetailScreen
import com.arshadshah.nimaz.presentation.screens.dua.DuaCategoryScreen
import com.arshadshah.nimaz.presentation.screens.dua.DuaOccasionScreen
import com.arshadshah.nimaz.presentation.screens.dua.DuaReaderScreen
import com.arshadshah.nimaz.presentation.screens.dua.DuasCollectionScreen
import com.arshadshah.nimaz.presentation.screens.hadith.HadithChaptersScreen
import com.arshadshah.nimaz.presentation.screens.hadith.HadithReaderScreen
import com.arshadshah.nimaz.presentation.screens.names.FavouritesScreen
import com.arshadshah.nimaz.presentation.screens.prophets.ProphetDetailScreen
import com.arshadshah.nimaz.presentation.screens.qaida.QaidaHomeScreen
import com.arshadshah.nimaz.presentation.screens.qaida.QaidaLettersScreen
import com.arshadshah.nimaz.presentation.screens.qaida.QaidaReaderScreen
import com.arshadshah.nimaz.presentation.viewmodel.content.HadithReaderTarget

/**
 * The 19 Content destinations — dua, hadith, qaida, the name catalogues and the prophets.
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
fun NavGraphBuilder.contentGraph(navController: NavController) {
    // Qaida (children's Arabic reader) screens
    taggedComposable<Route.LearnToPray>(ScreenTags.LearnToPray) { backStackEntry ->
        com.arshadshah.nimaz.presentation.screens.learnpray.LearnToPrayScreen(
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onOpenReference = { target -> navController.navigateFrom(backStackEntry, target.toRoute()) },
        )
    }
    taggedComposable<Route.QaidaHome>(ScreenTags.QaidaHome) { backStackEntry ->
        QaidaHomeScreen(
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onOpenLesson = { lessonId -> navController.navigateFrom(backStackEntry, Route.QaidaReader(lessonId)) },
            onOpenLetters = { navController.navigateFrom(backStackEntry, Route.QaidaLetters) },
        )
    }

    taggedComposable<Route.QaidaReader>(ScreenTags.QaidaReader) { backStackEntry ->
        val args = backStackEntry.toRoute<Route.QaidaReader>()
        QaidaReaderScreen(
            lessonId = args.lessonId,
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            // The next lesson replaces this one, so back still returns to the journey.
            onOpenLesson = { next ->
                navController.navigateFrom(backStackEntry, Route.QaidaReader(next)) {
                    popUpTo<Route.QaidaReader> { inclusive = true }
                }
            },
        )
    }

    taggedComposable<Route.QaidaLetters>(ScreenTags.QaidaLetters) { backStackEntry ->
        QaidaLettersScreen(
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
        )
    }

    // Hadith screens
    taggedComposable<Route.HadithHome>(ScreenTags.HadithHome) { backStackEntry ->
        AdaptiveHadithScreen(
            onNavigate = { navController.navigateFrom(backStackEntry, it) },
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onNavigateToSearch = { navController.navigateFrom(backStackEntry, Route.HadithSearch) },
            onNavigateToBookmarks = { navController.navigateFrom(backStackEntry, Route.HadithBookmarks) },
            onNavigateToGrade = { grade ->
                navController.navigateFrom(backStackEntry, Route.HadithByGrade(grade.name))
            },
        )
    }

    taggedComposable<Route.HadithBook>(ScreenTags.HadithBook) { backStackEntry ->
        val args = backStackEntry.toRoute<Route.HadithBook>()
        HadithChaptersScreen(
            bookId = args.bookId,
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onNavigateToChapter = { bookId, chapterId ->
                navController.navigateFrom(backStackEntry, Route.HadithChapter(bookId, chapterId))
            }
        )
    }

    taggedComposable<Route.HadithChapter>(ScreenTags.HadithChapter) { backStackEntry ->
        val args = backStackEntry.toRoute<Route.HadithChapter>()
        HadithReaderScreen(
            target = HadithReaderTarget.Chapter(args.chapterId),
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onNavigateToSettings = { navController.navigateFrom(backStackEntry, Route.HadithSettings) }
        )
    }

    taggedComposable<Route.HadithReader>(ScreenTags.HadithReader) { backStackEntry ->
        val args = backStackEntry.toRoute<Route.HadithReader>()
        HadithReaderScreen(
            target = HadithReaderTarget.ById(args.hadithId),
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onNavigateToSettings = { navController.navigateFrom(backStackEntry, Route.HadithSettings) }
        )
    }

    taggedComposable<Route.HadithByNumber>(ScreenTags.HadithByNumber) { backStackEntry ->
        val args = backStackEntry.toRoute<Route.HadithByNumber>()
        HadithReaderScreen(
            target = HadithReaderTarget.ByNumber(args.bookId, args.hadithNumber),
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onNavigateToSettings = { navController.navigateFrom(backStackEntry, Route.HadithSettings) }
        )
    }

    taggedComposable<Route.HadithByGrade>(ScreenTags.HadithByGrade) { backStackEntry ->
        val args = backStackEntry.toRoute<Route.HadithByGrade>()
        HadithReaderScreen(
            // A grade name this build does not know resolves to nothing, so the reader says so.
            target = HadithGrade.entries.firstOrNull { it.name == args.grade }
                ?.let(HadithReaderTarget::ByGrade)
                ?: HadithReaderTarget.ById(""),
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onNavigateToSettings = { navController.navigateFrom(backStackEntry, Route.HadithSettings) }
        )
    }

    // Dua screens
    taggedComposable<Route.DuaHome>(ScreenTags.DuaHome) { backStackEntry ->
        AdaptiveDuaScreen(
            // In-app, so a tab (the dua reader's "Open" Tasbih) switches tabs and keeps the bar.
            onNavigate = { navController.navigateInAppFrom(backStackEntry, it) },
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onNavigateToBookmarks = { navController.navigateFrom(backStackEntry, Route.AllBookmarks) },
            onNavigateToSearch = { navController.navigateFrom(backStackEntry, Route.DuaSearch) },
        )
    }

    taggedComposable<Route.DuaCategory>(ScreenTags.DuaCategory) { backStackEntry ->
        val args = backStackEntry.toRoute<Route.DuaCategory>()
        DuaCategoryScreen(
            categoryId = args.categoryId,
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onNavigateToDua = { duaId ->
                navController.navigateFrom(backStackEntry, Route.DuaReader(duaId))
            },
            onNavigateToOccasion = { occasion ->
                navController.navigateFrom(backStackEntry, Route.DuaOccasion(occasion.name))
            }
        )
    }

    taggedComposable<Route.DuaOccasion>(ScreenTags.DuaOccasion) { backStackEntry ->
        val args = backStackEntry.toRoute<Route.DuaOccasion>()
        DuaOccasionScreen(
            occasion = DuaOccasion.entries.firstOrNull { it.name == args.occasion }
                ?: DuaOccasion.GENERAL,
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onNavigateToDua = { duaId ->
                navController.navigateFrom(backStackEntry, Route.DuaReader(duaId))
            },
        )
    }

    taggedComposable<Route.DuaReader>(ScreenTags.DuaReader) { backStackEntry ->
        val args = backStackEntry.toRoute<Route.DuaReader>()
        DuaReaderScreen(
            duaId = args.duaId,
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onNavigateToSettings = { navController.navigateFrom(backStackEntry, Route.DuaSettings) },
            onOpenTasbih = { navController.navigateToTab(Route.Tasbih) },
        )
    }

    taggedComposable<Route.DuaFavorites>(ScreenTags.DuaFavorites) { backStackEntry ->
        DuasCollectionScreen(
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onNavigateToCategory = { categoryId ->
                navController.navigateFrom(backStackEntry, Route.DuaCategory(categoryId))
            },
            onNavigateToBookmarks = { navController.navigateFrom(backStackEntry, Route.AllBookmarks) },
            onNavigateToSearch = { navController.navigateFrom(backStackEntry, Route.DuaSearch) }
        )
    }

    // Names — three catalogues, one tabbed screen
    taggedComposable<Route.Names>(ScreenTags.Names) { backStackEntry ->
        val args = backStackEntry.toRoute<Route.Names>()
        AdaptiveNamesScreen(
            onNavigate = { navController.navigateFrom(backStackEntry, it) },
            initialTab = NamesTab.fromOrdinal(args.tab),
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
        )
    }

    taggedComposable<Route.Favourites>(ScreenTags.Favourites) { backStackEntry ->
        FavouritesScreen(
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onNavigateToAsmaUlHusna = {
                navController.navigateFrom(backStackEntry, Route.AsmaUlHusnaDetail(it))
            },
            onNavigateToAsmaUnNabi = {
                navController.navigateFrom(backStackEntry, Route.AsmaUnNabiDetail(it))
            },
            onNavigateToProphet = { navController.navigateFrom(backStackEntry, Route.ProphetDetail(it)) },
        )
    }

    taggedComposable<Route.AsmaUlHusnaDetail>(ScreenTags.AsmaUlHusnaDetail) { backStackEntry ->
        val args = backStackEntry.toRoute<Route.AsmaUlHusnaDetail>()
        AsmaUlHusnaDetailScreen(
            nameId = args.nameId,
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onOpenVerse = { surah, ayah -> navController.navigateFrom(backStackEntry, Route.QuranReader(surah, ayah)) },
        )
    }

    taggedComposable<Route.AsmaUnNabiDetail>(ScreenTags.AsmaUnNabiDetail) { backStackEntry ->
        val args = backStackEntry.toRoute<Route.AsmaUnNabiDetail>()
        AsmaUnNabiDetailScreen(
            nameId = args.nameId,
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) }
        )
    }

    taggedComposable<Route.ProphetDetail>(ScreenTags.ProphetDetail) { backStackEntry ->
        val args = backStackEntry.toRoute<Route.ProphetDetail>()
        ProphetDetailScreen(
            prophetId = args.prophetId,
            onNavigateBack = { navController.popBackStackFrom(backStackEntry) },
            onOpenVerse = { surah, ayah -> navController.navigateFrom(backStackEntry, Route.QuranReader(surah, ayah)) },
        )
    }
}
