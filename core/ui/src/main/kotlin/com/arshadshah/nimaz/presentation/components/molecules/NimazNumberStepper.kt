package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardDefaults
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.theme.NimazTheme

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
 * Size preset for a [NimazNumberStepper]: the +/- button diameter, the value field
 * width, and the value typography (resolved against [MaterialTheme.typography]).
 */
enum class NimazNumberStepperSize(
    val buttonSize: Dp,
    val iconSize: Dp,
    val minFieldWidth: Dp,
    val maxFieldWidth: Dp,
    val corner: Dp,
    val horizontalPadding: Dp,
    val verticalPadding: Dp
) {
    SMALL(32.dp, 18.dp, 46.dp, 96.dp, 8.dp, 8.dp, 6.dp),
    MEDIUM(40.dp, 24.dp, 60.dp, 128.dp, 14.dp, 8.dp, 6.dp),
    LARGE(48.dp, 28.dp, 84.dp, 168.dp, 14.dp, 12.dp, 8.dp)
}

/**
 * Colour emphasis of the displayed value.
 */
enum class NimazNumberStepperType {
    /** Neutral value. `onSurface`. */
    DEFAULT,

    /** Brand-accent value, drawing the eye to the number being set.
     *  `NimazColors.TasbihColors.Milestone`. */
    ACCENT
}

/**
 * A reusable number stepper: a decrement button, an **editable** value field, and an
 * increment button, with min/max clamping and a configurable step.
 *
 * Behaviours:
 * - **Tap the value to type** — opens the numeric keyboard, selects the current value,
 *   and commits (clamped to [minValue]..[maxValue]) on Done or when focus leaves.
 *   Invalid / empty input reverts. Disable with [editable] = false.
 * - **Hold −/+ to repeat** — press-and-hold auto-repeats with acceleration, so large
 *   ranges don't need dozens of taps.
 *
 * Two looks via [variant]:
 * - [NimazNumberStepperVariant.INLINE] — a [label] on the left and compact controls on
 *   the right (settings rows).
 * - [NimazNumberStepperVariant.SPREAD] — a full-width tonal container with a large centred
 *   value (target dials). [label] is ignored in this variant.
 *
 * @param value Current integer value
 * @param onValueChange Callback when value changes (already clamped to [minValue]..[maxValue])
 * @param variant Layout shape — see [NimazNumberStepperVariant]
 * @param size Control + typography size preset
 * @param type Value colour emphasis
 * @param label Text label shown on the left in [NimazNumberStepperVariant.INLINE]
 * @param labelContent Replaces [label] with composed content — a name and a supporting line, say.
 *   It takes the width the controls leave. INLINE only.
 * @param editable Whether tapping the value opens the keyboard for direct entry
 * @param formatValue Custom formatter for the displayed (resting) value. Defaults to a "+"
 *   prefix for positive values in INLINE, and the plain number in SPREAD.
 * @param minValue Minimum allowed value (inclusive). Decrement disabled at this limit.
 * @param maxValue Maximum allowed value (inclusive). Increment disabled at this limit.
 * @param step Amount to increment/decrement per click / hold-tick
 */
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
    editable: Boolean = true,
    formatValue: ((Int) -> String)? = null,
    minValue: Int = Int.MIN_VALUE,
    maxValue: Int = Int.MAX_VALUE,
    step: Int = 1
) {
    val valueColor = when (type) {
        NimazNumberStepperType.DEFAULT -> MaterialTheme.colorScheme.onSurface
        NimazNumberStepperType.ACCENT -> NimazColors.TasbihColors.Milestone
    }
    val valueStyle = when (size) {
        NimazNumberStepperSize.SMALL -> MaterialTheme.typography.bodyMedium
        NimazNumberStepperSize.MEDIUM -> MaterialTheme.typography.titleMedium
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

    val field: @Composable () -> Unit = {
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

    when (variant) {
        NimazNumberStepperVariant.INLINE -> Row(
            modifier = modifier
                .fillMaxWidth()
                // 16dp, the same inset as NimazSettingsItem / NimazMenuItem, so a stepper row
                // lines up with the rows above and below it in a NimazMenuGroup.
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // The label always takes the width the controls leave (and wraps inside it), so
            // it can never be pushed into the minus button. The controls keep their natural
            // width at the end of the row.
            if (labelContent != null) {
                Box(Modifier.weight(1f)) { labelContent() }
            } else if (label != null) {
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StepperButton(
                    icon = Icons.Default.Remove,
                    contentDescription = stringResource(R.string.cd_decrease),
                    tonal = false,
                    enabled = value > minValue,
                    size = size,
                    onStep = decrement,
                )
                field()
                StepperButton(
                    icon = Icons.Default.Add,
                    contentDescription = stringResource(R.string.cd_increase),
                    tonal = false,
                    enabled = value < maxValue,
                    size = size,
                    onStep = increment,
                )
            }
        }

        NimazNumberStepperVariant.SPREAD -> NimazCard(
            modifier = modifier.fillMaxWidth(),
            style = NimazCardStyle.OUTLINED,
            shape = RoundedCornerShape(size.corner),
            tone = NimazTone.NEUTRAL,
            elevation = 0.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = size.horizontalPadding, vertical = size.verticalPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StepperButton(
                    icon = Icons.Default.Remove,
                    contentDescription = stringResource(R.string.cd_decrease),
                    tonal = true,
                    enabled = value > minValue,
                    size = size,
                    onStep = decrement,
                )
                field()
                StepperButton(
                    icon = Icons.Default.Add,
                    contentDescription = stringResource(R.string.cd_increase),
                    tonal = true,
                    enabled = value < maxValue,
                    size = size,
                    onStep = increment,
                )
            }
        }
    }
}

/**
 * The value display. When [editable], tapping focuses a numeric [BasicTextField]
 * (selecting the current value) and commits on Done / blur; otherwise it is a
 * static field-styled label.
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
    val shape = RoundedCornerShape(10.dp)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // Measured rather than left to intrinsic sizing: a text field's intrinsic width leaves out
    // its decoration's padding, which clipped "+200" to "+2".
    val fieldWidth = remember(widthSamples, valueStyle, density) {
        val widestPx = widthSamples.maxOf { sample ->
            measurer.measure(
                text = sample,
                style = valueStyle.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
            ).size.width
        }
        with(density) { widestPx.toDp() } + FieldHorizontalPadding * 2 + 4.dp
    }.coerceIn(minFieldWidth, maxFieldWidth)

    if (!editable) {
        // Nested inside a settings row / SPREAD card, so: outlined and flat.
        NimazCard(
            modifier = Modifier.width(fieldWidth),
            style = NimazCardStyle.OUTLINED,
            shape = shape,
            elevation = 0.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FieldHorizontalPadding, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = displayText,
                    style = valueStyle,
                    fontWeight = FontWeight.SemiBold,
                    color = valueColor,
                    textAlign = TextAlign.Center
                )
            }
        }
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
        textStyle = valueStyle.copy(
            color = if (focused) primary else valueColor,
            fontWeight = FontWeight.SemiBold,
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
            // Nested field: flat `surface` in both states, with the border (not a
            // tonal fill) carrying focus. Click handling stays on the modifier so
            // the node keeps the text-field's semantics rather than a card's.
            NimazCard(
                modifier = Modifier
                    .clip(shape)
                    .clickable(onClick = activate),
                style = NimazCardStyle.OUTLINED,
                shape = shape,
                selected = focused,
                colors = NimazCardDefaults.selectable(
                    container = MaterialTheme.colorScheme.surface,
                    content = valueColor,
                    border = MaterialTheme.colorScheme.outlineVariant,
                    borderWidth = 1.dp,
                    activeContainer = MaterialTheme.colorScheme.surface,
                    activeContent = primary,
                    activeBorder = primary,
                    activeBorderWidth = 1.5.dp
                ),
                elevation = 0.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = FieldHorizontalPadding, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) { inner() }
            }
        }
    )
}

/** Inner side padding of the value field; part of its measured width. */
private val FieldHorizontalPadding = 14.dp

/**
 * A circular +/- button that fires once on tap and **auto-repeats while held**
 * (accelerating). Reuses [NimazIcon] for the glyph; the press behaviour is custom
 * because it needs press-level control the icon-button atom doesn't expose.
 */
@Composable
private fun StepperButton(
    icon: ImageVector,
    contentDescription: String,
    tonal: Boolean,
    enabled: Boolean,
    size: NimazNumberStepperSize,
    onStep: () -> Unit,
) {
    val container = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
        tonal -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.primary
    }
    val content = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        tonal -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onPrimary
    }
    // The gesture coroutine in repeatingClickable outlives recompositions and is not
    // re-keyed on `onStep`; read the latest lambda so it never steps from a stale value.
    val currentStep by rememberUpdatedState(onStep)
    Box(
        modifier = Modifier
            .size(size.buttonSize)
            .clip(CircleShape)
            .background(container)
            .repeatingClickable(enabled = enabled) { currentStep() }
            .semantics {
                this.contentDescription = contentDescription
                this.role = Role.Button
                if (!enabled) disabled()
            },
        contentAlignment = Alignment.Center
    ) {
        NimazIcon(
            imageVector = icon,
            contentDescription = null,
            tint = content,
            iconSize = size.iconSize
        )
    }
}

/**
 * Fires [onClick] once on press, then repeats it at an accelerating interval while
 * the pointer stays down. A quick tap fires exactly once.
 */
private fun Modifier.repeatingClickable(
    enabled: Boolean,
    initialDelayMillis: Long = 400L,
    minDelayMillis: Long = 55L,
    onClick: () -> Unit,
): Modifier = this.pointerInput(enabled) {
    if (!enabled) return@pointerInput
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        onClick()
        var delay = initialDelayMillis
        while (true) {
            // Null → timed out (still held) → repeat. Non-null → pointer went up
            // or the gesture was cancelled → stop.
            val ended = withTimeoutOrNull(delay) { waitForUpOrCancellation(); true }
            if (ended != null) break
            onClick()
            delay = (delay * 4 / 5).coerceAtLeast(minDelayMillis)
        }
    }
}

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
                size = NimazNumberStepperSize.MEDIUM, minValue = 1, maxValue = 9999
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
