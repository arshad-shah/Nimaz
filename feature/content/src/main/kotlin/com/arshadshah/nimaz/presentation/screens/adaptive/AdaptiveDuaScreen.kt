package com.arshadshah.nimaz.presentation.screens.adaptive

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.arshadshah.nimaz.core.navigation.Route
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.screens.dua.DuaCategoryScreen
import com.arshadshah.nimaz.presentation.screens.dua.DuaReaderScreen
import com.arshadshah.nimaz.presentation.screens.dua.DuasCollectionScreen

@Composable
fun AdaptiveDuaScreen(
    onNavigate: (Route) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToBookmarks: () -> Unit,
    onNavigateToSearch: () -> Unit,
) = ContentListDetail<DuaDetailArgs>(
    placeholderTitle = stringResource(R.string.detail_placeholder_dua),
    placeholderIcon = Icons.Default.Favorite,
    list = { open ->
        DuasCollectionScreen(
            onNavigateBack = onNavigateBack,
            onNavigateToCategory = { categoryId ->
                if (open != null) open(DuaDetailArgs(categoryId)) else onNavigate(Route.DuaCategory(categoryId))
            },
            onNavigateToBookmarks = onNavigateToBookmarks,
            onNavigateToSearch = onNavigateToSearch,
        )
    },
    detail = { args, open, back ->
        val duaId = args.duaId
        if (duaId != null) {
            DuaReaderScreen(
                duaId = duaId,
                onNavigateBack = back,
                onNavigateToSettings = { onNavigate(Route.DuaSettings) },
                onOpenTasbih = { onNavigate(Route.Tasbih) },
            )
        } else {
            DuaCategoryScreen(
                categoryId = args.categoryId,
                onNavigateBack = back,
                onNavigateToDua = { open(args.copy(duaId = it)) },
                // Was left out here, so the chips did nothing on tablets (U4).
                onNavigateToOccasion = { onNavigate(Route.DuaOccasion(it.name)) },
            )
        }
    },
)

@kotlinx.parcelize.Parcelize
data class DuaDetailArgs(
    val categoryId: String,
    val duaId: String? = null,
) : android.os.Parcelable
