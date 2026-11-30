package com.arshadshah.nimaz.presentation.screens.dua

import androidx.compose.foundation.background
import com.arshadshah.nimaz.presentation.theme.NimazLayout
import com.arshadshah.nimaz.presentation.components.atoms.NimazSectionHeader
import androidx.compose.runtime.getValue
import com.arshadshah.nimaz.presentation.components.organisms.NimazTopBarActions
import com.arshadshah.nimaz.presentation.components.organisms.NimazMenuAction
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DoorFront
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.Nightlight
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.DuaCategory
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadge
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeEmphasis
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeShape
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconVariant
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorDefaults
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorState
import com.arshadshah.nimaz.presentation.components.molecules.NimazLoadingState
import com.arshadshah.nimaz.presentation.components.organisms.NimazBackTopAppBar
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.viewmodel.content.DuaEvent
import com.arshadshah.nimaz.presentation.viewmodel.content.DuaViewModel
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox
import androidx.compose.foundation.lazy.rememberLazyListState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuasCollectionScreen(
    onNavigateBack: () -> Unit,
    onNavigateToCategory: (String) -> Unit,
    onNavigateToBookmarks: () -> Unit,
    onNavigateToSearch: () -> Unit = {},
    viewModel: DuaViewModel = hiltViewModel()
) {
    val state by viewModel.collectionState.collectAsStateWithLifecycle()
    val favoritesState by viewModel.favoritesState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    LaunchedEffect(Unit) {
        viewModel.onEvent(DuaEvent.LoadFavorites)
        viewModel.onEvent(DuaEvent.LoadTodayProgress)
    }

    NimazScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            NimazBackTopAppBar(
                title = stringResource(R.string.duas_adhkar),
                onBackClick = onNavigateBack,
                scrollBehavior = scrollBehavior,
                actions = {
                    // At most two icons (U22): three squeezed the title to "Dua…" on a 360dp
                    // phone. Search stays an icon; bookmarks and the sort order go in ⋮.
                    NimazTopBarActions(
                        listOf(
                            NimazMenuAction(
                                text = stringResource(R.string.search_title),
                                icon = Icons.Default.Search,
                                onClick = onNavigateToSearch,
                            ),
                            NimazMenuAction(
                                text = stringResource(R.string.bookmarks),
                                icon = Icons.Default.Bookmark,
                                onClick = onNavigateToBookmarks,
                            ),
                            NimazMenuAction(
                                text = stringResource(
                                    if (state.sortAlphabetical) R.string.sort_categories_default
                                    else R.string.sort_categories_alphabetically
                                ),
                                icon = Icons.Default.SortByAlpha,
                                onClick = { viewModel.onEvent(DuaEvent.ToggleCategoriesSort) },
                            ),
                        )
                    )
                }
            )
        }
    ) { paddingValues ->
        val errorRes = state.error
        if (state.isLoading) {
            NimazLoadingState(modifier = Modifier.padding(paddingValues))
        } else if (errorRes != null) {
            // Before the collection load was guarded, a content-database fault killed the
            // collector and left the spinner up for good. It now resolves to this — and
            // says what failed, rather than printing a red line.
            NimazErrorState(
                title = stringResource(errorRes.message),
                message = stringResource(R.string.dua_load_failed_body),
                kind = errorRes.kind,
                details = errorRes.details,
                primaryAction = NimazErrorDefaults.retry(
                    onRetry = { viewModel.onEvent(DuaEvent.LoadAllCategories) },
                    label = stringResource(R.string.try_again),
                ),
                modifier = Modifier.padding(paddingValues),
            )
        } else {
            val scrollbarState = rememberLazyListState()
            NimazScrollbarBox(
                state = scrollbarState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
            ) {
                LazyColumn(
                    state = scrollbarState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {

                    // Favorites Section
                    if (favoritesState.favorites.isNotEmpty()) {
                        item {
                            NimazSectionHeader(
                                title = stringResource(R.string.favorites),
                                modifier = Modifier.padding(start = NimazLayout.ScreenGutter, end = NimazLayout.ScreenGutter, top = 16.dp, bottom = 12.dp),
                            )
                        }
                    }

                    if (state.sortAlphabetical) {
                        // Alphabetical mode: a single flat A–Z list (the curated
                        // Daily/Situational split is meaningless once reordered).
                        item {
                            NimazSectionHeader(
                                title = stringResource(R.string.all_categories_az),
                                modifier = Modifier.padding(start = NimazLayout.ScreenGutter, end = NimazLayout.ScreenGutter, top = NimazLayout.ScreenGutter, bottom = 12.dp),
                            )
                        }

                        items(
                            items = state.filteredCategories,
                            key = { it.id }
                        ) { category ->
                            AdhkarListItem(
                                category = category,
                                onClick = { onNavigateToCategory(category.id) },
                                modifier = Modifier.padding(horizontal = NimazLayout.ScreenGutter, vertical = 5.dp)
                            )
                        }
                    } else {
                        // Daily Adhkar - 2-column grid
                        item {
                            NimazSectionHeader(
                                title = stringResource(R.string.daily_adhkar),
                                modifier = Modifier.padding(start = NimazLayout.ScreenGutter, end = NimazLayout.ScreenGutter, top = NimazLayout.ScreenGutter, bottom = 12.dp),
                            )
                        }

                        // Category grid (first 4 categories as grid cards)
                        item {
                            DailyAdhkarGrid(
                                categories = state.filteredCategories.take(4),
                                onOpen = onNavigateToCategory,
                                modifier = Modifier.padding(horizontal = NimazLayout.ScreenGutter),
                            )
                        }

                        // Situational Duas - list style
                        if (state.filteredCategories.size > 4) {
                            item {
                                NimazSectionHeader(
                                    title = stringResource(R.string.situational_duas),
                                    modifier = Modifier.padding(start = NimazLayout.ScreenGutter, end = NimazLayout.ScreenGutter, top = NimazLayout.ScreenGutter, bottom = 12.dp),
                                )
                            }

                            items(
                                items = state.filteredCategories.drop(4),
                                key = { it.id }
                            ) { category ->
                                AdhkarListItem(
                                    category = category,
                                    onClick = { onNavigateToCategory(category.id) },
                                    modifier = Modifier.padding(horizontal = NimazLayout.ScreenGutter, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The Daily Adhkar cards, sized by their content (U18).
 *
 * This was a `LazyVerticalGrid` of fixed 160dp rows inside the list, so at large text the
 * count was cut off, then the title, and the second row ran under the next section. Rows now
 * grow with their tallest card, and a wider window gets more columns rather than wider tiles.
 */
@Composable
private fun DailyAdhkarGrid(
    categories: List<DuaCategory>,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        // As many columns as keep each tile at or under MaxGridTile — the NimazGridCells rule.
        val columns = kotlin.math.ceil((maxWidth + GridGap) / (MaxGridTile + GridGap)).toInt().coerceIn(2, 4)
        Column(verticalArrangement = Arrangement.spacedBy(GridGap)) {
            categories.chunked(columns).forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(GridGap),
                ) {
                    row.forEach { category ->
                        CategoryGridCard(
                            category = category,
                            onClick = { onOpen(category.id) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                    // A short last row keeps the tiles the width of the ones above it.
                    repeat(columns - row.size) { Spacer(modifier = Modifier.weight(1f)) }
                }
            }
        }
    }
}

private val GridGap = 12.dp

/** The widest a Daily Adhkar tile gets before the row takes another column. */
private val MaxGridTile = 240.dp

@Composable
private fun CategoryGridCard(
    category: DuaCategory,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val iconColor = getCategoryColor(category.id)

    NimazCard(
        style = NimazCardStyle.FILLED,
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Icon box
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(iconColor.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                NimazIcon(
                    imageVector = getCategoryIcon(category.iconName),
                    contentDescription = null,
                    tint = iconColor,
                    size = NimazIconSize.LARGE
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = category.nameEnglish,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = pluralStringResource(
                    R.plurals.duas_count_format,
                    category.duaCount,
                    category.duaCount
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AdhkarListItem(
    category: DuaCategory,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    NimazCard(
        style = NimazCardStyle.FILLED,
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icon
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                NimazIcon(
                    imageVector = getCategoryIcon(category.iconName),
                    contentDescription = null,
                    variant = NimazIconVariant.MUTED,
                    iconSize = 22.dp
                )
            }

            Spacer(modifier = Modifier.width(15.dp))

            // Info
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.nameEnglish,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val description = category.description
                if (description != null) {
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Badge
            NimazBadge(
                text = pluralStringResource(
                    R.plurals.duas_count_format,
                    category.duaCount,
                    category.duaCount
                ),
                tone = NimazTone.ACCENT,
                emphasis = NimazBadgeEmphasis.SOFT,
                shape = NimazBadgeShape.ROUNDED,
                size = NimazBadgeSize.SMALL
            )
        }
    }
}

@Composable
private fun getCategoryColor(categoryId: String): Color {
    return when (categoryId.hashCode() % 8) {
        0 -> NimazColors.Amber // morning/gold
        1 -> NimazColors.PrayerColors.Fajr // evening/indigo
        2 -> NimazColors.PrayerColors.Isha // sleep/purple
        3 -> MaterialTheme.colorScheme.primary // prayer/teal
        4 -> NimazColors.PrayerColors.Asr // travel/orange
        5 -> NimazColors.Success // food/green
        6 -> NimazColors.PrayerColors.Maghrib // protection/red
        7 -> NimazColors.Pink // forgiveness/pink
        else -> MaterialTheme.colorScheme.primary
    }
}

/**
 * A category's icon, from the emoji code the content ships in `dua_categories.icon` (the same
 * in every language). Internal so the test can walk every shipped code.
 */
internal fun getCategoryIcon(iconName: String?): ImageVector {
    if (iconName == null) return Icons.Default.Mosque
    return when (iconName) {
        "🌅" -> Icons.Default.LightMode
        "🌙" -> Icons.Default.DarkMode
        "🤲" -> Icons.Default.Mosque
        "☀️" -> Icons.Default.WbSunny
        "😴" -> Icons.Default.Hotel
        "🏠" -> Icons.Default.Home
        "🚪" -> Icons.Default.DoorFront
        "🕌" -> Icons.Default.Mosque
        "🕋" -> Icons.Default.Mosque
        "🍽️" -> Icons.Default.Restaurant
        "✨" -> Icons.Default.AutoAwesome
        "✈️" -> Icons.Default.Flight
        "🌧️" -> Icons.Default.WaterDrop
        "💚" -> Icons.Default.Favorite
        "🙏" -> Icons.Default.VolunteerActivism
        "🚿" -> Icons.Default.WaterDrop
        "🚻" -> Icons.Default.DoorFront
        "📣" -> Icons.AutoMirrored.Filled.VolumeUp
        "👕" -> Icons.Default.Person
        "🌟" -> Icons.Default.Star
        "🤧" -> Icons.Default.AutoAwesome
        "📖" -> Icons.AutoMirrored.Filled.MenuBook
        "💰" -> Icons.Default.Savings
        "💊" -> Icons.Default.LocalHospital
        // Hardship & Calamity is a dove — calm in hardship — not a warning triangle (U28).
        "🕊️" -> Icons.Default.Spa
        "😤" -> Icons.Default.LocalFireDepartment
        "💳" -> Icons.Default.CreditCard
        "📜" -> Icons.Default.AutoStories
        "🌿" -> Icons.Default.Eco
        "👨‍👩‍👧" -> Icons.Default.Groups
        "💍" -> Icons.Default.Favorite
        "🐫" -> Icons.Default.Explore
        "🌹" -> Icons.Default.FavoriteBorder
        "🛡️" -> Icons.Default.Shield
        "🧎" -> Icons.Default.Mosque
        "🌃" -> Icons.Default.NightsStay
        "🪦" -> Icons.Default.Bedtime
        "🌛" -> Icons.Default.Nightlight
        "⚔️" -> Icons.Default.Security
        "🌬️" -> Icons.Default.WbTwilight
        "🤍" -> Icons.Default.Celebration
        "📿" -> Icons.Default.AutoAwesome
        "🤝" -> Icons.Default.Handshake
        else -> Icons.Default.Mosque
    }
}
