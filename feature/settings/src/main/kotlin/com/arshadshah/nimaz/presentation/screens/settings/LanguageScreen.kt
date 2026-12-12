package com.arshadshah.nimaz.presentation.screens.settings

import androidx.compose.foundation.background
import com.arshadshah.nimaz.presentation.theme.AdaptiveSpacing
import com.arshadshah.nimaz.presentation.theme.nimazContentWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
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
import com.arshadshah.nimaz.presentation.components.molecules.NimazChoiceCard
import com.arshadshah.nimaz.presentation.components.molecules.NimazChoiceDefaults
import com.arshadshah.nimaz.presentation.components.molecules.NimazChoiceList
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
    //
    // A one-shot: consumed *before* the host recreates the Activity. The ViewModel outlives
    // `recreate()`, so a flag still raised when the new Activity composes this screen again made
    // it recreate again, endlessly, on Android 10–12 (#694).
    val languageApplied by viewModel.languageApplied.collectAsStateWithLifecycle()
    LaunchedEffect(languageApplied) {
        if (languageApplied) {
            viewModel.onEvent(SettingsEvent.LanguageAppliedHandled)
            onLanguageApplied()
        }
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

                // One stack of choice cards (S14): TalkBack hears "Türkçe, selected, 2 of 6", and
                // a tablet lays them two to a row.
                item {
                    NimazChoiceList(items = AppLanguage.entries, adaptiveColumns = true) { language ->
                        NimazChoiceCard(
                            // The native name first: it is what someone who does not read the
                            // current language will recognise.
                            title = language.nativeName,
                            subtitle = language.displayName,
                            selected = generalState.language == language,
                            onClick = { viewModel.onEvent(SettingsEvent.SetLanguage(language)) },
                            leading = { LanguageCode(language.badge) },
                        )
                    }
                }

                item {
                    NimazBanner(
                        title = stringResource(R.string.language_change_info),
                        variant = NimazBannerVariant.INFO,
                        icon = Icons.Default.Info,
                        density = NimazBannerDensity.INLINE,
                    )
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}

/** The two-letter code in the card's 40dp leading square, where an icon would sit. */
@Composable
private fun LanguageCode(code: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(NimazChoiceDefaults.LeadingCorner))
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
