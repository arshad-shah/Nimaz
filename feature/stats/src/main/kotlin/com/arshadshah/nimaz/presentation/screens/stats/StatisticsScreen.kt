package com.arshadshah.nimaz.presentation.screens.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.navigation.Route
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.ActivitySummary
import com.arshadshah.nimaz.domain.model.StatsArea
import com.arshadshah.nimaz.domain.model.StatsRange
import com.arshadshah.nimaz.domain.model.StatsRangeKind
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.atoms.NimazSegmentedControl
import com.arshadshah.nimaz.presentation.components.atoms.NimazSegmentedOption
import com.arshadshah.nimaz.presentation.components.atoms.NimazSkeleton
import com.arshadshah.nimaz.presentation.components.molecules.NimazEmptyState
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorDefaults
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorState
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox
import com.arshadshah.nimaz.presentation.components.molecules.nimazEmptyStateItem
import com.arshadshah.nimaz.presentation.components.organisms.NimazBackTopAppBar
import com.arshadshah.nimaz.presentation.theme.AdaptiveSpacing
import com.arshadshah.nimaz.presentation.theme.NimazLayout
import com.arshadshah.nimaz.presentation.theme.nimazContentWidth
import com.arshadshah.nimaz.presentation.viewmodel.stats.StatisticsEvent
import com.arshadshah.nimaz.presentation.viewmodel.stats.StatisticsUiState
import com.arshadshah.nimaz.presentation.viewmodel.stats.StatisticsViewModel

/** Test tags for the screen's regions. */
object StatisticsTags {
    const val List = "statistics_list"
    const val Skeleton = "statistics_skeleton"
    const val RangeControl = "statistics_range"
    fun areaCard(area: StatsArea) = "statistics_card_${area.name.lowercase()}"
}

/**
 * The Statistics page. With [area] null, one card per area the user has recorded in; with an
 * area, that area's detail. Each is its own back-stack entry, so the summary hands its range to
 * the detail through the route: a range picked on the summary is the one the detail opens on.
 */
@Composable
fun StatisticsScreen(
    area: StatsArea?,
    onNavigateBack: () -> Unit,
    onOpenArea: (StatsArea, StatsRangeKind) -> Unit,
    onNavigate: (Route) -> Unit,
    viewModel: StatisticsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    StatisticsContent(
        state = state,
        area = area,
        onEvent = viewModel::onEvent,
        onNavigateBack = onNavigateBack,
        onOpenArea = { opened ->
            viewModel.onEvent(StatisticsEvent.AreaOpened(opened))
            onOpenArea(opened, state.range)
        },
        onNavigate = onNavigate,
    )
}

@Composable
internal fun StatisticsContent(
    state: StatisticsUiState,
    area: StatsArea?,
    onEvent: (StatisticsEvent) -> Unit,
    onNavigateBack: () -> Unit,
    onOpenArea: (StatsArea) -> Unit,
    onNavigate: (Route) -> Unit,
) {
    NimazScreenScaffold(
        topBar = {
            NimazBackTopAppBar(
                title = stringResource(area?.let(::areaTitleRes) ?: R.string.statistics),
                onBackClick = onNavigateBack,
            )
        },
    ) { padding ->
        val summary = state.summary
        val error = state.error
        when {
            state.isLoading -> StatisticsSkeleton(Modifier.padding(padding))
            summary == null && error != null -> NimazErrorState(
                title = stringResource(error.message),
                kind = error.kind,
                details = error.details,
                primaryAction = NimazErrorDefaults.retry(
                    onRetry = { onEvent(StatisticsEvent.Retry) },
                    label = stringResource(R.string.try_again),
                ),
                modifier = Modifier.padding(padding),
            )
            summary != null -> {
                val listState = rememberLazyListState()
                NimazScrollbarBox(state = listState, modifier = Modifier.fillMaxSize().padding(padding)) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .nimazContentWidth(AdaptiveSpacing.maxContentWidth())
                            .testTag(StatisticsTags.List),
                        contentPadding = PaddingValues(horizontal = NimazLayout.ScreenGutter, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "range") {
                            RangeHeader(
                                selected = state.range,
                                range = summary.range,
                                onSelect = { onEvent(StatisticsEvent.SetRange(it)) },
                            )
                        }
                        if (area == null) {
                            summaryItems(summary, listState, onOpenArea, onNavigate)
                        } else {
                            detailItems(area, summary, listState, onNavigate)
                        }
                    }
                }
            }
        }
    }
}

private fun LazyListScope.summaryItems(
    summary: ActivitySummary,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onOpenArea: (StatsArea) -> Unit,
    onNavigate: (Route) -> Unit,
) {
    if (summary.isEmpty) {
        nimazEmptyStateItem(listState) {
            NimazEmptyState(
                title = stringResource(R.string.stats_empty_title),
                message = stringResource(R.string.stats_empty_message),
                icon = Icons.Outlined.Insights,
                iconTint = MaterialTheme.colorScheme.primary,
                actionLabel = stringResource(R.string.stats_empty_action),
                onAction = { onNavigate(Route.PrayerTracker) },
            )
        }
        return
    }
    StatsArea.entries.filter { summary.isUsed(it) }.forEach { area ->
        item(key = area.name) {
            AreaSummaryCard(area = area, summary = summary, onOpen = { onOpenArea(area) }, onNavigate = onNavigate)
        }
    }
    item(key = "footer") {
        Text(
            text = stringResource(R.string.stats_footer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
        )
    }
}

private fun LazyListScope.detailItems(
    area: StatsArea,
    summary: ActivitySummary,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onNavigate: (Route) -> Unit,
) {
    if (!summary.isUsed(area)) {
        nimazEmptyStateItem(listState) {
            NimazEmptyState(
                title = stringResource(R.string.stats_empty_title),
                message = stringResource(R.string.stats_area_empty),
                icon = areaIcon(area),
                iconTint = MaterialTheme.colorScheme.primary,
            )
        }
        return
    }
    item(key = "detail") {
        AreaDetail(area = area, summary = summary, onNavigate = onNavigate)
    }
}

@Composable
private fun RangeHeader(
    selected: StatsRangeKind,
    range: StatsRange,
    onSelect: (StatsRangeKind) -> Unit,
) {
    val kinds = StatsRangeKind.entries
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        NimazSegmentedControl(
            options = kinds.map { NimazSegmentedOption(label = stringResource(rangeLabelRes(it))) },
            selectedIndex = kinds.indexOf(selected),
            onSelect = { onSelect(kinds[it]) },
            modifier = Modifier.fillMaxWidth().testTag(StatisticsTags.RangeControl),
        )
        Text(
            text = rangeDescription(range),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun StatisticsSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = NimazLayout.ScreenGutter, vertical = 16.dp)
            .testTag(StatisticsTags.Skeleton),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        NimazSkeleton(Modifier.fillMaxWidth().height(40.dp), RoundedCornerShape(20.dp))
        repeat(SKELETON_CARDS) {
            NimazSkeleton(Modifier.fillMaxWidth().height(120.dp), RoundedCornerShape(16.dp))
        }
    }
}

private const val SKELETON_CARDS = 3
