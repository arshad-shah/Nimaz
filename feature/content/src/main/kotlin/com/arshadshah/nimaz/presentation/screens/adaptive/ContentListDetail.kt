package com.arshadshah.nimaz.presentation.screens.adaptive

import android.os.Parcelable
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.navigation.NavigableListDetailPaneScaffold
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.vector.ImageVector
import com.arshadshah.nimaz.presentation.components.molecules.NimazDetailPlaceholder
import com.arshadshah.nimaz.presentation.theme.currentWindowSizeClass
import com.arshadshah.nimaz.presentation.theme.isCompact
import kotlinx.coroutines.launch

/**
 * The list-detail shell the dua, hadith and names libraries share.
 *
 * On a compact window the list is the whole screen and [list] is given `open = null`: the list
 * navigates to the detail's own route. Wider, the detail opens in the pane beside it, keyed by
 * [T] — `@Parcelize`, so the navigator restores which detail was showing. With nothing chosen
 * the pane says what goes there rather than leaving a blank half (U12).
 *
 * These were three files written out in full, each composing its list screen twice.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
internal fun <T : Parcelable> ContentListDetail(
    placeholderTitle: String,
    placeholderIcon: ImageVector,
    list: @Composable (open: ((T) -> Unit)?) -> Unit,
    detail: @Composable (args: T, open: (T) -> Unit, back: () -> Unit) -> Unit,
) {
    if (currentWindowSizeClass().isCompact) {
        list(null)
        return
    }
    val navigator = rememberListDetailPaneScaffoldNavigator<T>()
    val scope = rememberCoroutineScope()
    val open: (T) -> Unit = { args ->
        scope.launch { navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, args) }
    }
    NavigableListDetailPaneScaffold(
        navigator = navigator,
        listPane = { AnimatedPane { list(open) } },
        detailPane = {
            AnimatedPane {
                val args = navigator.currentDestination?.contentKey
                if (args == null) {
                    NimazDetailPlaceholder(title = placeholderTitle, icon = placeholderIcon)
                } else {
                    detail(args, open) { scope.launch { navigator.navigateBack() } }
                }
            }
        },
    )
}
