package com.arshadshah.nimaz.presentation.screens.help

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorDefaults
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorState
import com.arshadshah.nimaz.presentation.components.molecules.NimazLoadingState
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox
import com.arshadshah.nimaz.presentation.components.organisms.NimazBackTopAppBar
import com.arshadshah.nimaz.presentation.viewmodel.help.HelpDocumentUiState

/**
 * The frame a help topic and a help guide share: a back bar over loading, failure, absence, or
 * the document as a scrolling list. It was written out twice, branch for branch.
 *
 * Failure is checked before absence: a failed load also leaves the content null, and "this isn't
 * available" is the wrong thing to say about a document that is.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T : Any> HelpDocumentScaffold(
    title: String,
    state: HelpDocumentUiState<T>,
    @StringRes unavailable: Int,
    onNavigateBack: () -> Unit,
    onRetry: () -> Unit,
    content: LazyListScope.(T) -> Unit,
) {
    NimazScreenScaffold(
        topBar = { NimazBackTopAppBar(title = title, onBackClick = onNavigateBack) }
    ) { padding ->
        // Bound once: the state's fields come from a generic class, so they do not smart-cast.
        val document = state.content
        val error = state.error
        when {
            state.isLoading && document == null -> NimazLoadingState(modifier = Modifier.padding(padding))

            error != null -> NimazErrorState(
                title = stringResource(error.message),
                message = stringResource(R.string.help_load_failed_body),
                kind = error.kind,
                details = error.details,
                primaryAction = NimazErrorDefaults.retry(
                    onRetry = onRetry,
                    label = stringResource(R.string.try_again),
                ),
                modifier = Modifier.padding(padding),
            )

            document == null -> Box(
                Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(unavailable),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            else -> {
                val listState = rememberLazyListState()
                NimazScrollbarBox(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        content(document)
                    }
                }
            }
        }
    }
}
