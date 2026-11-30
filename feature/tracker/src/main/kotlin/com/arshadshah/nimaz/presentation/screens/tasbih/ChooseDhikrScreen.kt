package com.arshadshah.nimaz.presentation.screens.tasbih

import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import com.arshadshah.nimaz.presentation.components.molecules.NimazEmptyState
import androidx.compose.foundation.background
import com.arshadshah.nimaz.presentation.theme.NimazLayout
import com.arshadshah.nimaz.presentation.components.atoms.NimazFilterChip
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.TasbihCategory
import com.arshadshah.nimaz.domain.model.TasbihPreset
import com.arshadshah.nimaz.presentation.components.atoms.ArabicText
import com.arshadshah.nimaz.presentation.components.atoms.ArabicTextSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardDefaults
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButtonSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.components.molecules.NimazConfirmDialog
import com.arshadshah.nimaz.presentation.components.molecules.NimazBottomSheet
import com.arshadshah.nimaz.presentation.components.molecules.NimazSheetSectionLabel
import com.arshadshah.nimaz.presentation.components.organisms.NimazBackTopAppBar
import com.arshadshah.nimaz.presentation.components.organisms.NimazSearchBar
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihEvent
import com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihPresetsUiState
import com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihViewModel
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox
import androidx.compose.foundation.lazy.rememberLazyListState

private data class DhikrTab(
    val category: TasbihCategory? = null,
    val mine: Boolean = false,
    val favorites: Boolean = false,
)

@Composable
private fun tabLabel(tab: DhikrTab): String = when {
    // A word, not a "★" glyph TalkBack reads as "black star" (U13); the chip draws the star.
    tab.favorites -> stringResource(R.string.favorites)
    tab.mine -> stringResource(R.string.tasbih_category_mine)
    tab.category == TasbihCategory.AFTER_PRAYER -> stringResource(R.string.tasbih_category_after_prayer)
    tab.category == TasbihCategory.MORNING -> stringResource(R.string.tasbih_category_morning)
    tab.category == TasbihCategory.EVENING -> stringResource(R.string.tasbih_category_evening)
    else -> stringResource(R.string.all)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChooseDhikrScreen(
    onBack: () -> Unit,
    onNavigateToAddPreset: () -> Unit,
    onEditPreset: (Long) -> Unit = {},
    viewModel: TasbihViewModel = hiltViewModel()
) {
    val presetsState by viewModel.presetsState.collectAsStateWithLifecycle()
    val counterState by viewModel.counterState.collectAsStateWithLifecycle()

    NimazScreenScaffold(
        topBar = {
            NimazBackTopAppBar(
                title = stringResource(R.string.tasbih_choose_dhikr),
                onBackClick = onBack,
            )
        }
    ) { padding ->
        ChooseDhikrContent(
            presetsState = presetsState,
            selectedPresetId = counterState.selectedPreset?.id,
            onSelectPreset = { preset ->
                viewModel.onEvent(TasbihEvent.SelectPreset(preset))
                onBack()
            },
            onSelectFreeCount = {
                viewModel.onEvent(TasbihEvent.ClearPreset)
                onBack()
            },
            onToggleFavorite = { viewModel.onEvent(TasbihEvent.ToggleFavorite(it)) },
            onDeletePreset = { viewModel.onEvent(TasbihEvent.DeleteCustomPreset(it)) },
            onEditPreset = onEditPreset,
            onNewTasbih = onNavigateToAddPreset,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        )
    }
}

/**
 * The dhikr list as a bottom sheet over the counter: the same [ChooseDhikrContent] the
 * `TasbihPresets` screen shows, so choosing a dhikr never leaves Tasbih. Tall and expanded at
 * once — a half-open list of adhkar is a list with its search box and New tasbih out of reach.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChooseDhikrSheet(
    presetsState: TasbihPresetsUiState,
    selectedPresetId: Long?,
    onSelectPreset: (TasbihPreset) -> Unit,
    onSelectFreeCount: () -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onDeletePreset: (Long) -> Unit,
    onEditPreset: (Long) -> Unit,
    onNewTasbih: () -> Unit,
    onDismiss: () -> Unit,
) {
    NimazBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        scrollable = false,
        contentPadding = PaddingValues(0.dp),
    ) {
        ChooseDhikrContent(
            presetsState = presetsState,
            selectedPresetId = selectedPresetId,
            onSelectPreset = onSelectPreset,
            onSelectFreeCount = onSelectFreeCount,
            onToggleFavorite = onToggleFavorite,
            onDeletePreset = onDeletePreset,
            onEditPreset = onEditPreset,
            onNewTasbih = onNewTasbih,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f),
        )
    }
}

/**
 * Choosing what to count: search, the category chips, the recently counted adhkar first, the
 * list, and New tasbih. Shared by the `TasbihPresets` screen and [ChooseDhikrSheet]; the caller
 * decides what choosing does (go back, or close the sheet).
 */
@Composable
fun ChooseDhikrContent(
    presetsState: TasbihPresetsUiState,
    selectedPresetId: Long?,
    onSelectPreset: (TasbihPreset) -> Unit,
    onSelectFreeCount: () -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onDeletePreset: (Long) -> Unit,
    onEditPreset: (Long) -> Unit,
    onNewTasbih: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    var tabIndex by remember { mutableIntStateOf(0) }
    var presetToDelete by remember { mutableStateOf<TasbihPreset?>(null) }

    val tabs = remember {
        listOf(
            DhikrTab(),
            DhikrTab(favorites = true),
            DhikrTab(TasbihCategory.AFTER_PRAYER),
            DhikrTab(TasbihCategory.MORNING),
            DhikrTab(TasbihCategory.EVENING),
            DhikrTab(mine = true),
        )
    }

    val customIds = presetsState.customPresets.map { it.id }.toSet()
    val favorites = presetsState.favorites
    val all = presetsState.defaultPresets + presetsState.customPresets
    val tab = tabs[tabIndex]
    val filtered = all.filter { preset ->
        val byTab = when {
            tab.favorites -> preset.id in favorites
            tab.mine -> preset.id in customIds
            tab.category != null -> preset.category == tab.category
            else -> true
        }
        val q = query.trim()
        val byQuery = q.isEmpty() || listOfNotNull(
            preset.name, preset.translation, preset.transliteration, preset.arabicText
        ).any { it.contains(q, ignoreCase = true) }
        byTab && byQuery
    }
    // Recent leads the unfiltered list only: inside a tab or a search it would repeat rows the
    // filter is about to show anyway.
    val recent = if (tabIndex == 0 && query.isBlank()) {
        presetsState.recentPresetIds.mapNotNull { id -> all.firstOrNull { it.id == id } }
    } else emptyList()

    presetToDelete?.let { preset ->
        NimazConfirmDialog(
            title = stringResource(R.string.tasbih_delete_preset_title),
            message = stringResource(R.string.tasbih_delete_preset_message),
            confirmText = stringResource(R.string.delete),
            cancelText = stringResource(R.string.cancel),
            titleIcon = Icons.Default.Delete,
            isDestructive = true,
            onConfirm = {
                onDeletePreset(preset.id)
                presetToDelete = null
            },
            onDismiss = { presetToDelete = null }
        )
    }

    Column(modifier = modifier) {
        // Search is its own member of the field family and the app already had one:
        // NimazSearchBar, which is this same outlined shell plus the clear button, the
        // focus border and the loading slot this hand-rolled field had none of.
        NimazSearchBar(
            query = query,
            onQueryChange = { query = it },
            onClear = { query = "" },
            placeholder = stringResource(R.string.tasbih_search_dhikr),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = NimazLayout.ScreenGutter, vertical = 4.dp),
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = NimazLayout.ScreenGutter, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(tabs.size) { i ->
                // Selectable chips with a 48dp target that say which tab is selected (U14);
                // they were 26dp badges with no selected state.
                NimazFilterChip(
                    selected = i == tabIndex,
                    onClick = { tabIndex = i },
                    label = tabLabel(tabs[i]),
                    leadingIcon = if (tabs[i].favorites) Icons.Default.Star else null,
                    showSelectedIcon = false,
                )
            }
        }

        // Free count — count anything with your own target.
        FreeCountRow(
            selected = selectedPresetId == null,
            onClick = onSelectFreeCount,
        )

        val scrollbarState = rememberLazyListState()
        NimazScrollbarBox(
            state = scrollbarState,
            modifier = Modifier.weight(1f),
        ) {
            LazyColumn(
                state = scrollbarState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = NimazLayout.ScreenGutter, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (recent.isNotEmpty()) {
                    item(key = "recent-label") {
                        NimazSheetSectionLabel(
                            text = stringResource(R.string.tasbih_recent),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    items(recent, key = { "recent-${it.id}" }) { preset ->
                        DhikrRow(
                            preset = preset,
                            selected = selectedPresetId == preset.id,
                            isFavorite = preset.id in favorites,
                            onClick = { onSelectPreset(preset) },
                            onToggleFavorite = { onToggleFavorite(preset.id) },
                        )
                    }
                    item(key = "all-label") {
                        NimazSheetSectionLabel(
                            text = tabLabel(tab),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
                // An empty tab used to be a blank list with nothing to say why (U17).
                if (filtered.isEmpty()) {
                    item(key = "empty") {
                        val q = query.trim()
                        val (title, message) = when {
                            q.isNotEmpty() -> stringResource(R.string.no_results_format, q) to
                                stringResource(R.string.no_results_hint)
                            tab.favorites -> stringResource(R.string.no_favorites_yet) to
                                stringResource(R.string.tasbih_favourites_empty_hint)
                            tab.mine -> stringResource(R.string.tasbih_mine_empty_title) to
                                stringResource(R.string.tasbih_mine_empty_hint)
                            else -> stringResource(R.string.tasbih_tab_empty_title) to
                                stringResource(R.string.no_results_hint)
                        }
                        NimazEmptyState(
                            title = title,
                            message = message,
                            icon = if (tab.favorites) Icons.Default.StarBorder else Icons.Default.Search,
                            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
                items(filtered, key = { it.id }) { preset ->
                    val isCustom = preset.id in customIds
                    SwipeableDhikrRow(
                        preset = preset,
                        selected = selectedPresetId == preset.id,
                        isFavorite = preset.id in favorites,
                        isCustom = isCustom,
                        onClick = { onSelectPreset(preset) },
                        onToggleFavorite = { onToggleFavorite(preset.id) },
                        onEdit = { onEditPreset(preset.id) },
                        onRequestDelete = { presetToDelete = preset }
                    )
                }
            }
        }

        NimazCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            style = NimazCardStyle.FILLED,
            onClick = onNewTasbih,
            shape = RoundedCornerShape(14.dp),
            tone = NimazTone.ACCENT
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NimazIcon(
                    Icons.Default.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = stringResource(R.string.new_tasbih),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableDhikrRow(
    preset: TasbihPreset,
    selected: Boolean,
    isFavorite: Boolean,
    isCustom: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    if (!isCustom) {
        DhikrRow(preset, selected, isFavorite, onClick, onToggleFavorite)
        return
    }
    // Swipe is not the only way to delete (U17): TalkBack cannot swipe a row, so Delete is also
    // the row's accessibility action, behind the same confirmation.
    val deleteLabel = stringResource(R.string.delete)
    val deleteAction = Modifier.semantics {
        customActions = listOf(
            CustomAccessibilityAction(deleteLabel) { onRequestDelete(); true }
        )
    }
    // Custom presets: swipe end→start to delete (with confirmation).
    // Pass the confirmValueChange lambda into the state so we can intercept
    // attempts to dismiss (EndToStart) and trigger the confirmation dialog
    // without automatically completing the dismiss.
    val dismissState = rememberSwipeToDismissBoxState(
        initialValue = SwipeToDismissBoxValue.Settled,
        positionalThreshold = SwipeToDismissBoxDefaults.positionalThreshold
    )

    // Observe state changes and intercept an EndToStart target by showing the
    // confirmation dialog. We immediately reset the state so the item isn't
    // automatically dismissed; the dialog's confirm action will perform deletion.
    LaunchedEffect(dismissState.currentValue) {
        if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart) {
            onRequestDelete()
            // Reset the state back to settled so the row remains visible.
            // reset() is a suspend function on the state.
            dismissState.reset()
        }
    }
    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(12.dp))
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                NimazIcon(
                    Icons.Default.Delete,
                    contentDescription = stringResource(R.string.delete),
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    ) {
        DhikrRow(preset, selected, isFavorite, onClick, onToggleFavorite, onEdit, deleteAction)
    }
}

@Composable
private fun FreeCountRow(selected: Boolean, onClick: () -> Unit) {
    NimazCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        style = if (selected) NimazCardStyle.OUTLINED else NimazCardStyle.FILLED,
        selected = selected,
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors = NimazCardDefaults.selectable(
            activeBorder = MaterialTheme.colorScheme.primary
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            NimazIcon(
                Icons.Default.Calculate,
                contentDescription = null,
                tint = NimazColors.TasbihColors.Milestone
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.free_count_label),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.tasbih_free_count_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DhikrRow(
    preset: TasbihPreset,
    selected: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    /** Non-null only for a custom preset — the default adhkar are not the user's to change. */
    onEdit: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    NimazCard(
        modifier = modifier.fillMaxWidth(),
        style = if (selected) NimazCardStyle.OUTLINED else NimazCardStyle.FILLED,
        selected = selected,
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors = NimazCardDefaults.selectable(
            container = MaterialTheme.colorScheme.surface,
            activeBorder = MaterialTheme.colorScheme.primary
        )
    ) {
        Row(
            modifier = Modifier
                .padding(start = 12.dp, end = 6.dp)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = preset.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val arabicText = preset.arabicText
                if (!arabicText.isNullOrEmpty()) {
                    ArabicText(
                        text = arabicText,
                        size = ArabicTextSize.SMALL,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
            if (onEdit != null) {
                NimazIconButton(
                    icon = Icons.Default.Edit,
                    onClick = onEdit,
                    contentDescription = stringResource(R.string.tasbih_edit_preset),
                    size = NimazIconButtonSize.SMALL,
                )
            }
            NimazIconButton(
                icon = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                onClick = onToggleFavorite,
                // Says what the tap will do: it read "Add to favorites" on a favourite too (U17).
                contentDescription = stringResource(
                    if (isFavorite) R.string.remove_from_favorites else R.string.add_to_favorites
                ),
                size = NimazIconButtonSize.SMALL,
                colors = IconButtonDefaults.iconButtonColors(
                    contentColor = if (isFavorite) NimazColors.TasbihColors.Milestone
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
            Box(
                modifier = Modifier
                    .background(
                        MaterialTheme.colorScheme.surfaceContainer,
                        RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "${preset.targetCount}×",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
