package com.arshadshah.nimaz.presentation.screens.quran

import androidx.compose.foundation.layout.Arrangement
import com.arshadshah.nimaz.presentation.theme.AdaptiveSpacing
import com.arshadshah.nimaz.presentation.theme.nimazContentWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.QuranReciter
import com.arshadshah.nimaz.domain.model.RecitationStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.molecules.NimazChoiceList
import com.arshadshah.nimaz.presentation.components.molecules.VoiceOptionCard
import com.arshadshah.nimaz.presentation.components.organisms.NimazBackTopAppBar
import com.arshadshah.nimaz.presentation.components.organisms.NimazSearchBar
import com.arshadshah.nimaz.presentation.viewmodel.settings.SettingsEvent
import com.arshadshah.nimaz.presentation.viewmodel.settings.SettingsViewModel
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox
import androidx.compose.foundation.lazy.rememberLazyListState

/** Localised label for a reciter's [RecitationStyle]. */
@Composable
internal fun recitationStyleLabel(style: RecitationStyle): String = stringResource(
    when (style) {
        RecitationStyle.MURATTAL -> R.string.recitation_style_murattal
        RecitationStyle.MUJAWWAD -> R.string.recitation_style_mujawwad
    }
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectReciterScreen(
    onNavigateBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val quranState by viewModel.quranState.collectAsStateWithLifecycle()
    // Resolves aliases from older builds too, so a stored "alafasy" still highlights Mishary.
    val currentReciter = QuranReciter.fromId(quranState.selectedReciterId)
    var searchQuery by remember { mutableStateOf("") }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    // Preview state comes from `SettingsViewModel` as one value.
    //
    // It used to come from two: a `remember`ed id here, and `audioState` off a second
    // `hiltViewModel<QuranViewModel>()`. That second ViewModel was a *fresh* instance — this
    // destination has its own `NavBackStackEntry` — so its reader state was empty, the playlist it
    // built was empty, and `playFromAyah` returned without playing. The button has never made a
    // sound. See `SettingsEvent.PreviewReciter`.
    val preview by viewModel.reciterPreview.collectAsStateWithLifecycle()

    val filteredReciters = remember(searchQuery) { QuranReciter.search(searchQuery) }

    NimazScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            NimazBackTopAppBar(
                title = stringResource(R.string.select_reciter_title),
                onBackClick = onNavigateBack,
                scrollBehavior = scrollBehavior
            )
        }
    ) { paddingValues ->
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
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    NimazSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        onClear = { searchQuery = "" },
                        placeholder = stringResource(R.string.select_reciter_search_hint)
                    )
                }

                // One selection, shown once: the chosen reciter's own card in the list is
                // the chosen choice card. A separate "currently selected" hero above the list
                // repeated it, so the screen showed two selected states for one choice.
                // Popular Reciters Section
                item {
                    Text(
                        text = stringResource(R.string.select_reciter_popular),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                    )
                }

                // One stack of choice cards, two to a row on a tablet.
                item(key = "reciters") {
                    NimazChoiceList(items = filteredReciters, adaptiveColumns = true) { reciter ->
                        val isSelected = reciter == currentReciter
                        val isThisPreviewing = preview.reciterId == reciter.id

                        VoiceOptionCard(
                            name = reciter.displayName,
                            primaryTag = recitationStyleLabel(reciter.style),
                            secondaryTag = reciter.country,
                            isSelected = isSelected,
                            isPlaying = isThisPreviewing && preview.isPlaying,
                            isDownloading = isThisPreviewing && preview.isDownloading,
                            // Reciter audio streams — no separate download step to gate.
                            isDownloaded = true,
                            previewContentDescription = stringResource(R.string.cd_preview),
                            onClick = {
                                viewModel.onEvent(SettingsEvent.SetReciter(reciter.id))
                            },
                            onPreviewClick = {
                                if (isThisPreviewing && preview.isPlaying) {
                                    viewModel.onEvent(SettingsEvent.StopReciterPreview)
                                } else {
                                    viewModel.onEvent(SettingsEvent.PreviewReciter(reciter.id))
                                }
                            }
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}
