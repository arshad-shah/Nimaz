package com.arshadshah.nimaz.presentation.screens.settings

import androidx.compose.foundation.background
import com.arshadshah.nimaz.presentation.theme.AdaptiveSpacing
import com.arshadshah.nimaz.presentation.theme.nimazContentWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.atoms.NimazSectionHeader
import com.arshadshah.nimaz.presentation.components.molecules.NimazBanner
import com.arshadshah.nimaz.presentation.components.molecules.NimazBannerDensity
import com.arshadshah.nimaz.presentation.components.molecules.NimazBannerVariant
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuDefaults
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuDivider
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuGroup
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuItem
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox
import com.arshadshah.nimaz.presentation.components.organisms.NimazBackTopAppBar
import com.arshadshah.nimaz.presentation.theme.NimazLayout
import com.arshadshah.nimaz.presentation.viewmodel.settings.AppLanguage
import com.arshadshah.nimaz.presentation.viewmodel.settings.SettingsEvent
import com.arshadshah.nimaz.presentation.viewmodel.settings.SettingsViewModel

/**
 * @param onLanguageApplied called once the chosen language is stored and applied. The host shows
 *   it: [showAppliedLanguage] recreates the Activity below API 33 and does nothing from 33, where
 *   the system recreates it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguageScreen(
    onNavigateBack: () -> Unit,
    onLanguageApplied: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val generalState by viewModel.generalState.collectAsStateWithLifecycle()

    // The language has been stored and applied: let the host show it. The restart flag used to
    // be observed only by the Settings list — a different ViewModel instance, not composed while
    // this screen is up — so on Android 10–12 nothing changed until the app was closed (S10).
    val languageApplied by viewModel.shouldRestart.collectAsStateWithLifecycle()
    LaunchedEffect(languageApplied) {
        if (languageApplied) onLanguageApplied()
    }

    NimazScreenScaffold(
        topBar = {
            NimazBackTopAppBar(
                title = stringResource(R.string.language_title),
                onBackClick = onNavigateBack
            )
        }
    ) { paddingValues ->
        val listState = rememberLazyListState()
        NimazScrollbarBox(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().nimazContentWidth(AdaptiveSpacing.maxContentWidth()),
                contentPadding = PaddingValues(horizontal = NimazLayout.ScreenGutter, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item { NimazSectionHeader(title = stringResource(R.string.app_language_section)) }

                // One radio group on the design system's rows (S14): the same margins and type
                // as every other settings list, and TalkBack hears "Türkçe, selected, 2 of 6".
                item {
                    val languages = AppLanguage.entries
                    NimazMenuGroup(
                        modifier = Modifier.semantics {
                            collectionInfo = CollectionInfo(rowCount = languages.size, columnCount = 1)
                        }
                    ) {
                        Column(modifier = Modifier.selectableGroup()) {
                            languages.forEachIndexed { index, language ->
                                NimazMenuItem(
                                    // The native name first: it is what someone who does not
                                    // read the current language will recognise.
                                    title = language.nativeName,
                                    subtitle = language.displayName,
                                    onClick = { viewModel.onEvent(SettingsEvent.SetLanguage(language)) },
                                    selected = generalState.language == language,
                                    selectionRole = Role.RadioButton,
                                    trailingIcon = null,
                                    leadingContent = { LanguageCode(language.flag) },
                                    modifier = Modifier.semantics {
                                        collectionItemInfo = CollectionItemInfo(
                                            rowIndex = index,
                                            rowSpan = 1,
                                            columnIndex = 0,
                                            columnSpan = 1,
                                        )
                                    },
                                )
                                if (index < languages.lastIndex) NimazMenuDivider()
                            }
                        }
                    }
                }

                item {
                    NimazBanner(
                        title = stringResource(R.string.language_change_info),
                        variant = NimazBannerVariant.INFO,
                        icon = Icons.Default.Info,
                        density = NimazBannerDensity.INLINE,
                        maxTitleLines = 4,
                    )
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}

/** The two-letter code in the row's 40dp well, where an icon would sit. */
@Composable
private fun LanguageCode(code: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(NimazMenuDefaults.IconWellSize / 3))
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = code,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            // The code repeats the row's names; reading it aloud would only add noise.
            modifier = Modifier.semantics { hideFromAccessibility() },
        )
    }
}
