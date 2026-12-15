package com.arshadshah.nimaz.presentation.components.atoms

import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.NimazToneColors
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * One cell of a [NimazSegmentedControl].
 *
 * @param selectedTone the colour this cell takes **while selected** — cells may differ, which is
 *   the case that made the control necessary: "fasted" wants green while "exempt" wants amber.
 * @param selectedColor overrides [selectedTone] with a resolved colour, for a status whose colour
 *   is domain art rather than a tone — the prayer picker's "Made up" is the qada purple
 *   (`PrayerDisplayStatus.featureColor()`), which no [NimazTone] carries. The same escape hatch
 *   `NimazStatusDotSpec.color` is. Pass a colour that reads as text on `surface`.
 */
data class NimazSegmentedOption(
    val label: String,
    val icon: ImageVector? = null,
    val selectedTone: NimazTone = NimazTone.ACCENT,
    val contentDescription: String? = null,
    val selectedColor: Color? = null,
)

/** Cell padding and glyph scale. */
enum class NimazSegmentedSize(
    internal val verticalPadding: Dp,
    internal val iconSize: Dp,
) {
    SMALL(8.dp, 16.dp),
    MEDIUM(11.dp, 19.dp)
}

/**
 * How the tray divides its width.
 *
 * [FILL] gives every cell an equal share of the full width — the right shape for a control that
 * owns its row. [WRAP] sizes each cell to its own label, for a control sharing a row with
 * something else (a title, a spacer, an action) or one that scrolls horizontally because it
 * carries more labels than fit.
 */
enum class NimazSegmentedWidth(internal val horizontalPadding: Dp) {
    FILL(4.dp),
    WRAP(16.dp)
}

/**
 * What a tap means, which is what TalkBack announces.
 *
 * [VALUE] picks a value and reads as a radio button. [VIEW] switches which content is shown and
 * reads as a tab. The distinction is not cosmetic: announcing "tab" for a control that records a
 * fast, or "selected" for one that swaps a list, both mislead.
 */
enum class NimazSegmentedPurpose(internal val role: Role) {
    VALUE(Role.RadioButton),
    VIEW(Role.Tab)
}

/** How long a cell takes to take on (or give up) its selected colours. */
/** Measurements shared by every [NimazSegmentedControl]. */
object NimazSegmentedDefaults {
    /** No segment is shorter than this: Android's minimum touch target. */
    val MinCellHeight: Dp = 48.dp
}

private const val SelectionAnimationMillis = 180

/** The disabled-content alpha Material 3's own `ButtonDefaults` apply. */
private const val DisabledContentAlpha = 0.38f

/** How far the selected cell lifts out of the tray. */
private val SelectedLift = 2.dp

/*
 * Material 3 Expressive motion (#830). The house look is unchanged — a recessed tray, the
 * selected cell lifted out of it as a white pill, colour only on the label — but the pill is now
 * **one** element that slides between cells on the motion scheme's spatial spring, and a pressed
 * cell's content shrinks a touch and springs back.
 *
 * Why one sliding pill rather than a fill per cell: the first Expressive pass cross-faded each
 * cell's own white fill and shadow, and on a device every switch flashed grey. Three causes, all
 * of them that design: the fade to `Color.Transparent` (transparent *black*) passed through grey;
 * a cell's shadow showed through its own half-faded fill; and the press ripple painted a grey
 * cell before the white one arrived. A single opaque pill has nothing to fade, so there is nothing
 * to flash, and the ripple is gone because the pill's own arrival is the feedback. Expressive's
 * stock ButtonGroup was not used: it fills the selected button with colour, the exact look the
 * lift replaced.
 */
private val PillCorner = 24.dp
private const val PressedScale = 0.95f
/** The tray's corner: the pill's plus the tray's 4 dp padding, so the two stay concentric. */
private val TrayCorner = 28.dp

/** Convenience for the common case: plain labels, all taking the same selected tone. */
fun List<String>.asSegments(tone: NimazTone = NimazTone.ACCENT): List<NimazSegmentedOption> =
    map { NimazSegmentedOption(label = it, selectedTone = tone) }

/**
 * The house segmented control: a recessed tray with the selected cell **lifted** out of it as a
 * raised pill.
 *
 * **Tabs only — for choosing a value use [NimazOptionGroup].** Switching which content is shown
 * (Outline / By kind, a list's filters) is this control; recording or picking a value (a prayer's
 * status, a fast, repeat and speed, a tafseer source) is the option group, whose chosen button
 * fills with colour. The two looked the same until #830 and read the same to the user.
 * `OptionGroupGuardTest` fails if a value picker comes back here.
 *
 * The lift, not the hue, carries the selection. That matters because several of these can appear
 * on one screen, and spending the brand colour on every one of them leaves nothing to mark the
 * actual accent — which is why the filled-primary pill this replaced was retired.
 *
 * [selectedIndex] is nullable, and that is the point: "nothing chosen yet" is a real state — a
 * day with no fast record — and a boolean toggle cannot express it. An index outside the list
 * selects nothing too, so a caller need not bounds-check before passing one.
 *
 * @param options the cells, in reading order. Beyond four, use a picker — or [NimazSegmentedWidth.WRAP]
 *   plus a horizontal scroll if the labels genuinely belong in one row.
 * @param selectedIndex the chosen cell, or `null` when nothing is chosen.
 * @param onSelect invoked with the tapped index — **including when it is already selected**, so
 *   callers can implement tap-to-clear. Deciding what a repeat tap means belongs to the caller,
 *   not to a control that cannot know whether clearing is legal.
 * @param enabled when false, dims the content and drops the lift, since a floating shadow reads
 *   as interactive. The selected cell keeps its fill so the choice stays legible while inert.
 */
@Composable
fun NimazSegmentedControl(
    options: List<NimazSegmentedOption>,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    size: NimazSegmentedSize = NimazSegmentedSize.MEDIUM,
    width: NimazSegmentedWidth = NimazSegmentedWidth.FILL,
    purpose: NimazSegmentedPurpose = NimazSegmentedPurpose.VALUE,
    enabled: Boolean = true,
) {
    val trackShape = RoundedCornerShape(TrayCorner)
    val pillShape = RoundedCornerShape(PillCorner)
    val pressSpring = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val slideSpring = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()

    // Where each cell sits in the row, in px (left edge, width), recorded as the row lays out.
    val cellBounds = remember(options.size) { mutableStateListOf<Pair<Float, Float>?>().apply { repeat(options.size) { add(null) } } }
    val target = selectedIndex?.let { cellBounds.getOrNull(it) }
    val pillX = remember { Animatable(0f) }
    val pillWidth = remember { Animatable(0f) }
    var pillShown by remember { mutableStateOf(false) }
    LaunchedEffect(target) {
        if (target == null) {
            pillShown = false
        } else if (!pillShown) {
            // First appearance (or after "nothing chosen"): the pill appears in place rather than
            // sliding in from the tray's left edge.
            pillX.snapTo(target.first)
            pillWidth.snapTo(target.second)
            pillShown = true
        } else {
            launch { pillX.animateTo(target.first, slideSpring) }
            pillWidth.animateTo(target.second, slideSpring)
        }
    }
    val pillColor = MaterialTheme.colorScheme.surface
    val lift = if (enabled) SelectedLift else 0.dp

    Box(
        modifier = modifier
            .then(if (width == NimazSegmentedWidth.FILL) Modifier.fillMaxWidth() else Modifier)
            .clip(trackShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(4.dp)
    ) {
        if (pillShown) {
            Box(
                Modifier
                    .matchParentSize()
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(
                            Constraints.fixed(pillWidth.value.roundToInt().coerceAtLeast(0), constraints.maxHeight)
                        )
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            // Physical x on purpose: the cell bounds were recorded physically,
                            // so the pill lands under the right cell in RTL too.
                            placeable.place(pillX.value.roundToInt(), 0)
                        }
                    }
                    .shadow(lift, pillShape)
                    .background(pillColor, pillShape)
            )
        }
        Row(
            modifier = Modifier
                .then(if (width == NimazSegmentedWidth.FILL) Modifier.fillMaxWidth() else Modifier)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEachIndexed { index, option ->
                // Equality, not a bounds check: an index outside the list matches no cell and so
                // selects none, which is what a "nothing chosen yet" caller wants. Keep it
                // equality-based — an index lookup here would turn that case into a crash.
                val selected = selectedIndex == index
                val contentColor by animateColorAsState(
                    targetValue = if (selected) {
                        option.selectedColor ?: NimazToneColors.foreground(option.selectedTone)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = tween(SelectionAnimationMillis),
                    label = "segment_content"
                )
                val resolvedContent = resolveSegmentContentColor(contentColor, enabled)
                val interactionSource = remember { MutableInteractionSource() }
                val pressed by interactionSource.collectIsPressedAsState()
                val scale by animateFloatAsState(
                    targetValue = if (pressed && enabled) PressedScale else 1f,
                    animationSpec = pressSpring,
                    label = "segment_press"
                )

                Column(
                    modifier = Modifier
                        .then(
                            if (width == NimazSegmentedWidth.FILL) Modifier.weight(1f) else Modifier
                        )
                        .onPlaced { coordinates ->
                            if (index < cellBounds.size) {
                                cellBounds[index] = coordinates.positionInParent().x to coordinates.size.width.toFloat()
                            }
                        }
                        // 48dp is the minimum touch height (D6). The cells used to be 34–41dp
                        // tall, easy to mis-tap on the fasting, repeat and speed controls.
                        .heightIn(min = NimazSegmentedDefaults.MinCellHeight)
                        .clip(pillShape)
                        .selectable(
                            selected = selected,
                            interactionSource = interactionSource,
                            indication = null,
                            enabled = enabled,
                            role = purpose.role,
                            onClick = { onSelect(index) }
                        )
                        .graphicsLayer { scaleX = scale; scaleY = scale }
                        .padding(
                            vertical = size.verticalPadding,
                            horizontal = width.horizontalPadding,
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically)
                ) {
                    option.icon?.let { icon ->
                        NimazIcon(
                            imageVector = icon,
                            contentDescription = option.contentDescription,
                            iconSize = size.iconSize,
                            tint = resolvedContent
                        )
                    }
                    Text(
                        text = option.label,
                        // The line box is pinned to the style's own `lineHeight` and centred.
                        //
                        // `maxLines = 1` stops a long label wrapping; it does nothing about a
                        // *tall* one. `ﷺ` (U+FDFA) is a full-phrase ligature whose ascent and
                        // descent are far larger than the Latin glyphs beside it, so the Names
                        // screen's "Prophet ﷺ" tab grew its own line box — and with it the whole
                        // tray, and the container the tray sits in. Trimming both ends and
                        // centring keeps every segment one line tall whatever script is in it.
                        style = MaterialTheme.typography.labelLarge.copy(
                            lineHeightStyle = LineHeightStyle(
                                alignment = LineHeightStyle.Alignment.Center,
                                trim = LineHeightStyle.Trim.Both,
                            ),
                        ),
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = resolvedContent,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        // A label that does not fit is ellipsised rather than wrapped, which
                        // keeps the tray one row high whatever the translation does to it.
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * A cell's content colour, folding in the disabled fade.
 *
 * Matches the disabled-content alpha Material 3's own [androidx.compose.material3.ButtonDefaults]
 * apply (and that [com.arshadshah.nimaz.presentation.components.molecules.NimazNumberStepper]
 * mirrors by hand), so a disabled segmented control reads exactly like a disabled [NimazButton].
 */
internal fun resolveSegmentContentColor(base: Color, enabled: Boolean): Color =
    if (enabled) base else base.copy(alpha = base.alpha * DisabledContentAlpha)

// ==================== PREVIEWS ====================

private val previewOptions = listOf(
    NimazSegmentedOption("Fasted", Icons.Default.Check, NimazTone.SUCCESS),
    NimazSegmentedOption("Not fasting", Icons.Default.Clear, NimazTone.NEUTRAL),
    NimazSegmentedOption("Exempt", Icons.Default.Info, NimazTone.WARNING),
)

@Composable
private fun ShowcaseLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun NimazSegmentedControlShowcase() {
    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ShowcaseLabel("Nothing selected — a day with no record")
        NimazSegmentedControl(previewOptions, selectedIndex = null, onSelect = {})

        ShowcaseLabel("Each cell selected, showing its own tone")
        previewOptions.indices.forEach { index ->
            NimazSegmentedControl(previewOptions, selectedIndex = index, onSelect = {})
        }

        ShowcaseLabel("Small")
        NimazSegmentedControl(
            previewOptions,
            selectedIndex = 0,
            onSelect = {},
            size = NimazSegmentedSize.SMALL
        )

        ShowcaseLabel("Disabled")
        NimazSegmentedControl(
            previewOptions,
            selectedIndex = 1,
            onSelect = {},
            enabled = false
        )

        ShowcaseLabel("Switching a view, sized to its labels")
        NimazSegmentedControl(
            options = listOf("Outline", "By kind", "Index").asSegments(),
            selectedIndex = 0,
            onSelect = {},
            width = NimazSegmentedWidth.WRAP,
            purpose = NimazSegmentedPurpose.VIEW,
        )

        ShowcaseLabel("Two cells, no icons")
        NimazSegmentedControl(
            listOf(
                NimazSegmentedOption("Owed", selectedTone = NimazTone.WARNING),
                NimazSegmentedOption("Settled", selectedTone = NimazTone.SUCCESS),
            ),
            selectedIndex = 0,
            onSelect = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 360, name = "NimazSegmentedControl — Light")
@Composable
private fun NimazSegmentedControlLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) { NimazSegmentedControlShowcase() }
}

@Preview(
    showBackground = true, widthDp = 360, name = "NimazSegmentedControl — Dark",
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
@Composable
private fun NimazSegmentedControlDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) { NimazSegmentedControlShowcase() }
}
