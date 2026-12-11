package com.arshadshah.nimaz.presentation.screens.settings

import androidx.compose.foundation.background
import com.arshadshah.nimaz.presentation.theme.AdaptiveSpacing
import com.arshadshah.nimaz.presentation.theme.nimazContentWidth
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import androidx.compose.material.icons.filled.Block
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.core.navigation.ScreenTags
import com.arshadshah.nimaz.presentation.components.atoms.NimazPatternBackground
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.atoms.NimazSectionHeader
import com.arshadshah.nimaz.presentation.components.molecules.NimazChoiceCard
import com.arshadshah.nimaz.presentation.components.molecules.NimazChoiceList
import com.arshadshah.nimaz.presentation.components.molecules.NimazChoiceTile
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuDivider
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuGroup
import com.arshadshah.nimaz.presentation.components.molecules.NimazNumberStepper
import com.arshadshah.nimaz.presentation.components.molecules.NimazSettingsItem
import com.arshadshah.nimaz.presentation.components.organisms.NimazBackTopAppBar
import com.arshadshah.nimaz.presentation.theme.NimazPatternStyle
import com.arshadshah.nimaz.presentation.viewmodel.settings.AppTheme
import com.arshadshah.nimaz.presentation.viewmodel.settings.SettingsEvent
import com.arshadshah.nimaz.presentation.viewmodel.settings.SettingsViewModel
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox
import androidx.compose.foundation.lazy.rememberLazyListState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceSettingsScreen(
    onNavigateBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val generalState by viewModel.generalState.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    NimazScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            NimazBackTopAppBar(
                title = stringResource(R.string.appearance),
                onBackClick = onNavigateBack,
                scrollBehavior = scrollBehavior
            )
        }
    ) { paddingValues ->
        val scrollbarState = rememberLazyListState()
        NimazScrollbarBox(
            state = scrollbarState,
            // The number fields open a keyboard and the window does not pan for it
            // (MainActivity is adjustResize), so the list makes room itself.
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .consumeWindowInsets(paddingValues)
                .imePadding(),
        ) {
            LazyColumn(
                state = scrollbarState,
                modifier = Modifier.fillMaxSize().nimazContentWidth(AdaptiveSpacing.maxContentWidth()).testTag(ScreenTags.AppearanceList).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item { Spacer(modifier = Modifier.height(4.dp)) }

                // Theme Section
                item {
                    NimazSectionHeader(title = stringResource(R.string.appearance_theme))
                }
                item {
                    ThemeSelectionCard(
                        selectedTheme = generalState.theme,
                        onThemeSelected = { viewModel.onEvent(SettingsEvent.SetTheme(it)) }
                    )
                }

                // Background Pattern Section
                item {
                    NimazSectionHeader(title = stringResource(R.string.appearance_pattern))
                }
                item {
                    PatternStyleCard(
                        selected = generalState.patternStyle,
                        onSelect = { viewModel.onEvent(SettingsEvent.SetPatternStyle(it)) }
                    )
                }

                // Display Section
                item {
                    NimazSectionHeader(title = stringResource(R.string.appearance_display))
                }
                item {
                    DisplaySettingsCard(
                        hapticFeedback = generalState.hapticFeedback,
                        use24HourFormat = generalState.use24HourFormat,
                        animationsEnabled = generalState.animationsEnabled,
                        onHapticFeedbackToggle = {
                            viewModel.onEvent(SettingsEvent.SetHapticFeedback(!generalState.hapticFeedback))
                        },
                        on24HourToggle = {
                            viewModel.onEvent(SettingsEvent.Set24HourFormat(!generalState.use24HourFormat))
                        },
                        onAnimationsToggle = {
                            viewModel.onEvent(SettingsEvent.SetAnimationsEnabled(!generalState.animationsEnabled))
                        }
                    )
                }

                // Home Screen Section
                item {
                    NimazSectionHeader(title = stringResource(R.string.appearance_home_screen))
                }
                item {
                    HomeScreenSettingsCard(
                        useHijriPrimary = generalState.useHijriPrimary,
                        onHijriPrimaryToggle = {
                            viewModel.onEvent(SettingsEvent.SetHijriPrimary(!generalState.useHijriPrimary))
                        },
                        hijriDayOffset = generalState.hijriDayOffset,
                        onHijriDayOffsetChange = {
                            viewModel.onEvent(SettingsEvent.SetHijriDayOffset(it))
                        }
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

// --- Theme Selection ---

/**
 * The theme picker: three stacked choice cards, one per stored [AppTheme] — **Follow device**,
 * **Light** and **Dark**. One card per value keeps the control and the setting one-to-one, so
 * following the device chooses that card and neither theme card.
 *
 * It used to be two sky previews with a "Follow device" switch under them, which expressed three
 * states through two controls and marked the chosen sky in gold — a seventh way of showing a
 * choice. The app's own background is the live preview.
 */
@Composable
private fun ThemeSelectionCard(
    selectedTheme: AppTheme,
    onThemeSelected: (AppTheme) -> Unit,
) {
    NimazChoiceList(items = listOf(AppTheme.SYSTEM, AppTheme.LIGHT, AppTheme.DARK)) { theme ->
        NimazChoiceCard(
            title = stringResource(
                when (theme) {
                    AppTheme.SYSTEM -> R.string.theme_follow_device
                    AppTheme.LIGHT -> R.string.theme_light
                    AppTheme.DARK -> R.string.theme_dark
                }
            ),
            subtitle = if (theme == AppTheme.SYSTEM) {
                stringResource(R.string.theme_follow_device_subtitle)
            } else {
                null
            },
            icon = when (theme) {
                AppTheme.SYSTEM -> Icons.Filled.PhoneAndroid
                AppTheme.LIGHT -> Icons.Filled.WbSunny
                AppTheme.DARK -> Icons.Filled.NightlightRound
            },
            selected = selectedTheme == theme,
            onClick = { onThemeSelected(theme) },
        )
    }
}

// --- Display Settings ---

@Composable
private fun DisplaySettingsCard(
    hapticFeedback: Boolean,
    use24HourFormat: Boolean,
    animationsEnabled: Boolean,
    onHapticFeedbackToggle: () -> Unit,
    on24HourToggle: () -> Unit,
    onAnimationsToggle: () -> Unit
) {
    NimazMenuGroup {
        NimazSettingsItem(
            title = stringResource(R.string.appearance_animations),
            subtitle = stringResource(R.string.appearance_animations_subtitle),
            checked = animationsEnabled,
            onCheckedChange = { onAnimationsToggle() }
        )
        NimazMenuDivider(inset = false)
        NimazSettingsItem(
            title = stringResource(R.string.appearance_haptic),
            subtitle = stringResource(R.string.appearance_haptic_subtitle),
            checked = hapticFeedback,
            onCheckedChange = { onHapticFeedbackToggle() }
        )
        NimazMenuDivider(inset = false)
        NimazSettingsItem(
            title = stringResource(R.string.appearance_24hour),
            subtitle = stringResource(R.string.appearance_24hour_subtitle),
            checked = use24HourFormat,
            onCheckedChange = { on24HourToggle() }
        )
    }
}

// --- Background Pattern ---

/** The user-facing label for each ornament style. */
private fun NimazPatternStyle.labelRes(): Int = when (this) {
    NimazPatternStyle.NONE -> R.string.pattern_none
    NimazPatternStyle.CORNER_MEDALLION -> R.string.pattern_medallion
    NimazPatternStyle.LATTICE -> R.string.pattern_lattice
    NimazPatternStyle.STAR_FIELD -> R.string.pattern_star_field
    NimazPatternStyle.ATELIER -> R.string.pattern_atelier
}

/**
 * The ornament picker: a horizontally-scrolling row of live swatches. "None" is the
 * first swatch, so this row is also the on/off control — there is no separate
 * toggle. Selecting a swatch updates the app-wide background immediately, and the
 * Appearance screen itself (shown through the transparent scaffold) is the live
 * preview.
 *
 * Swatches render the real geometry via [NimazPatternBackground] with a raised
 * [alphaScale] so the styles are distinguishable at thumbnail size; the applied
 * ornament stays subtle.
 */
@Composable
private fun PatternStyleCard(
    selected: NimazPatternStyle,
    onSelect: (NimazPatternStyle) -> Unit,
) {
    NimazMenuGroup {
        Column(modifier = Modifier.padding(vertical = 14.dp)) {
            Text(
                text = stringResource(R.string.appearance_pattern_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            LazyRow(
                modifier = Modifier.selectableGroup(),
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(NimazPatternStyle.entries, key = { it.name }) { style ->
                    PatternSwatch(
                        style = style,
                        label = stringResource(style.labelRes()),
                        selected = style == selected,
                        onClick = { onSelect(style) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PatternSwatch(
    style: NimazPatternStyle,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    NimazChoiceTile(
        label = label,
        selected = selected,
        onClick = onClick,
        modifier = Modifier.width(96.dp),
        pictureModifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f),
        pictureShape = RoundedCornerShape(12.dp),
    ) {
        NimazPatternBackground(
            modifier = Modifier.fillMaxSize(),
            style = style,
            enabled = style != NimazPatternStyle.NONE,
            surface = MaterialTheme.colorScheme.surface,
            alphaScale = 6f,
        ) {
            if (style == NimazPatternStyle.NONE) {
                // An empty swatch reads as broken; a "none" icon says "no ornament" — a Material
                // icon rather than a dash glyph (U13). The label under the swatch names it.
                NimazIcon(
                    imageVector = Icons.Default.Block,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// --- Home Screen Settings ---

@Composable
private fun HomeScreenSettingsCard(
    useHijriPrimary: Boolean,
    onHijriPrimaryToggle: () -> Unit,
    hijriDayOffset: Int,
    onHijriDayOffsetChange: (Int) -> Unit
) {
    NimazMenuGroup {
        NimazSettingsItem(
            title = stringResource(R.string.appearance_show_islamic_date),
            subtitle = stringResource(R.string.appearance_show_islamic_date_subtitle),
            checked = useHijriPrimary,
            onCheckedChange = { onHijriPrimaryToggle() }
        )
        NimazMenuDivider(inset = false)
        NimazNumberStepper(
            label = stringResource(R.string.hijri_day_offset_label),
            value = hijriDayOffset,
            onValueChange = onHijriDayOffsetChange,
            minValue = -2,
            maxValue = 2,
        )
    }
}
