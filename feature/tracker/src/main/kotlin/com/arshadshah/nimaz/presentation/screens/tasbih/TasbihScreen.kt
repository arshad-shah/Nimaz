package com.arshadshah.nimaz.presentation.screens.tasbih

import androidx.compose.animation.Crossfade
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.material3.IconButtonDefaults
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButtonSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButtonStyle
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import kotlinx.coroutines.launch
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.core.navigation.ScreenTags
import com.arshadshah.nimaz.presentation.components.atoms.ArabicText
import com.arshadshah.nimaz.presentation.components.atoms.ArabicTextSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardDefaults
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconVariant
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.atoms.NimazSegmentedControl
import com.arshadshah.nimaz.presentation.components.atoms.NimazSegmentedPurpose
import com.arshadshah.nimaz.presentation.components.atoms.NimazSegmentedSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazSegmentedWidth
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.components.atoms.asSegments
import com.arshadshah.nimaz.presentation.components.molecules.tasbih.BeadDesignPickerSheet
import com.arshadshah.nimaz.presentation.components.molecules.tasbih.CurrentTasbihSheet
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.theme.currentWindowSizeClass
import com.arshadshah.nimaz.presentation.theme.isExpandedWidth
import com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihCounterStyle
import com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihCounterUiState
import com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihEvent
import com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihViewModel
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox

@Composable
fun TasbihScreen(
    onNavigateToHistory: () -> Unit,
    onNavigateToChooseDhikr: () -> Unit = {},
    onNavigateToAddPreset: () -> Unit = {},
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

    var showDesignSheet by remember { mutableStateOf(false) }
    var showCurrentSheet by remember { mutableStateOf(false) }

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
    if (showCurrentSheet) {
        CurrentTasbihSheet(
            preset = counterState.selectedPreset,
            targetCount = counterState.targetCount,
            totalToday = liveTotalToday,
            laps = counterState.laps,
            onChangeDhikr = {
                showCurrentSheet = false
                onNavigateToChooseDhikr()
            },
            onTargetChange = { viewModel.onEvent(TasbihEvent.SetTargetCount(it)) },
            onDismiss = { showCurrentSheet = false }
        )
    }

    val expandedWidth = currentWindowSizeClass().isExpandedWidth

    // Shared callbacks/builders so both layouts reuse identical logic.
    val topBar: @Composable (Modifier) -> Unit = { mod ->
        TasbihTopBar(
            modifier = mod,
            beadsMode = beadsMode,
            onSelectStyle = { style -> viewModel.onEvent(TasbihEvent.SetCounterStyle(style)) },
            onOpenDesign = { showDesignSheet = true },
            onNavigateToHistory = onNavigateToHistory
        )
    }
    val capsule: @Composable () -> Unit = {
        TasbihCountCapsule(
            count = counterState.count,
            target = counterState.targetCount,
            laps = counterState.laps,
            autoLap = counterState.autoLap
        )
    }
    val counter: @Composable (Modifier) -> Unit = { mod ->
        TasbihCounterArea(
            modifier = mod,
            beadsMode = beadsMode,
            counterState = counterState,
            onIncrement = { viewModel.onEvent(TasbihEvent.Increment) }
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
    val controls: @Composable () -> Unit = {
        ControlButtons(
            soundEnabled = counterState.soundEnabled,
            vibrationEnabled = counterState.vibrationEnabled,
            onReset = onReset,
            onToggleSound = { viewModel.onEvent(TasbihEvent.ToggleSound(!counterState.soundEnabled)) },
            onToggleVibration = { viewModel.onEvent(TasbihEvent.ToggleVibration(!counterState.vibrationEnabled)) }
        )
    }

    NimazScreenScaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        val rootModifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .statusBarsPadding()
            .background(MaterialTheme.colorScheme.background)

        if (expandedWidth) {
            // Tablet / expanded-width two-pane layout.
            Column(modifier = rootModifier) {
                topBar(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )

                Row(modifier = Modifier.fillMaxSize()) {
                    // LEFT pane (~40%): current-tasbih info + count capsule.
                    val scrollbarScrollState = rememberScrollState()
                    NimazScrollbarBox(
                        state = scrollbarScrollState,
                        modifier = Modifier.weight(0.4f).fillMaxHeight(),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().verticalScroll(scrollbarScrollState)
                                .padding(horizontal = 20.dp, vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            CurrentTasbihInfoCard(
                                arabic = counterState.selectedPreset?.arabicText,
                                name = counterState.selectedPreset?.name
                                    ?: stringResource(R.string.free_count_label),
                                translation = counterState.selectedPreset?.translation,
                                target = counterState.targetCount,
                                onClick = { showCurrentSheet = true }
                            )
                            capsule()
                        }
                    }

                    // RIGHT pane (~60%): the counter + controls.
                    Column(
                        modifier = Modifier
                            .weight(0.6f)
                            .fillMaxHeight()
                            .padding(horizontal = 12.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        counter(
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                        controls()
                        Spacer(Modifier.height(12.dp))
                    }
                }
            }
        } else {
            // Phone / compact single-column layout (unchanged).
            Column(
                modifier = rootModifier,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                topBar(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )

                Spacer(Modifier.height(4.dp))

                capsule()

                counter(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )

                controls()

                Spacer(Modifier.height(12.dp))

                // Current-tasbih peek card → opens the detail sheet
                CurrentTasbihPeek(
                    arabic = counterState.selectedPreset?.arabicText,
                    name = counterState.selectedPreset?.name
                        ?: stringResource(R.string.free_count_label),
                    translation = counterState.selectedPreset?.translation,
                    target = counterState.targetCount,
                    onClick = { showCurrentSheet = true }
                )
            }
        }
    }
}

@Composable
private fun TasbihTopBar(
    beadsMode: Boolean,
    onSelectStyle: (TasbihCounterStyle) -> Unit,
    onOpenDesign: () -> Unit,
    onNavigateToHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        NimazSegmentedControl(
            options = listOf(
                stringResource(R.string.tasbih_mode_beads),
                stringResource(R.string.tasbih_mode_classic)
            ).asSegments(),
            selectedIndex = if (beadsMode) 0 else 1,
            onSelect = { index ->
                onSelectStyle(
                    if (index == 0) TasbihCounterStyle.BEADS else TasbihCounterStyle.CLASSIC
                )
            },
            size = NimazSegmentedSize.SMALL,
            width = NimazSegmentedWidth.WRAP,
            purpose = NimazSegmentedPurpose.VIEW,
        )
        Spacer(Modifier.weight(1f))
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
    }
}

@Composable
private fun TasbihCounterArea(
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
                    targetCount = counterState.targetCount,
                    design = BeadDesigns.byKey(counterState.beadDesignKey),
                    leftHanded = counterState.leftHanded,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                )
            } else {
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

@Composable
private fun TasbihCountCapsule(
    count: Int,
    target: Int,
    laps: Int,
    autoLap: Boolean,
    modifier: Modifier = Modifier
) {
    val goalReached = !autoLap && count >= target
    val accent = if (goalReached) NimazColors.TasbihColors.Complete
    else NimazColors.TasbihColors.Milestone

    NimazCard(
        modifier = modifier,
        style = NimazCardStyle.OUTLINED,
        selected = goalReached,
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
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(accent, CircleShape)
            )
            Text(
                text = "$count / $target",
                style = MaterialTheme.typography.labelLarge,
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

@Composable
private fun CurrentTasbihPeek(
    arabic: String?,
    name: String,
    translation: String?,
    target: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    NimazCard(
        modifier = modifier.fillMaxWidth(),
        style = NimazCardStyle.ELEVATED,
        onClick = onClick,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        tone = NimazTone.NEUTRAL
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Box(
                modifier = Modifier
                    .padding(bottom = 8.dp)
                    .size(width = 32.dp, height = 4.dp)
                    .background(
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                        RoundedCornerShape(2.dp)
                    )
                    .align(Alignment.CenterHorizontally)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!arabic.isNullOrEmpty()) {
                    ArabicText(
                        text = arabic,
                        size = ArabicTextSize.SMALL,
                        color = NimazColors.TasbihColors.Milestone,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = translation?.let {
                            "$it · ${
                                stringResource(
                                    R.string.target_format,
                                    target
                                )
                            }"
                        }
                            ?: stringResource(R.string.target_format, target),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                NimazIcon(
                    imageVector = Icons.Default.KeyboardArrowUp,
                    contentDescription = null,
                    variant = NimazIconVariant.MUTED
                )
            }
        }
    }
}

@Composable
private fun CurrentTasbihInfoCard(
    arabic: String?,
    name: String,
    translation: String?,
    target: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    NimazCard(
        modifier = modifier.fillMaxWidth(),
        style = NimazCardStyle.OUTLINED,
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = NimazCardDefaults.colors(
            container = MaterialTheme.colorScheme.surfaceContainerLow,
            border = NimazColors.TasbihColors.Milestone.copy(alpha = 0.25f)
        )
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!arabic.isNullOrEmpty()) {
                ArabicText(
                    text = arabic,
                    size = ArabicTextSize.MEDIUM,
                    color = NimazColors.TasbihColors.Milestone,
                    textAlign = TextAlign.Center
                )
            }
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            if (!translation.isNullOrEmpty()) {
                Text(
                    text = translation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            Text(
                text = stringResource(R.string.target_format, target),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = NimazColors.TasbihColors.Milestone
            )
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

@Composable
private fun ControlButtons(
    soundEnabled: Boolean,
    vibrationEnabled: Boolean,
    onReset: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleVibration: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(percent = 50),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 48dp buttons (P14). Sound and vibration were told apart from off only by a faded
            // icon; on is now a filled button, and each says "Sound, on" / "Sound, off".
            NimazIconButton(
                icon = Icons.Default.Refresh,
                onClick = onReset,
                contentDescription = stringResource(R.string.reset_action),
                size = NimazIconButtonSize.LARGE,
                colors = IconButtonDefaults.iconButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
            )
            VerticalDivider(
                modifier = Modifier.height(24.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )
            ToggleIconButton(
                on = soundEnabled,
                onIcon = Icons.AutoMirrored.Filled.VolumeUp,
                offIcon = Icons.AutoMirrored.Filled.VolumeOff,
                label = stringResource(R.string.tasbih_sound),
                onClick = onToggleSound,
            )
            ToggleIconButton(
                on = vibrationEnabled,
                onIcon = Icons.Default.Vibration,
                offIcon = Icons.Default.PhoneAndroid,
                label = stringResource(R.string.tasbih_vibration),
                onClick = onToggleVibration,
            )
        }
    }
}

/**
 * An on/off icon button: filled while on, plain while off, and announced with its state
 * ("Sound, on") rather than only a faded icon.
 */
@Composable
private fun ToggleIconButton(
    on: Boolean,
    onIcon: androidx.compose.ui.graphics.vector.ImageVector,
    offIcon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val state = stringResource(if (on) R.string.state_on else R.string.state_off)
    NimazIconButton(
        icon = if (on) onIcon else offIcon,
        onClick = onClick,
        contentDescription = label,
        size = NimazIconButtonSize.LARGE,
        style = if (on) NimazIconButtonStyle.FILLED_TONAL else NimazIconButtonStyle.STANDARD,
        colors = if (on) null else IconButtonDefaults.iconButtonColors(
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        modifier = Modifier.semantics { stateDescription = state },
    )
}
