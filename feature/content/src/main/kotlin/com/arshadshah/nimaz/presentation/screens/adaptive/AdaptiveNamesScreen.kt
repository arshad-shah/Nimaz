package com.arshadshah.nimaz.presentation.screens.adaptive

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.arshadshah.nimaz.core.navigation.NamesTab
import com.arshadshah.nimaz.core.navigation.Route
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.NameCatalog
import com.arshadshah.nimaz.presentation.screens.asma.AsmaUlHusnaDetailScreen
import com.arshadshah.nimaz.presentation.screens.asmaunnabi.AsmaUnNabiDetailScreen
import com.arshadshah.nimaz.presentation.screens.names.NamesScreen
import com.arshadshah.nimaz.presentation.screens.prophets.ProphetDetailScreen

/**
 * Names, two-pane on anything wider than a phone. One scaffold serves all three tabs because the
 * detail pane is keyed by [NameDetailArgs], which carries the catalogue as well as the id.
 */
@Composable
fun AdaptiveNamesScreen(
    onNavigate: (Route) -> Unit,
    initialTab: NamesTab,
    onNavigateBack: () -> Unit,
) = ContentListDetail<NameDetailArgs>(
    placeholderTitle = stringResource(R.string.detail_placeholder_name),
    placeholderIcon = Icons.Default.Person,
    list = { open ->
        // On a phone each catalogue's detail is its own route.
        fun detail(catalog: NameCatalog, id: Int) = when {
            open != null -> open(NameDetailArgs(catalog, id))
            catalog == NameCatalog.ASMA_UL_HUSNA -> onNavigate(Route.AsmaUlHusnaDetail(id))
            catalog == NameCatalog.ASMA_UN_NABI -> onNavigate(Route.AsmaUnNabiDetail(id))
            else -> onNavigate(Route.ProphetDetail(id))
        }
        NamesScreen(
            initialTab = initialTab,
            onNavigateBack = onNavigateBack,
            onNavigateToFavourites = { onNavigate(Route.Favourites) },
            onNavigateToAsmaUlHusna = { detail(NameCatalog.ASMA_UL_HUSNA, it) },
            onNavigateToAsmaUnNabi = { detail(NameCatalog.ASMA_UN_NABI, it) },
            onNavigateToProphet = { detail(NameCatalog.PROPHETS, it) },
        )
    },
    detail = { args, _, back ->
        val openVerse = { surah: Int, ayah: Int -> onNavigate(Route.QuranReader(surah, ayah)) }
        when (args.catalog) {
            NameCatalog.ASMA_UL_HUSNA ->
                AsmaUlHusnaDetailScreen(nameId = args.id, onNavigateBack = back, onOpenVerse = openVerse)

            NameCatalog.ASMA_UN_NABI ->
                AsmaUnNabiDetailScreen(nameId = args.id, onNavigateBack = back)

            NameCatalog.PROPHETS ->
                ProphetDetailScreen(prophetId = args.id, onNavigateBack = back, onOpenVerse = openVerse)
        }
    },
)

@kotlinx.parcelize.Parcelize
data class NameDetailArgs(
    val catalog: NameCatalog,
    val id: Int,
) : android.os.Parcelable
