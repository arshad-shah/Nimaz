package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.components.atoms.NimazFilterChip
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButtonSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButtonStyle
import com.arshadshah.nimaz.presentation.theme.LocalIsDarkTheme
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Layout shape of a [NimazNumberStepper].
 */
enum class NimazNumberStepperVariant {
    /**
     * A label on the left, with the decrement / value / increment controls grouped
     * compactly on the right. No surrounding container. The settings-row look
     * (prayer-time adjustments, daily targets).
     */
    INLINE,

    /**
     * A full-width tonal container with the decrement and increment buttons pushed
     * to the edges and a large, prominent value centred between them. The "dial in
     * a number" look (tasbih target counters).
     */
    SPREAD
}

/**
 * Size preset for a [NimazNumberStepper]: the filled +/- [button], the value field's width
 * bounds, and the value typography (resolved against [MaterialTheme.typography]).
 *
 * Every size's buttons take taps over at least 48dp — the stepper's buttons *are* its touch
 * targets. All but [COMPACT] also *draw* them at 48dp or more.
 */
enum class NimazNumberStepperSize(
    val button: NimazIconButtonSize,
    val minFieldWidth: Dp,
    val maxFieldWidth: Dp,
) {
    /**
     * Two steppers side by side on a 360dp phone — the reader's Go to sheet sets Verse beside
     * Page and Juz beside Hizb, which gives each about 156dp. The buttons draw at 40dp inside
     * their 48dp targets, and the pill's own inset shrinks to the 4dp those targets already
     * leave, so a three-digit value still fits: 2 + 48 + about 48 for "604" + 48 + 2 ≈ 148dp.
     */
    COMPACT(NimazIconButtonSize.MEDIUM, 40.dp, 72.dp),

    // 56dp floor: on the prayer offsets sheet "0" and "-30" sit in rows one above the other, and
    // a floor narrower than three digits gave every row a different pill and a ragged minus column.
    SMALL(NimazIconButtonSize.LARGE, 56.dp, 112.dp),
    MEDIUM(NimazIconButtonSize.LARGE, 64.dp, 160.dp),
    LARGE(NimazIconButtonSize.EXTRA_LARGE, 84.dp, 200.dp);

    /** The +/- button's diameter. */
    val buttonSize: Dp get() = button.containerSize
}

/**
 * Colour emphasis of the displayed value.
 */
enum class NimazNumberStepperType {
    /** Neutral value. `onSurface`. */
    DEFAULT,

    /** Brand-accent value, drawing the eye to the number being set.
     *  `NimazColors.TasbihColors.Milestone`, darkened to `MilestoneOnLight` in the light theme. */
    ACCENT
}

/** Measurements of the stepper's pill. */
object NimazNumberStepperDefaults {
    /** The even inset between the pill's edge and its two buttons. */
    val PillPadding: Dp = 6.dp

    /**
     * A [NimazNumberStepperSize.COMPACT] pill's inset: its 40dp buttons already sit 4dp inside
     * their 48dp touch targets, so 2dp more draws the same 6dp gap as the other sizes.
     */
    val CompactPillPadding: Dp = 2.dp

    /** The pill's inset for [size]. */
    fun pillPadding(size: NimazNumberStepperSize): Dp =
        if (size == NimazNumberStepperSize.COMPACT) CompactPillPadding else PillPadding

    /** Space between the pill and the row of preset chips under it. */
    val PresetsGap: Dp = 10.dp

    /**
     * An INLINE row's inset: 16dp sides, the same as NimazSettingsItem / NimazMenuItem, so a
     * stepper row lines up with the rows above and below it in a NimazMenuGroup.
     */
    val InlineRowPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp)

    /** Space between an INLINE label and its pill, side by side or stacked. */
    val LabelGap: Dp = 12.dp

    /**
     * The value's colour for [type], on the pill's `surfaceContainerHigh`. ACCENT is the Tasbih
     * milestone amber in the dark theme and its darker [NimazColors.TasbihColors.MilestoneOnLight]
     * in the light one, where the bright amber was about 1.5:1 on the grey pill.
     */
    @Composable
    fun valueColor(type: NimazNumberStepperType): Color = when (type) {
        NimazNumberStepperType.DEFAULT -> MaterialTheme.colorScheme.onSurface
        NimazNumberStepperType.ACCENT -> if (LocalIsDarkTheme.current) {
            NimazColors.TasbihColors.Milestone
        } else {
            NimazColors.TasbihColors.MilestoneOnLight
        }
    }
}

/**
 * A reusable number stepper: one fully rounded pill holding a filled circular decrement button,
 * the **editable** value, and a filled circular increment button, with min/max clamping and a
 * configurable step. Optional [presets] add a row of chips under the pill.
 *
 * Behaviours:
 * - **Tap the value to type** — opens the numeric keyboard, selects the current value,
 *   and commits (clamped to [minValue]..[maxValue]) on Done or when focus leaves.
 *   Invalid / empty input reverts. Disable with [editable] = false.
 * - **Hold −/+ to repeat** — press-and-hold auto-repeats with acceleration, so large
 *   ranges don't need dozens of taps.
 * - **TalkBack** — the buttons read "Decrease <label>" / "Increase <label>" and are disabled at
 *   the bounds; the value is a polite live region, so a step is announced.
 *
 * Two looks via [variant]:
 * - [NimazNumberStepperVariant.INLINE] — a [label] on the left and the pill on the right
 *   (settings rows).
 * - [NimazNumberStepperVariant.SPREAD] — the pill at full width with a large centred value
 *   (target dials). [label] is not drawn in this variant (a heading above usually says it); it
 *   still names the buttons. A [unit] is drawn under the value.
 *
 * @param value Current integer value
 * @param onValueChange Callback when value changes (already clamped to [minValue]..[maxValue])
 * @param variant Layout shape — see [NimazNumberStepperVariant]
 * @param size Button + typography size preset
 * @param type Value colour emphasis
 * @param label Text label shown on the left in [NimazNumberStepperVariant.INLINE], and the name
 *   the buttons announce
 * @param labelContent Replaces [label] with composed content — a name and a supporting line, say.
 *   It takes the width the controls leave. INLINE only. Pair it with [accessibilityLabel].
 * @param accessibilityLabel What the buttons announce after "Decrease"/"Increase" when it is not
 *   [label] — for a [labelContent] row. Defaults to [label].
 * @param editable Whether tapping the value opens the keyboard for direct entry
 * @param formatValue Custom formatter for the displayed (resting) value. Defaults to a "+"
 *   prefix for positive values on a signed (minValue < 0) INLINE range, and the plain number otherwise.
 * @param minValue Minimum allowed value (inclusive). Decrement disabled at this limit.
 * @param maxValue Maximum allowed value (inclusive). Increment disabled at this limit.
 * @param step Amount to increment/decrement per click / hold-tick
 * @param presets Values offered as chips under the pill; the chip equal to [value] is selected,
 *   and tapping one sets the value (clamped). Empty draws no chips.
 * @param unit What the value counts ("Ayahs per day"), drawn small under the value in
 *   [NimazNumberStepperVariant.SPREAD]. Kept out of the value itself, so the field still parses as
 *   a number and opens the number keyboard. Null draws nothing; INLINE ignores it (its label
 *   says it).
 * @param rowPadding The INLINE row's inset. The default is a menu row's 16dp sides; a host that
 *   already insets its content (a [NimazAccordion] body) passes no horizontal padding, or the
 *   label sits 16dp in from everything else in the card and loses that width.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NimazNumberStepper(
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    variant: NimazNumberStepperVariant = NimazNumberStepperVariant.INLINE,
    size: NimazNumberStepperSize = NimazNumberStepperSize.SMALL,
    type: NimazNumberStepperType = NimazNumberStepperType.DEFAULT,
    label: String? = null,
    labelContent: (@Composable () -> Unit)? = null,
    accessibilityLabel: String? = null,
    editable: Boolean = true,
    formatValue: ((Int) -> String)? = null,
    minValue: Int = Int.MIN_VALUE,
    maxValue: Int = Int.MAX_VALUE,
    step: Int = 1,
    presets: List<Int> = emptyList(),
    unit: String? = null,
    rowPadding: PaddingValues = NimazNumberStepperDefaults.InlineRowPadding,
) {
    val valueColor = NimazNumberStepperDefaults.valueColor(type)
    val valueStyle = when (size) {
        NimazNumberStepperSize.COMPACT, NimazNumberStepperSize.SMALL -> MaterialTheme.typography.titleMedium
        NimazNumberStepperSize.MEDIUM -> MaterialTheme.typography.titleLarge
        NimazNumberStepperSize.LARGE -> MaterialTheme.typography.headlineSmall
    }

    val decrement = { onValueChange((value - step).coerceIn(minValue, maxValue)) }
    val increment = { onValueChange((value + step).coerceIn(minValue, maxValue)) }
    val commit = { entered: Int -> onValueChange(entered.coerceIn(minValue, maxValue)) }

    // A "+" only means something on a signed range — an offset that can also go negative,
    // like the Hijri adjustment. On a count ("results per source", "repeat 3 times") it reads
    // as an increment rather than a quantity.
    val signed = variant == NimazNumberStepperVariant.INLINE && minValue < 0
    val format: (Int) -> String = formatValue ?: { v -> if (signed && v > 0) "+$v" else "$v" }
    val displayText = format(value)
    // The field is sized to the widest thing it can show, so it never clips its value and does
    // not jump in width as the number changes. Bounds left at Int's extremes are not real
    // values, so only the bounds a caller actually set are sampled.
    val widthSamples = remember(displayText, value, minValue, maxValue, formatValue, signed) {
        buildList {
            add(displayText)
            add(value.toString())
            if (minValue != Int.MIN_VALUE) add(format(minValue))
            if (maxValue != Int.MAX_VALUE) add(format(maxValue))
        }
    }

    val name = accessibilityLabel ?: label
    val decreaseLabel = if (name != null) stringResource(R.string.cd_decrease_named, name)
        else stringResource(R.string.cd_decrease)
    val increaseLabel = if (name != null) stringResource(R.string.cd_increase_named, name)
        else stringResource(R.string.cd_increase)

    val pill: @Composable (Modifier, Boolean) -> Unit = { pillModifier, spread ->
        // One fully rounded pill, the buttons at its ends and the value centred between them.
        // No dividers: the filled buttons are what separate the three parts.
        Row(
            modifier = pillModifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(NimazNumberStepperDefaults.pillPadding(size)),
            verticalAlignment = Alignment.CenterVertically,
            // SPREAD pushes the buttons to the ends; INLINE keeps a hair of air between a
            // button and a focused value's outline.
            horizontalArrangement = if (spread) Arrangement.SpaceBetween else Arrangement.spacedBy(4.dp),
        ) {
            StepperButton(
                icon = Icons.Default.Remove,
                contentDescription = decreaseLabel,
                enabled = value > minValue,
                size = size,
                onStep = decrement,
            )
            val valueField: @Composable () -> Unit = {
                EditableValue(
                    value = value,
                    displayText = displayText,
                    editable = editable,
                    valueStyle = valueStyle,
                    valueColor = valueColor,
                    minValue = minValue,
                    maxValue = maxValue,
                    minFieldWidth = size.minFieldWidth,
                    maxFieldWidth = size.maxFieldWidth,
                    widthSamples = widthSamples,
                    onCommit = commit,
                )
            }
            if (spread && unit != null) {
                // The unit under the number, centred with it: "20 / Ayahs per day". It takes
                // the room between the buttons and wraps there rather than pushing them out.
                Column(
                    modifier = Modifier.weight(1f, fill = false),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    valueField()
                    Text(
                        text = unit,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
            } else {
                valueField()
            }
            StepperButton(
                icon = Icons.Default.Add,
                contentDescription = increaseLabel,
                enabled = value < maxValue,
                size = size,
                onStep = increment,
            )
        }
    }

    val presetChips: @Composable (Arrangement.Horizontal) -> Unit = { arrangement ->
        if (presets.isNotEmpty()) {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = NimazNumberStepperDefaults.PresetsGap),
                horizontalArrangement = arrangement,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                presets.forEach { preset ->
                    NimazFilterChip(
                        selected = preset == value,
                        onClick = { onValueChange(preset.coerceIn(minValue, maxValue)) },
                        label = format(preset),
                        showSelectedIcon = false,
                    )
                }
            }
        }
    }

    when (variant) {
        NimazNumberStepperVariant.INLINE -> Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(rowPadding),
        ) {
            InlineRow(
                // One box, so a labelContent that emits several nodes is still one label.
                label = {
                    Box {
                        if (labelContent != null) {
                            labelContent()
                        } else if (label != null) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                },
                pill = { pill(Modifier, false) },
            )
            presetChips(Arrangement.spacedBy(6.dp, Alignment.End))
        }

        NimazNumberStepperVariant.SPREAD -> Column(modifier = modifier.fillMaxWidth()) {
            pill(Modifier.fillMaxWidth(), true)
            presetChips(Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally))
        }
    }
}

/**
 * The INLINE row: [label] on the left taking whatever width [pill] leaves, the pill at the end.
 *
 * The label wraps inside its share — but only between words. When the pill leaves less room than
 * the label's longest word (a 360dp phone at font scale 1.3, a long German compound, an accordion
 * body that is already inset), wrapping would break the word itself ("Timin / g"), so the label
 * takes the full width instead and the pill moves to its own line under it, still at the end.
 */
@Composable
private fun InlineRow(
    label: @Composable () -> Unit,
    pill: @Composable () -> Unit,
) {
    Layout(contents = listOf(label, pill)) { (labelMeasurables, pillMeasurables), constraints ->
        val gap = NimazNumberStepperDefaults.LabelGap.roundToPx()
        val pillPlaceable = pillMeasurables.first().measure(constraints.copy(minWidth = 0, minHeight = 0))
        val labelMeasurable = labelMeasurables.firstOrNull()
        if (!constraints.hasBoundedWidth) {
            val labelPlaceable = labelMeasurable?.measure(Constraints())
            val labelWidth = labelPlaceable?.width ?: 0
            val height = maxOf(labelPlaceable?.height ?: 0, pillPlaceable.height)
            return@Layout layout(labelWidth + gap + pillPlaceable.width, height) {
                labelPlaceable?.place(0, (height - labelPlaceable.height) / 2)
                pillPlaceable.place(labelWidth + gap, (height - pillPlaceable.height) / 2)
            }
        }
        val width = constraints.maxWidth
        val room = (width - pillPlaceable.width - gap).coerceAtLeast(0)
        // Bound once: a smart cast does not survive into the `else` below, and a label-less
        // stepper always fits (its longest word is 0), so `else` only ever runs with a label.
        val label = labelMeasurable
        val longestWord = label?.minIntrinsicWidth(Constraints.Infinity) ?: 0
        if (label == null || longestWord <= room) {
            val labelPlaceable = label?.measure(Constraints(minWidth = room, maxWidth = room))
            val height = maxOf(labelPlaceable?.height ?: 0, pillPlaceable.height)
            layout(width, height) {
                labelPlaceable?.place(0, (height - labelPlaceable.height) / 2)
                pillPlaceable.place(width - pillPlaceable.width, (height - pillPlaceable.height) / 2)
            }
        } else {
            val labelPlaceable = label.measure(Constraints(minWidth = width, maxWidth = width))
            val pillTop = labelPlaceable.height + gap / 2
            layout(width, pillTop + pillPlaceable.height) {
                labelPlaceable.place(0, 0)
                pillPlaceable.place(width - pillPlaceable.width, pillTop)
            }
        }
    }
}

/**
 * The value display: bold, centred, on the pill's own fill. When [editable], tapping focuses a
 * numeric [BasicTextField] (selecting the current value) and commits on Done / blur, with a
 * primary outline only while it is being typed into; otherwise it is plain text.
 */
@Composable
private fun EditableValue(
    value: Int,
    displayText: String,
    editable: Boolean,
    valueStyle: TextStyle,
    valueColor: Color,
    minValue: Int,
    maxValue: Int,
    minFieldWidth: Dp,
    maxFieldWidth: Dp,
    widthSamples: List<String>,
    onCommit: (Int) -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val boldStyle = valueStyle.copy(fontWeight = FontWeight.Bold)
    // Measured rather than left to intrinsic sizing: a text field's intrinsic width leaves out
    // its decoration's padding, which clipped "+200" to "+2".
    val fieldWidth = remember(widthSamples, boldStyle, density) {
        val widestPx = widthSamples.maxOf { sample ->
            measurer.measure(text = sample, style = boldStyle, maxLines = 1).size.width
        }
        with(density) { widestPx.toDp() } + FieldHorizontalPadding * 2 + 4.dp
    }.coerceIn(minFieldWidth, maxFieldWidth)

    if (!editable) {
        Text(
            text = displayText,
            modifier = Modifier
                .width(fieldWidth)
                .padding(horizontal = FieldHorizontalPadding)
                .semantics { liveRegion = LiveRegionMode.Polite },
            style = boldStyle,
            color = valueColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        return
    }

    val primary = MaterialTheme.colorScheme.primary
    val allowNegative = minValue < 0
    var focused by remember { mutableStateOf(false) }
    var field by remember { mutableStateOf(TextFieldValue(displayText)) }
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    // Reflect external value changes while not editing (resting shows the formatted text).
    LaunchedEffect(displayText, focused) {
        if (!focused) field = TextFieldValue(displayText)
    }

    fun commit() {
        field.text.trim().toIntOrNull()?.let { onCommit(it) }
        // Invalid / empty input is dropped; the resting sync restores displayText.
    }

    // A tap always (re)requests focus and re-shows the keyboard. This is what keeps
    // the field from getting "stuck": if focus was retained after the IME was
    // dismissed (e.g. system back), the manual `focused` flag stays true and
    // onFocusChanged never fires again — so re-tapping must drive the IME directly.
    val activate: () -> Unit = {
        focusRequester.requestFocus()
        keyboard?.show()
    }

    BasicTextField(
        value = field,
        onValueChange = { new ->
            if (focused) {
                val filtered = new.text.filterIndexed { i, c ->
                    c.isDigit() || (c == '-' && i == 0 && allowNegative)
                }
                field = new.copy(text = filtered)
            }
        },
        singleLine = true,
        textStyle = boldStyle.copy(
            color = if (focused) primary else valueColor,
            textAlign = TextAlign.Center
        ),
        cursorBrush = SolidColor(primary),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = ImeAction.Done
        ),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        // A text field takes every pixel it is offered, which in a row meant the value box
        // swallowed the label's space. A fixed, measured width keeps it to its content.
        modifier = Modifier
            .width(fieldWidth)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .focusRequester(focusRequester)
            .onFocusChanged { state ->
                if (state.isFocused && !focused) {
                    focused = true
                    // Switch to raw digits and select all so a tap-then-type replaces.
                    val raw = value.toString()
                    field = TextFieldValue(raw, selection = TextRange(0, raw.length))
                } else if (!state.isFocused && focused) {
                    focused = false
                    commit()
                }
            },
        decorationBox = { inner ->
            // The value sits straight on the pill's fill; only typing draws a box round it.
            // Click handling stays on this inner element so the node keeps the text field's
            // semantics rather than a button's.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .then(if (focused) Modifier.border(1.5.dp, primary, shape) else Modifier)
                    .clickable(onClick = activate)
                    .padding(horizontal = FieldHorizontalPadding, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) { inner() }
        }
    )
}

/** Inner side padding of the value field; part of its measured width. */
private val FieldHorizontalPadding = 6.dp

/**
 * A filled circular +/- button ([NimazIconButton], `primaryContainer`) that fires once on tap
 * and **auto-repeats while held**, accelerating. The repeat watches the button's own presses
 * through its interaction source, so the button keeps the design system's ripple, role and
 * disabled state.
 */
@Composable
private fun StepperButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    size: NimazNumberStepperSize,
    onStep: () -> Unit,
) {
    // The repeat coroutine outlives recompositions; read the latest lambda and bound so it
    // never steps from a stale value or past a limit it has just reached.
    val currentStep by rememberUpdatedState(onStep)
    val currentEnabled by rememberUpdatedState(enabled)
    val interactions = remember { MutableInteractionSource() }
    // Set once a hold has fired a repeat, so the click the release delivers is not one more.
    val heldThisPress = remember { BooleanArray(1) }

    LaunchedEffect(interactions) {
        var repeat: Job? = null
        interactions.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    repeat?.cancel()
                    heldThisPress[0] = false
                    repeat = launch {
                        var wait = RepeatInitialDelayMillis
                        delay(wait)
                        while (isActive && currentEnabled) {
                            heldThisPress[0] = true
                            currentStep()
                            wait = (wait * 4 / 5).coerceAtLeast(RepeatMinDelayMillis)
                            delay(wait)
                        }
                    }
                }
                is PressInteraction.Release -> repeat?.cancel()
                is PressInteraction.Cancel -> {
                    repeat?.cancel()
                    heldThisPress[0] = false
                }
            }
        }
    }

    NimazIconButton(
        icon = icon,
        onClick = {
            if (heldThisPress[0]) heldThisPress[0] = false else currentStep()
        },
        contentDescription = contentDescription,
        style = NimazIconButtonStyle.FILLED,
        size = size.button,
        enabled = enabled,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        interactionSource = interactions,
    )
}

private const val RepeatInitialDelayMillis = 400L
private const val RepeatMinDelayMillis = 55L

// ──── Previews ───────────────────────────────────────────────────────────────
// Note: the tap-to-type keyboard and hold-to-repeat can't be exercised in a static
// preview — run the app or an interactive preview to feel them.

@Preview(showBackground = true, widthDp = 400, name = "Inline — sizes")
@Composable
private fun NimazNumberStepperInlinePreview() {
    NimazTheme {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NimazNumberStepper(
                label = "Fajr adjustment",
                value = 5,
                onValueChange = {},
                minValue = -30,
                maxValue = 30
            )
            NimazNumberStepper(
                label = "Daily target", value = 20, onValueChange = {},
                size = NimazNumberStepperSize.MEDIUM,
                formatValue = { "$it ayahs" }, minValue = 1, maxValue = 200
            )
            NimazNumberStepper(
                label = "Lead time", value = 15, onValueChange = {}, editable = false,
                minValue = 5, maxValue = 60, step = 5
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 400, name = "Spread — default & accent")
@Composable
private fun NimazNumberStepperSpreadPreview() {
    NimazTheme {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            NimazNumberStepper(
                value = 33, onValueChange = {},
                variant = NimazNumberStepperVariant.SPREAD,
                size = NimazNumberStepperSize.MEDIUM, minValue = 1, maxValue = 9999,
                presets = listOf(33, 99, 100, 1000)
            )
            NimazNumberStepper(
                value = 100, onValueChange = {},
                variant = NimazNumberStepperVariant.SPREAD,
                size = NimazNumberStepperSize.LARGE,
                type = NimazNumberStepperType.ACCENT, minValue = 1
            )
        }
    }
}
