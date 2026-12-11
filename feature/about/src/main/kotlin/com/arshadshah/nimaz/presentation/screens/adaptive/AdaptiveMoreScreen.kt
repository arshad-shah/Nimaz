package com.arshadshah.nimaz.presentation.screens.adaptive

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.navigation.NavigableListDetailPaneScaffold
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.stringResource
import com.arshadshah.nimaz.core.navigation.Route
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.components.molecules.NimazDetailPlaceholder
import com.arshadshah.nimaz.presentation.screens.about.AboutScreen
import com.arshadshah.nimaz.presentation.screens.help.HelpScreen
import com.arshadshah.nimaz.presentation.screens.more.MoreMenuScreen
import com.arshadshah.nimaz.presentation.theme.currentWindowSizeClass
import com.arshadshah.nimaz.presentation.theme.isCompact
import kotlinx.coroutines.launch

/**
 * The More tab: the menu alone on a phone, and the menu beside About or Help on a tablet.
 *
 * The one difference between the two is what the About and Help rows do. On a phone they are
 * ordinary routes; on a tablet they move this scaffold's detail pane instead, so they are
 * intercepted here and every other route passes straight through to [onNavigate].
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun AdaptiveMoreScreen(
    onNavigate: (Route) -> Unit,
) {
    if (currentWindowSizeClass().isCompact) {
        MoreMenuScreen(onNavigate = onNavigate)
        return
    }

    // The pane itself is the content key: an enum is saveable as it is, so it survives
    // recreation without a parcelable wrapper.
    val navigator = rememberListDetailPaneScaffoldNavigator<MoreDetailPane>()
    val scope = rememberCoroutineScope()
    val closePane: () -> Unit = { scope.launch { navigator.navigateBack() } }

    NavigableListDetailPaneScaffold(
        navigator = navigator,
        listPane = {
            AnimatedPane {
                MoreMenuScreen(
                    onNavigate = { route ->
                        val pane = when (route) {
                            Route.SettingsAbout -> MoreDetailPane.ABOUT
                            Route.SettingsHelp -> MoreDetailPane.HELP
                            else -> null
                        }
                        if (pane == null) {
                            onNavigate(route)
                        } else {
                            scope.launch { navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, pane) }
                        }
                    },
                )
            }
        },
        detailPane = {
            AnimatedPane {
                when (navigator.currentDestination?.contentKey) {
                    MoreDetailPane.ABOUT -> AboutScreen(
                        onNavigateBack = closePane,
                        onNavigateToLicenses = { onNavigate(Route.Licenses) },
                    )

                    MoreDetailPane.HELP -> HelpScreen(onNavigateBack = closePane, onNavigate = onNavigate)

                    // Nothing chosen yet: say what goes here rather than a blank half-screen (U12).
                    null -> NimazDetailPlaceholder(
                        title = stringResource(R.string.detail_placeholder_more),
                        icon = Icons.Default.Apps,
                    )
                }
            }
        }
    )
}

enum class MoreDetailPane {
    ABOUT, HELP
}
