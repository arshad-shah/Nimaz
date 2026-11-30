package com.arshadshah.nimaz.presentation.screens.adaptive

import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import com.arshadshah.nimaz.core.ui.R
import androidx.compose.ui.res.stringResource
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.Icons
import com.arshadshah.nimaz.presentation.components.molecules.NimazDetailPlaceholder
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.navigation.NavigableListDetailPaneScaffold
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import com.arshadshah.nimaz.core.navigation.Route
import com.arshadshah.nimaz.presentation.screens.dua.DuaCategoryScreen
import com.arshadshah.nimaz.presentation.screens.dua.DuaReaderScreen
import com.arshadshah.nimaz.presentation.screens.dua.DuasCollectionScreen
import com.arshadshah.nimaz.presentation.theme.currentWindowSizeClass
import com.arshadshah.nimaz.presentation.theme.isCompact
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun AdaptiveDuaScreen(
    onNavigate: (Route) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToBookmarks: () -> Unit,
    onNavigateToSearch: () -> Unit,
) {
    val windowSizeClass = currentWindowSizeClass()

    if (windowSizeClass.isCompact) {
        DuasCollectionScreen(
            onNavigateBack = onNavigateBack,
            onNavigateToCategory = { categoryId ->
                onNavigate(Route.DuaCategory(categoryId))
            },
            onNavigateToBookmarks = onNavigateToBookmarks,
            onNavigateToSearch = onNavigateToSearch,
        )
    } else {
        val navigator = rememberListDetailPaneScaffoldNavigator<DuaDetailArgs>()
        val scope = rememberCoroutineScope()

        NavigableListDetailPaneScaffold(
            navigator = navigator,
            listPane = {
                AnimatedPane {
                    DuasCollectionScreen(
                        onNavigateBack = onNavigateBack,
                        onNavigateToCategory = { categoryId ->
                            scope.launch {
                                navigator.navigateTo(
                                    ListDetailPaneScaffoldRole.Detail,
                                    DuaDetailArgs(categoryId = categoryId)
                                )
                            }
                        },
                        onNavigateToBookmarks = onNavigateToBookmarks,
                        onNavigateToSearch = onNavigateToSearch,
                    )
                }
            },
            detailPane = {
                AnimatedPane {
                    val args = navigator.currentDestination?.contentKey
                    if (args != null) {
                        if (args.duaId != null) {
                            DuaReaderScreen(
                                duaId = args.duaId,
                                onNavigateBack = { scope.launch { navigator.navigateBack() } },
                                onNavigateToSettings = { onNavigate(Route.DuaSettings) },
                                onOpenTasbih = { onNavigate(Route.Tasbih) },
                            )
                        } else {
                            DuaCategoryScreen(
                                categoryId = args.categoryId,
                                onNavigateBack = { scope.launch { navigator.navigateBack() } },
                                onNavigateToDua = { duaId ->
                                    scope.launch {
                                        navigator.navigateTo(
                                            ListDetailPaneScaffoldRole.Detail,
                                            DuaDetailArgs(
                                                categoryId = args.categoryId,
                                                duaId = duaId
                                            )
                                        )
                                    }
                                },
                                // Was left out here, so the chips did nothing on tablets (U4).
                                onNavigateToOccasion = { occasion ->
                                    onNavigate(Route.DuaOccasion(occasion.name))
                                },
                            )
                        }
                    } else {
                        // Nothing chosen yet: say what goes here rather than a blank half-screen (U12).
                        NimazDetailPlaceholder(
                            title = stringResource(R.string.detail_placeholder_dua),
                            icon = Icons.Default.Favorite,
                        )
                    }
                }
            }
        )
    }
}

@kotlinx.parcelize.Parcelize
data class DuaDetailArgs(
    val categoryId: String,
    val duaId: String? = null,
) : android.os.Parcelable
