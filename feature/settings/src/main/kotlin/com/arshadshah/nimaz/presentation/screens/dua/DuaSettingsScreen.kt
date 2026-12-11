package com.arshadshah.nimaz.presentation.screens.dua

import androidx.compose.foundation.layout.Arrangement
import com.arshadshah.nimaz.presentation.theme.AdaptiveSpacing
import com.arshadshah.nimaz.presentation.theme.nimazContentWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.components.atoms.DuaArabicText
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.atoms.NimazSectionHeader
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuDivider
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuGroup
import com.arshadshah.nimaz.presentation.components.molecules.NimazSettingsItem
import com.arshadshah.nimaz.presentation.components.organisms.NimazBackTopAppBar
import com.arshadshah.nimaz.presentation.foundation.reader.readerTypographySettings
import com.arshadshah.nimaz.presentation.theme.QuranArabicFont
import com.arshadshah.nimaz.presentation.viewmodel.settings.SettingsEvent
import com.arshadshah.nimaz.presentation.viewmodel.settings.SettingsViewModel
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox
import androidx.compose.foundation.lazy.rememberLazyListState

/**
 * Reading preferences for the Dua reader. Deliberately mirrors
 * [com.arshadshah.nimaz.presentation.screens.settings.QuranSettingsScreen] so the
 * two readers feel consistent, but persists an independent set of dua prefs. The
 * Arabic font picker is driven by the shared [QuranArabicFont] enum.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuaSettingsScreen(
    onNavigateBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val duaState by viewModel.duaState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val selectedFont = QuranArabicFont.fromId(duaState.selectedArabicFontId)

    NimazScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            NimazBackTopAppBar(
                title = stringResource(R.string.dua_settings),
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
                modifier = Modifier.fillMaxSize().nimazContentWidth(AdaptiveSpacing.maxContentWidth()).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item { Spacer(modifier = Modifier.height(4.dp)) }

                // Live preview
                item {
                    DuaPreviewCard(
                        arabicFontSize = duaState.arabicFontSize,
                        arabicFontFamily = selectedFont.fontFamily,
                        translationFontSize = duaState.translationFontSize,
                        showArabic = duaState.showArabic,
                        showTransliteration = duaState.showTransliteration,
                        showTranslation = duaState.showTranslation
                    )
                }

                readerTypographySettings(
                    arabicFontSize = duaState.arabicFontSize,
                    onArabicFontSize = { viewModel.onEvent(SettingsEvent.SetDuaArabicFontSize(it)) },
                    selectedFont = selectedFont,
                    onArabicFont = { viewModel.onEvent(SettingsEvent.SetDuaArabicFont(it)) },
                    translationFontSize = duaState.translationFontSize,
                    onTranslationFontSize = {
                        viewModel.onEvent(
                            SettingsEvent.SetDuaTranslationFontSize(
                                it
                            )
                        )
                    },
                )

                // Display options
                item { NimazSectionHeader(title = stringResource(R.string.display_options)) }
                item {
                    NimazMenuGroup {
                        NimazSettingsItem(
                            title = stringResource(R.string.show_arabic),
                            subtitle = stringResource(R.string.show_arabic_subtitle),
                            checked = duaState.showArabic,
                            onCheckedChange = { viewModel.onEvent(SettingsEvent.SetDuaShowArabic(!duaState.showArabic)) }
                        )
                        NimazMenuDivider(inset = false)
                        NimazSettingsItem(
                            title = stringResource(R.string.show_transliteration),
                            subtitle = stringResource(R.string.show_transliteration_subtitle),
                            checked = duaState.showTransliteration,
                            onCheckedChange = {
                                viewModel.onEvent(
                                    SettingsEvent.SetDuaShowTransliteration(
                                        !duaState.showTransliteration
                                    )
                                )
                            }
                        )
                        NimazMenuDivider(inset = false)
                        NimazSettingsItem(
                            title = stringResource(R.string.show_translation),
                            subtitle = stringResource(R.string.show_translation_subtitle),
                            checked = duaState.showTranslation,
                            onCheckedChange = { viewModel.onEvent(SettingsEvent.SetDuaShowTranslation(!duaState.showTranslation)) }
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun DuaPreviewCard(
    arabicFontSize: Float,
    arabicFontFamily: FontFamily,
    translationFontSize: Float,
    showArabic: Boolean,
    showTransliteration: Boolean,
    showTranslation: Boolean
) {
    NimazMenuGroup {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = stringResource(R.string.quran_settings_preview),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 1.sp,
                fontWeight = FontWeight.Medium
            )

            if (showArabic) {
                Spacer(modifier = Modifier.height(15.dp))
                DuaArabicText(
                    text = stringResource(R.string.dua_settings_preview_arabic),
                    customFontSize = arabicFontSize,
                    fontFamily = arabicFontFamily,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (showTransliteration) {
                Spacer(modifier = Modifier.height(12.dp))
                NimazCard(
                    style = NimazCardStyle.OUTLINED,
                    shape = RoundedCornerShape(10.dp),
                    tone = NimazTone.SUCCESS,
                    elevation = 0.dp
                ) {
                    Text(
                        text = stringResource(R.string.dua_settings_preview_transliteration),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = translationFontSize.sp,
                            lineHeight = (translationFontSize * 1.5f).sp
                        ),
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (showTranslation) {
                Spacer(modifier = Modifier.height(10.dp))
                NimazCard(
                    style = NimazCardStyle.OUTLINED,
                    shape = RoundedCornerShape(10.dp),
                    tone = NimazTone.NEUTRAL,
                    elevation = 0.dp
                ) {
                    Text(
                        text = stringResource(R.string.dua_settings_preview_translation),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = translationFontSize.sp,
                            lineHeight = (translationFontSize * 1.5f).sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}
