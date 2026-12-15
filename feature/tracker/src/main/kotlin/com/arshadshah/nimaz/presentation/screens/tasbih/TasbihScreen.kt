package com.arshadshah.nimaz.presentation.screens.tasbih

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.navigation.ScreenTags
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.components.atoms.ArabicText
import com.arshadshah.nimaz.presentation.components.atoms.ArabicTextSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazActionPill
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardDefaults
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcons
import com.arshadshah.nimaz.presentation.components.atoms.NimazPillActionButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazPillActionStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.molecules.NimazDropdownChoiceList
import com.arshadshah.nimaz.presentation.components.molecules.NimazDropdownChoiceRow
import com.arshadshah.nimaz.presentation.components.molecules.NimazDropdownMenu
import com.arshadshah.nimaz.presentation.components.molecules.tasbih.BeadDesignPickerSheet
import com.arshadshah.nimaz.presentation.components.molecules.tasbih.TasbihTargetSheet
import com.arshadshah.nimaz.presentation.components.organisms.NimazTopAppBar
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihCounterStyle
import com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihCounterUiState
import com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihEvent
import com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihViewModel
import kotlinx.coroutines.launch

/** Test tags for the parts of the Tasbih frame that have no text of their own to find them by. */
internal object TasbihTags {
    const val Stage = "tasbih_stage"
    const val DhikrHeader = "tasbih_dhikr_header"
    const val CountChip = "tasbih_count_chip"
    const val Controls = "tasbih_controls"
    const val ModeMenu = "tasbih_mode_menu"
}

/** On a tablet the frame stays a phone-like column in the middle rather than a stretched one. */
private val TasbihMaxWidth = 640.dp

/** The pill (48dp buttons + padding) and the space under it, which the snackbar sits above. */
private val SnackbarClearance = 76.dp

/**
 * The tasbih counter. One frame for both modes, top to bottom:
 *
 * - the top bar — the glass-pill [NimazTopAppBar], with bead colours (beads only) and History;
 * - the Beads/Classic switch, at the top of the content;
 * - the **dhikr header** — its Arabic and name over a down-chevron. One "Change dhikr" control
 *   that opens the dhikr list as a sheet over the counter ([ChooseDhikrSheet]);
 * - the **count chip** ("26 / 33") — a button that opens [TasbihTargetSheet]: Target, Today,
 *   Rounds and the target stepper;
 * - the **stage** — the bead string edge to edge, or the classic ring — which counts;
 * - the **pill** — Reset, Sound and Vibration, and nothing else.
 *
 * The bottom peek sheet this replaced is gone: what it showed is the chip's sheet now, and its
 * Change Dhikr button is the header.
 */
@Composable
fun TasbihScreen(
    onNavigateToHistory: () -> Unit,
    onNavigateToAddPreset: () -> Unit = {},
    onEditPreset: (Long) -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    viewModel: TasbihViewModel = hiltViewModel(),
    /** A preset to start counting, from `Route.TasbihCounter(presetId)`; null keeps the current one. */
    openPresetId: Long? = null,
) {
    LaunchedEffect(openPresetId) {
        openPresetId?.let { viewModel.onEvent(TasbihEvent.OpenPreset(it)) }
    }
    val counterState by viewModel.counterState.collectAsStateWithLifecycle()
    val statsState by viewModel.statsState.collectAsStateWithLifecycle()
    val presetsState by viewModel.presetsState.collectAsStateWithLifecycle()

    var showDesignSheet by remember { mutableStateOf(false) }
    var showDhikrSheet by remember { mutableStateOf(false) }
    var showTargetSheet by remember { mutableStateOf(false) }

    val beadsMode = counterState.counterStyle == TasbihCounterStyle.BEADS
    val liveTotalToday = statsState.baseTotalToday +
            (counterState.count + counterState.laps * counterState.targetCount)

    if (showDesignSheet) {
        BeadDesignPickerSheet(
            selectedKey = counterState.beadDesignKey,
            onSelect = { viewModel.onEvent(TasbihEvent.SetBeadDesign(it)) },
            leftHanded = counterState.leftHanded,
            onToggleHanded = { viewModel.onEvent(TasbihEvent.SetLeftHanded(it)) },
            onDismiss = { showDesignSheet = false }
        )
    }
    if (showDhikrSheet) {
        ChooseDhikrSheet(
            presetsState = presetsState,
            selectedPresetId = counterState.selectedPreset?.id,
            onSelectPreset = { preset ->
                viewModel.onEvent(TasbihEvent.SelectPreset(preset))
                showDhikrSheet = false
            },
            onSelectFreeCount = {
                viewModel.onEvent(TasbihEvent.ClearPreset)
                showDhikrSheet = false
            },
            onToggleFavorite = { viewModel.onEvent(TasbihEvent.ToggleFavorite(it)) },
            onDeletePreset = { viewModel.onEvent(TasbihEvent.DeleteCustomPreset(it)) },
            onEditPreset = { id ->
                showDhikrSheet = false
                onEditPreset(id)
            },
            onNewTasbih = {
                showDhikrSheet = false
                onNavigateToAddPreset()
            },
            onDismiss = { showDhikrSheet = false },
        )
    }
    if (showTargetSheet) {
        TasbihTargetSheet(
            preset = counterState.selectedPreset,
            targetCount = counterState.targetCount,
            totalToday = liveTotalToday,
            laps = counterState.laps,
            onTargetChange = { viewModel.onEvent(TasbihEvent.SetTargetCount(it)) },
            onDismiss = { showTargetSheet = false }
        )
    }

    // Reset clears the count at once, so it offers the way back (P14).
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val countResetMessage = stringResource(R.string.tasbih_count_reset)
    val undoLabel = stringResource(R.string.undo)
    val onReset: () -> Unit = {
        viewModel.onEvent(TasbihEvent.Reset)
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = countResetMessage,
                actionLabel = undoLabel,
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.onEvent(TasbihEvent.UndoReset)
            }
        }
    }

    // A session that could not be started is said out loud: the counter stays at 0, and without
    // this the user is left tapping a counter that silently ignores them.
    val writeError = counterState.writeError
    val writeErrorMessage = writeError?.let { stringResource(it.message) }
    LaunchedEffect(writeError) {
        if (writeErrorMessage != null) {
            snackbarHostState.showSnackbar(writeErrorMessage)
            viewModel.onEvent(TasbihEvent.DismissWriteError)
        }
    }

    NimazScreenScaffold(
        contentWindowInsets = WindowInsets(0),
        // The glass-pill bar every tab uses (#783); it pads for the status bar itself.
        topBar = {
            TasbihTopBar(
                beadsMode = beadsMode,
                onSelectStyle = { style -> viewModel.onEvent(TasbihEvent.SetCounterStyle(style)) },
                onOpenDesign = { showDesignSheet = true },
                onNavigateToHistory = onNavigateToHistory,
            )
        },
        // Above the pill, not over it: the Undo snackbar stays up for a while, and covering Reset,
        // Sound and Vibration for that long would take them away right after a reset.
        snackbarHost = {
            SnackbarHost(snackbarHostState, Modifier.padding(bottom = SnackbarClearance))
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = TasbihMaxWidth)
                    .fillMaxWidth()
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(8.dp))

                DhikrHeader(
                    arabic = counterState.selectedPreset?.arabicText,
                    name = counterState.selectedPreset?.name
                        ?: stringResource(R.string.free_count_label),
                    onClick = { showDhikrSheet = true },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )

                Spacer(Modifier.height(4.dp))

                TasbihCountChip(
                    count = counterState.count,
                    target = counterState.targetCount,
                    laps = counterState.laps,
                    autoLap = counterState.autoLap,
                    // The classic ring already announces its count; in beads mode the chip is
                    // the only number on screen, so it carries the live region (U27).
                    announce = beadsMode,
                    onClick = { showTargetSheet = true },
                )

                TasbihStage(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    beadsMode = beadsMode,
                    counterState = counterState,
                    onIncrement = { viewModel.onEvent(TasbihEvent.Increment) }
                )

                TasbihControls(
                    soundEnabled = counterState.soundEnabled,
                    vibrationEnabled = counterState.vibrationEnabled,
                    onReset = onReset,
                    onToggleSound = { viewModel.onEvent(TasbihEvent.ToggleSound(!counterState.soundEnabled)) },
                    onToggleVibration = { viewModel.onEvent(TasbihEvent.ToggleVibration(!counterState.vibrationEnabled)) }
                )

                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

/**
 * The tab's header: the same glass-pill [NimazTopAppBar] as Quran and More (#783). Its actions are
 * the counter style, as a dropdown like the Quran reader's reading mode — the icon shows the style
 * you are in — then the bead colours (beads only) and History. Reset, Sound and Vibration stay in
 * the pill at the bottom, within reach of the thumb that counts.
 */
// NimazTopAppBar takes Material3's experimental TopAppBarScrollBehavior.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TasbihTopBar(
    beadsMode: Boolean,
    onSelectStyle: (TasbihCounterStyle) -> Unit,
    onOpenDesign: () -> Unit,
    onNavigateToHistory: () -> Unit,
) {
    var styleMenuExpanded by remember { mutableStateOf(false) }
    NimazTopAppBar(
        title = stringResource(R.string.nav_tab_tasbih),
        actions = {
            NimazIconButton(
                icon = (if (beadsMode) TasbihCounterStyle.BEADS else TasbihCounterStyle.CLASSIC).icon,
                onClick = { styleMenuExpanded = true },
                contentDescription = stringResource(R.string.tasbih_counter_style),
                modifier = Modifier.testTag(TasbihTags.ModeMenu),
            )
            NimazDropdownMenu(
                expanded = styleMenuExpanded,
                onDismissRequest = { styleMenuExpanded = false },
            ) {
                NimazDropdownChoiceList(
                    items = listOf(TasbihCounterStyle.BEADS, TasbihCounterStyle.CLASSIC),
                ) { style ->
                    NimazDropdownChoiceRow(
                        text = stringResource(style.label),
                        leadingIcon = style.icon,
                        selected = (style == TasbihCounterStyle.BEADS) == beadsMode,
                        onClick = {
                            onSelectStyle(style)
                            styleMenuExpanded = false
                        },
                    )
                }
            }
            if (beadsMode) {
                NimazIconButton(
                    icon = Icons.Default.Palette,
                    onClick = onOpenDesign,
                    contentDescription = stringResource(R.string.tasbih_bead_design),
                )
            }
            NimazIconButton(
                icon = Icons.Default.History,
                onClick = onNavigateToHistory,
                contentDescription = stringResource(R.string.history),
            )
        },
    )
}

/** Scattered beads for the strand, a counter's digits for the classic count. */
private val TasbihCounterStyle.icon: ImageVector
    get() = when (this) {
        TasbihCounterStyle.BEADS -> Icons.Default.Grain
        TasbihCounterStyle.CLASSIC -> Icons.Default.Pin
    }

private val TasbihCounterStyle.label: Int
    get() = when (this) {
        TasbihCounterStyle.BEADS -> R.string.tasbih_mode_beads
        TasbihCounterStyle.CLASSIC -> R.string.tasbih_mode_classic
    }

/**
 * The dhikr being counted, as one control: its Arabic over its name and a down-chevron. It reads
 * "Change dhikr" to TalkBack and opens the dhikr list as a sheet.
 */
@Composable
private fun DhikrHeader(
    arabic: String?,
    name: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.tasbih_change_dhikr)
    NimazCard(
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(TasbihTags.DhikrHeader)
            .semantics { contentDescription = label },
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = NimazCardDefaults.colors(
            container = Color.Transparent,
            content = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!arabic.isNullOrEmpty()) {
                ArabicText(
                    text = arabic,
                    size = ArabicTextSize.MEDIUM,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = name,
                    modifier = Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                NimazIcon(
                    imageVector = NimazIcons.Expand,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    iconSize = 18.dp,
                )
            }
        }
    }
}

/**
 * "26 / 33" — and a button: it opens the target sheet. Gold until the goal is reached (manual
 * laps only), then the completion colour.
 */
@Composable
private fun TasbihCountChip(
    count: Int,
    target: Int,
    laps: Int,
    autoLap: Boolean,
    announce: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val goalReached = !autoLap && count >= target
    val accent = if (goalReached) NimazColors.TasbihColors.Complete
    else NimazColors.TasbihColors.Milestone
    val label = stringResource(R.string.tasbih_target_and_today)

    NimazCard(
        modifier = modifier
            .testTag(TasbihTags.CountChip)
            .semantics { contentDescription = label },
        style = NimazCardStyle.OUTLINED,
        selected = goalReached,
        onClick = onClick,
        shape = RoundedCornerShape(percent = 50),
        colors = NimazCardDefaults.selectable(
            container = NimazColors.TasbihColors.Milestone.copy(alpha = 0.12f),
            content = NimazColors.TasbihColors.Milestone,
            border = NimazColors.TasbihColors.Milestone.copy(alpha = 0.45f),
            activeContainer = NimazColors.TasbihColors.Complete.copy(alpha = 0.12f),
            activeContent = NimazColors.TasbihColors.Complete,
            activeBorder = NimazColors.TasbihColors.Complete.copy(alpha = 0.45f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "$count / $target",
                modifier = if (announce) {
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                } else Modifier,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            if (laps > 0) {
                Text(
                    text = pluralStringResource(R.plurals.laps_format, laps, laps),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Where counting happens: the bead string across the whole stage, or the classic ring in the
 * middle of it. In beads mode the **whole stage** is the tap target.
 */
@Composable
private fun TasbihStage(
    beadsMode: Boolean,
    counterState: TasbihCounterUiState,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Crossfade(
            targetState = beadsMode,
            animationSpec = tween(400),
            label = "counter_mode"
        ) { beads ->
            if (beads) {
                TasbihBeads(
                    count = counterState.count + counterState.laps * counterState.targetCount,
                    onIncrement = onIncrement,
                    design = BeadDesigns.byKey(counterState.beadDesignKey),
                    leftHanded = counterState.leftHanded,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(TasbihTags.Stage)
                )
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CounterCircle(
                        count = counterState.count,
                        targetCount = counterState.targetCount,
                        laps = counterState.laps,
                        onIncrement = onIncrement
                    )
                }
            }
        }
    }
}

@Composable
private fun CounterCircle(
    count: Int,
    targetCount: Int,
    laps: Int,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.93f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "press_scale"
    )
    val progress = if (targetCount > 0) count.toFloat() / targetCount.toFloat() else 0f
    val animatedProgress by animateFloatAsState(
        progress.coerceIn(0f, 1f),
        tween(300),
        label = "progress"
    )

    val isComplete = count >= targetCount
    val progressColor by animateColorAsState(
        targetValue = if (isComplete) NimazColors.TasbihColors.Complete else MaterialTheme.colorScheme.primary,
        label = "progress_color"
    )
    val borderAlpha by animateFloatAsState(if (isPressed) 0.8f else 0.4f, label = "border_alpha")

    val ringTrackColor = MaterialTheme.colorScheme.surfaceVariant
    val goldColor = NimazColors.TasbihColors.Milestone
    val circleSize = 260.dp

    Box(modifier = modifier.size(circleSize), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val strokeWidth = 6.dp.toPx()
                    val radius = (size.minDimension - strokeWidth) / 2f
                    val topLeft =
                        Offset((size.width - radius * 2) / 2f, (size.height - radius * 2) / 2f)
                    val arcSize = Size(radius * 2, radius * 2)
                    drawArc(
                        ringTrackColor,
                        -90f,
                        360f,
                        false,
                        topLeft,
                        arcSize,
                        style = Stroke(strokeWidth, cap = StrokeCap.Round)
                    )
                    if (animatedProgress > 0f) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                listOf(
                                    progressColor,
                                    goldColor,
                                    progressColor
                                )
                            ),
                            startAngle = -90f,
                            sweepAngle = 360f * animatedProgress,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                }
        )
        Surface(
            modifier = Modifier
                .size(circleSize - 36.dp)
                .scale(scale)
                .testTag(ScreenTags.TasbihCounter)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onIncrement
                ),
            shape = CircleShape,
            color = Color.Transparent,
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = borderAlpha))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        brush = Brush.radialGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.02f)
                            )
                        ),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    // A live region, so TalkBack says each new count (U27): a blind reader had no
                    // feedback per tap. Auto-sized and on one line, so 1000 at large text stays
                    // inside the circle instead of spilling out of it.
                    Text(
                        modifier = Modifier
                            .testTag(ScreenTags.TasbihCount)
                            .padding(horizontal = 20.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                        text = count.toString(),
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        autoSize = TextAutoSize.StepBased(
                            minFontSize = 24.sp,
                            maxFontSize = 72.sp,
                            stepSize = 2.sp,
                        ),
                    )
                    Text(
                        text = if (laps > 0) pluralStringResource(R.plurals.laps_format, laps, laps)
                        else stringResource(R.string.tap_to_count),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (laps > 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }
            }
        }
    }
}

/**
 * Reset, Sound and Vibration — the pill below the stage, and only those three. Reset is
 * destructive (error-coloured, never filled); Sound and Vibration are toggles that fill when on
 * and read "On"/"Off" to TalkBack. History and bead colours live in the top bar.
 */
@Composable
private fun TasbihControls(
    soundEnabled: Boolean,
    vibrationEnabled: Boolean,
    onReset: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleVibration: () -> Unit,
    modifier: Modifier = Modifier
) {
    NimazActionPill(modifier = modifier.testTag(TasbihTags.Controls)) {
        NimazPillActionButton(
            icon = Icons.Default.Refresh,
            contentDescription = stringResource(R.string.reset_action),
            onClick = onReset,
            style = NimazPillActionStyle.DESTRUCTIVE,
        )
        NimazPillActionButton(
            icon = if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
            contentDescription = stringResource(R.string.tasbih_sound),
            onClick = onToggleSound,
            active = soundEnabled,
            activeColor = NimazColors.TasbihColors.Milestone,
            toggle = true,
        )
        NimazPillActionButton(
            icon = if (vibrationEnabled) Icons.Default.Vibration else Icons.Default.PhoneAndroid,
            contentDescription = stringResource(R.string.tasbih_vibration),
            onClick = onToggleVibration,
            active = vibrationEnabled,
            activeColor = NimazColors.TasbihColors.Milestone,
            toggle = true,
        )
    }
}
