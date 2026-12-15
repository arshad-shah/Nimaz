package com.arshadshah.nimaz.presentation.components.atoms

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.NimazToneColors
import com.arshadshah.nimaz.presentation.theme.ThemeMode

/**
 * One button of a [NimazOptionGroup].
 *
 * @param selectedTone the colour the button **fills** with while chosen — teal ([NimazTone.ACCENT])
 *   unless the value has a meaning of its own: "fasted" fills green, "exempt" amber. The fill is
 *   the tone's text-safe [NimazToneColors.foreground], so the label laid on it still contrasts.
 * @param selectedColor overrides [selectedTone] with a resolved colour, for a value whose colour
 *   is domain art rather than a tone — the prayer picker's "Made up" is the qada purple, which no
 *   [NimazTone] carries.
 * @param contentDescription what TalkBack says for the button instead of [label], for a value
 *   whose label is a symbol. Leave it `null` and the label is announced.
 */
data class NimazOption(
    val label: String,
    val icon: ImageVector? = null,
    val selectedTone: NimazTone = NimazTone.ACCENT,
    val selectedColor: Color? = null,
    val contentDescription: String? = null,
)

/** Convenience for the common case: plain labels, all filling with the same tone. */
fun List<String>.asOptions(tone: NimazTone = NimazTone.ACCENT): List<NimazOption> =
    map { NimazOption(label = it, selectedTone = tone) }

/** Button padding and glyph scale. Either way no button is shorter than 48 dp. */
enum class NimazOptionGroupSize(
    internal val verticalPadding: Dp,
    internal val iconSize: Dp,
) {
    SMALL(6.dp, 16.dp),
    MEDIUM(10.dp, 18.dp)
}

/**
 * How the group divides its width. [FILL] gives every button an equal share of the row; [WRAP]
 * sizes each to its label, for a group sharing a row with something else.
 */
enum class NimazOptionGroupWidth(internal val horizontalPadding: Dp) {
    FILL(6.dp),
    WRAP(16.dp)
}

/** Measurements shared by every [NimazOptionGroup]. */
object NimazOptionGroupDefaults {
    /** No button is shorter than this: Android's minimum touch target. */
    val MinButtonHeight: Dp = 48.dp

    /** The disabled-content alpha Material 3's own `ButtonDefaults` apply. */
    internal const val DisabledAlpha = 0.38f

    /**
     * The smallest a label shrinks to. It wraps to a second line at a space first; only a label
     * that does not fit in two lines, or has a word wider than its button, shrinks at all.
     */
    internal val MinLabelSize = 10.sp
}

/**
 * Choosing a **value**: connected buttons, the chosen one filled with its own colour.
 *
 * This is the other half of a rule [NimazSegmentedControl] states from its side — **a tab is a
 * segmented control, a value is an option group**. The two used to look identical, so "which list
 * am I looking at" and "what did I record" read the same. Here the buttons are neutral until one
 * is chosen, and the chosen one fills — green for fasted, amber for exempt, purple for made up,
 * teal otherwise — so the colour also says *what* was picked.
 *
 * Material 3 Expressive's `ToggleButton` with the connected button-group shapes (#830), called
 * only from here. Each button is announced as a radio button in a selectable group, so TalkBack
 * says "selected"; the `ToggleButton`'s own checkbox semantics are replaced, because "checked"
 * describes a switch, not one value of several.
 *
 * Labels wrap to two lines and then shrink, rather than being cut: Malay's prayer statuses do not
 * fit four-up on a 360 dp phone in one line.
 *
 * @param selectedIndex the chosen button, or `null` when nothing is chosen yet (a day with no
 *   record). An index outside the list selects nothing, too.
 * @param onSelect invoked with the tapped index — **including when it is already selected**, so a
 *   caller can implement tap-to-clear. What a repeat tap means is the caller's decision.
 * @param enabled when false, nothing responds and the content fades; the chosen button keeps a
 *   faded fill so the choice stays legible.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NimazOptionGroup(
    options: List<NimazOption>,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    size: NimazOptionGroupSize = NimazOptionGroupSize.MEDIUM,
    width: NimazOptionGroupWidth = NimazOptionGroupWidth.FILL,
    enabled: Boolean = true,
) {
    val fill = width == NimazOptionGroupWidth.FILL
    Row(
        modifier = modifier
            .then(if (fill) Modifier.fillMaxWidth() else Modifier)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { index, option ->
            // Equality, not a lookup: an index outside the list matches no button.
            val selected = selectedIndex == index
            val colors = optionColors(option, selected)
            ToggleButton(
                checked = selected,
                onCheckedChange = { onSelect(index) },
                modifier = Modifier
                    .then(if (fill) Modifier.weight(1f) else Modifier)
                    .heightIn(min = NimazOptionGroupDefaults.MinButtonHeight)
                    // Radio, not checkbox: replaces the ToggleButton's own toggleable semantics
                    // (and its children's), so the button is one node that reads as a choice.
                    .clearAndSetSemantics {
                        role = Role.RadioButton
                        this.selected = selected
                        text = AnnotatedString(option.label)
                        option.contentDescription?.let { contentDescription = it }
                        if (enabled) onClick { onSelect(index); true } else disabled()
                    },
                enabled = enabled,
                shapes = connectedShapes(index, options.size),
                colors = ToggleButtonDefaults.colors(
                    containerColor = colors.container,
                    contentColor = colors.content,
                    checkedContainerColor = colors.container,
                    checkedContentColor = colors.content,
                    disabledContainerColor = colors.disabledContainer,
                    disabledContentColor = colors.disabledContent,
                ),
                contentPadding = PaddingValues(
                    horizontal = width.horizontalPadding,
                    vertical = size.verticalPadding,
                ),
            ) {
                option.icon?.let { icon ->
                    NimazIcon(
                        imageVector = icon,
                        contentDescription = null,
                        iconSize = size.iconSize,
                        tint = if (enabled) colors.content else colors.disabledContent,
                        modifier = Modifier.padding(end = 6.dp),
                    )
                }
                val style = MaterialTheme.typography.labelLarge
                Text(
                    text = option.label,
                    style = style,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = WholeWordAutoSize(
                        min = NimazOptionGroupDefaults.MinLabelSize,
                        max = style.fontSize,
                    ),
                )
            }
        }
    }
}

/** The colours one button paints in, for its selected state. */
internal data class NimazOptionColors(
    val container: Color,
    val content: Color,
    val disabledContainer: Color,
    val disabledContent: Color,
)

@Composable
internal fun optionColors(option: NimazOption, selected: Boolean): NimazOptionColors {
    val scheme = MaterialTheme.colorScheme
    val container = if (selected) {
        option.selectedColor ?: NimazToneColors.foreground(option.selectedTone)
    } else {
        scheme.surfaceContainerHigh
    }
    val content = if (selected) {
        NimazPillDefaults.activeContentColor(container, scheme)
    } else {
        scheme.onSurfaceVariant
    }
    return NimazOptionColors(
        container = container,
        content = content,
        // An unselected button keeps its own bed; a selected one keeps a faded fill, so a
        // disabled group still shows what was chosen.
        disabledContainer = if (selected) {
            container.copy(alpha = NimazOptionGroupDefaults.DisabledAlpha)
        } else {
            container
        },
        disabledContent = content.copy(alpha = content.alpha * NimazOptionGroupDefaults.DisabledAlpha),
    )
}

/**
 * Auto-size that never splits a word.
 *
 * `TextAutoSize.StepBased` counts any layout within `maxLines` as fitting, and a word wider than
 * its button fits that way — broken mid-word, as German's "Pünktlic / h" and Malay's
 * "Tertingg / al" were on the four-up prayer picker at 360 dp. This steps down from [max] and
 * takes the first size at which the label fits **and** every line break falls between words.
 */
internal data class WholeWordAutoSize(
    val min: TextUnit,
    val max: TextUnit,
    val step: TextUnit = 0.5.sp,
) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(
        constraints: Constraints,
        text: AnnotatedString,
    ): TextUnit {
        var size = max.value
        while (size > min.value) {
            val layout = performLayout(constraints, text, size.sp)
            if (!layout.hasVisualOverflow && layout.keepsWordsWhole(text.text)) return size.sp
            size -= step.value
        }
        return min
    }
}

/** Whether every line of this layout ends at a word boundary rather than inside a word. */
internal fun TextLayoutResult.keepsWordsWhole(text: String): Boolean =
    (0 until lineCount - 1).all { line ->
        val end = getLineEnd(line)
        end >= text.length || text[end - 1].isWhitespace() || text[end - 1] == '-' || text[end].isWhitespace()
    }

/** Leading, middle and trailing: the outer corners round, the inner ones tuck in. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun connectedShapes(index: Int, count: Int): ToggleButtonShapes = when (index) {
    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
    count - 1 -> ButtonGroupDefaults.connectedTrailingButtonShapes()
    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
}

// ==================== PREVIEWS ====================

@Composable
private fun NimazOptionGroupShowcase() {
    val options = listOf(
        NimazOption("Fasted", Icons.Default.Check, NimazTone.SUCCESS),
        NimazOption("Not fasting", Icons.Default.Clear, NimazTone.NEUTRAL),
        NimazOption("Exempt", Icons.Default.Info, NimazTone.WARNING),
    )
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NimazOptionGroup(options, selectedIndex = null, onSelect = {})
        NimazOptionGroup(options, selectedIndex = 0, onSelect = {})
        NimazOptionGroup(options, selectedIndex = 2, onSelect = {}, enabled = false)
    }
}

@Preview(showBackground = true, widthDp = 360, name = "NimazOptionGroup — Light")
@Composable
private fun NimazOptionGroupLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) { NimazOptionGroupShowcase() }
}

@Preview(
    showBackground = true, widthDp = 360, name = "NimazOptionGroup — Dark",
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
@Composable
private fun NimazOptionGroupDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) { NimazOptionGroupShowcase() }
}
