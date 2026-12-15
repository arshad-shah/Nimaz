package com.arshadshah.nimaz.presentation.screens.zakat

import com.arshadshah.nimaz.presentation.components.organisms.NimazMenuAction
import com.arshadshah.nimaz.presentation.components.organisms.NimazSwipeActions
import androidx.compose.foundation.layout.Arrangement
import com.arshadshah.nimaz.presentation.theme.AdaptiveSpacing
import com.arshadshah.nimaz.presentation.theme.nimazContentWidth
import com.arshadshah.nimaz.presentation.theme.NimazLayout
import androidx.compose.runtime.getValue
import androidx.compose.material3.IconButtonDefaults
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.core.common.formatCurrency
import com.arshadshah.nimaz.domain.model.ZakatHistoryEntry
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadge
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeDefaults
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeEmphasis
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazFab
import com.arshadshah.nimaz.presentation.components.atoms.NimazButtonSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazButtonVariant
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.components.molecules.NimazEmptyState
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorDefaults
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorState
import com.arshadshah.nimaz.presentation.components.molecules.ZakatSummaryHero
import com.arshadshah.nimaz.presentation.components.organisms.NimazBackTopAppBar
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.viewmodel.tools.ZakatEvent
import com.arshadshah.nimaz.presentation.viewmodel.tools.ZakatViewModel
import java.text.SimpleDateFormat
import java.util.Date
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox
import androidx.compose.foundation.lazy.rememberLazyListState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZakatHistoryScreen(
    onNavigateBack: () -> Unit,
    onNavigateToCalculator: () -> Unit,
    viewModel: ZakatViewModel = hiltViewModel()
) {
    val historyState by viewModel.historyState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    // Delete acted at once with no way back (C14); it now offers Undo.
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val deletedMessage = stringResource(R.string.zakat_calculation_deleted)
    val undoLabel = stringResource(R.string.undo)
    val onDelete: (Long) -> Unit = { id ->
        viewModel.onEvent(ZakatEvent.DeleteCalculation(id))
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = deletedMessage,
                actionLabel = undoLabel,
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.onEvent(ZakatEvent.UndoDelete)
            }
        }
    }

    NimazScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            NimazBackTopAppBar(
                title = stringResource(R.string.zakat_history_title),
                onBackClick = onNavigateBack,
                scrollBehavior = scrollBehavior
            )
        },
        floatingActionButton = {
            // Named while the list is at rest, folded to the icon once it scrolls under the bar.
            NimazFab(
                onClick = onNavigateToCalculator,
                icon = Icons.Default.Add,
                contentDescription = stringResource(R.string.cd_new_calculation),
                label = stringResource(R.string.cd_new_calculation),
                expanded = scrollBehavior.state.collapsedFraction < 0.5f,
                containerColor = MaterialTheme.colorScheme.primary,
            )
        }
    ) { paddingValues ->
        val error = historyState.error
        if (error != null) {
            // Before the empty branch: a failed read also leaves the list empty, and
            // "no zakat history yet" is the wrong thing to tell someone who has years of it.
            NimazErrorState(
                title = stringResource(error.message),
                kind = error.kind,
                details = error.details,
                primaryAction = NimazErrorDefaults.retry(
                    onRetry = { viewModel.onEvent(ZakatEvent.LoadHistory) },
                    label = stringResource(R.string.try_again),
                ),
                modifier = Modifier.padding(paddingValues),
            )
        } else if (historyState.history.isEmpty() && !historyState.isLoading) {
            NimazEmptyState(
                title = stringResource(R.string.no_zakat_history),
                message = stringResource(R.string.zakat_history_empty_message),
                icon = Icons.Default.History,
                iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                actionLabel = stringResource(R.string.zakat_calculate),
                onAction = onNavigateToCalculator,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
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
                    modifier = Modifier.fillMaxSize().nimazContentWidth(AdaptiveSpacing.maxContentWidth()),
                    contentPadding = PaddingValues(horizontal = NimazLayout.ScreenGutter, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Summary Card
                    item {
                        TotalPaidSummaryCard(
                            paidByCurrency = historyState.paidByCurrency,
                            currency = historyState.currency,
                            totalEntries = historyState.history.size
                        )
                    }

                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.zakat_history_calculation_history),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    items(
                        items = historyState.history,
                        key = { it.id }
                    ) { entry ->
                        HistoryEntryCard(
                            entry = entry,
                            currency = historyState.currencyOf(entry),
                            onMarkAsPaid = { viewModel.onEvent(ZakatEvent.MarkAsPaid(entry.id)) },
                            onDelete = { onDelete(entry.id) }
                        )
                    }

                    item {
                        Spacer(modifier = Modifier.height(80.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun TotalPaidSummaryCard(
    paidByCurrency: List<Pair<String, Double>>,
    currency: String,
    totalEntries: Int,
    modifier: Modifier = Modifier
) {
    // The plinth-only form of the shared hero: a history total has no nisab
    // verdict and no per-figure breakdown to put in tiles.
    ZakatSummaryHero(
        modifier = modifier,
        label = stringResource(R.string.zakat_history_total_paid),
        // In the currency each was paid in (C3) — it always said dollars.
        amount = if (paidByCurrency.isEmpty()) {
            formatCurrency(0.0, currency)
        } else {
            paidByCurrency.joinToString(" + ") { (code, amount) -> formatCurrency(amount, code) }
        },
        subtitle = pluralStringResource(
            R.plurals.zakat_calculations_recorded,
            totalEntries,
            totalEntries
        ),
    )
}

@Composable
private fun HistoryEntryCard(
    entry: ZakatHistoryEntry,
    currency: String,
    onMarkAsPaid: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dateFormat = SimpleDateFormat("MMM d, yyyy", LocalLocale.current.platformLocale)
    val dateString = dateFormat.format(Date(entry.calculatedAt))

    // The same swipe tray as every other saved list: Delete sits under the card, and a long
    // tap in it runs it, which the screen backs with Undo (C14). Mark as paid is *not* in the tray:
    // it is the row's main action and already a visible button on the card, which TalkBack
    // reaches on its own, and a second copy behind the swipe read as two different buttons.
    val actions = listOf(
        NimazMenuAction(stringResource(R.string.delete), Icons.Default.Delete, onDelete, destructive = true),
    )
    NimazSwipeActions(
        actions = actions,
        // With Delete alone the tray is ~84dp, so an ordinary swipe overshot it and deleted.
        // A long swipe stops at the tray; Delete is one more tap, and still has Undo.
        allowFullSwipe = false,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
    ) {
    NimazCard(
        modifier = Modifier.fillMaxWidth(),
        // A history row is a card on the page background → elevated.
        tone = NimazTone.NEUTRAL,
        style = NimazCardStyle.ELEVATED,
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Header row with date and status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dateString,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )

                NimazBadge(
                    text = if (entry.isPaid) stringResource(R.string.zakat_paid) else stringResource(
                        R.string.zakat_unpaid
                    ),
                    size = NimazBadgeSize.LARGE,
                    colors = if (entry.isPaid) {
                        NimazBadgeDefaults.feature(
                            color = NimazColors.StatusColors.Prayed,
                            emphasis = NimazBadgeEmphasis.SOFT
                        )
                    } else {
                        NimazBadgeDefaults.colors(
                            tone = NimazTone.ERROR,
                            emphasis = NimazBadgeEmphasis.SOFT
                        )
                    }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Financial details
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.net_worth),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatCurrency(entry.netWorth, currency),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = stringResource(R.string.zakat_due),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatCurrency(entry.zakatDue, currency),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = NimazColors.ZakatColors.Gold
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Nisab info
            Text(
                text = stringResource(
                    R.string.nisab_label_format,
                    entry.nisabType.name.lowercase().replaceFirstChar { it.uppercase() },
                    formatCurrency(entry.nisabValue, currency)
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Paid date if applicable
            entry.paidAt?.let { paidAt ->
                Text(
                    text = stringResource(
                        R.string.zakat_paid_on_format,
                        dateFormat.format(Date(paidAt))
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = NimazColors.StatusColors.Prayed
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!entry.isPaid) {
                    NimazButton(
                        text = stringResource(R.string.zakat_mark_as_paid),
                        onClick = closeOr(onMarkAsPaid),
                        variant = NimazButtonVariant.TONAL,
                        size = NimazButtonSize.SMALL,
                        leadingIcon = Icons.Default.Check,
                    )
                }
            }
        }
    }
    }
}

