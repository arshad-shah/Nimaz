package com.arshadshah.nimaz.presentation.components.atoms

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ElevatedAssistChip
import androidx.compose.material3.ElevatedFilterChip
import androidx.compose.material3.ElevatedSuggestionChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.Surface
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.foundation.layout.defaultMinSize
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.theme.NimazTheme

/**
 * Chip style variants
 */
enum class NimazChipStyle {
    ASSIST,
    FILTER,
    INPUT,
    SUGGESTION
}

/**
 * Chip variant for unified NimazChip function
 */
enum class NimazChipVariant {
    FILTER,
    SUGGESTION,
    ASSIST,
    INPUT
}

/**
 * Unified chip component that selects the appropriate chip type based on variant.
 */
@Composable
fun NimazChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    /**
     * Whether a selected chip grows a check mark.
     *
     * False turns a filter chip into a **position indicator**: the background reader's sticky
     * index marks which section is on screen, which is a statement about where you are, not a
     * filter you applied — and a tick claims you chose it.
     */
    showSelectedIcon: Boolean = true,
    variant: NimazChipVariant = NimazChipVariant.FILTER,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null
) {
    when (variant) {
        NimazChipVariant.FILTER -> NimazFilterChip(
            selected = selected,
            showSelectedIcon = showSelectedIcon,
            onClick = onClick,
            label = text,
            modifier = modifier,
            enabled = enabled,
            leadingIcon = leadingIcon,
        )

        NimazChipVariant.SUGGESTION -> NimazSuggestionChip(
            onClick = onClick,
            label = text,
            modifier = modifier,
            enabled = enabled,
            icon = leadingIcon
        )

        NimazChipVariant.ASSIST -> NimazAssistChip(
            onClick = onClick,
            label = text,
            modifier = modifier,
            enabled = enabled,
            leadingIcon = leadingIcon
        )

        NimazChipVariant.INPUT -> NimazInputChip(
            selected = selected,
            onClick = onClick,
            label = text,
            modifier = modifier,
            enabled = enabled,
            leadingIcon = leadingIcon
        )
    }
}

/**
 * Filter chip for selecting categories or filters.
 */
@Composable
fun NimazFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    showSelectedIcon: Boolean = true,
    elevated: Boolean = false,
    shape: Shape = RoundedCornerShape(8.dp)
) {
    val leadingIconContent: (@Composable () -> Unit)? = when {
        showSelectedIcon && selected -> {
            {
                NimazIcon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    size = NimazIconSize.SMALL
                )
            }
        }

        leadingIcon != null -> {
            {
                NimazIcon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    size = NimazIconSize.SMALL
                )
            }
        }

        else -> null
    }

    val colors = NimazFilterChipDefaults.colors()
    if (elevated) {
        ElevatedFilterChip(
            selected = selected,
            onClick = onClick,
            label = { Text(label) },
            modifier = modifier,
            enabled = enabled,
            leadingIcon = leadingIconContent,
            shape = shape,
            colors = FilterChipDefaults.elevatedFilterChipColors(
                labelColor = colors.label,
                selectedContainerColor = colors.selectedContainer,
                selectedLabelColor = colors.selectedLabel,
                selectedLeadingIconColor = colors.selectedLabel,
            ),
        )
    } else {
        FilterChip(
            selected = selected,
            onClick = onClick,
            label = { Text(label) },
            modifier = modifier,
            enabled = enabled,
            leadingIcon = leadingIconContent,
            shape = shape,
            colors = FilterChipDefaults.filterChipColors(
                containerColor = colors.container,
                labelColor = colors.label,
                selectedContainerColor = colors.selectedContainer,
                selectedLabelColor = colors.selectedLabel,
                selectedLeadingIconColor = colors.selectedLabel,
            ),
        )
    }
}

/** The colours a [NimazFilterChip] draws, resolved against the current theme. */
data class NimazFilterChipColors(
    /** An unselected chip's fill — transparent, so the surface under it shows. */
    val container: Color,
    /** An unselected chip's label. */
    val label: Color,
    /** A selected chip's fill. */
    val selectedContainer: Color,
    /** A selected chip's label and check mark. */
    val selectedLabel: Color,
)

/**
 * The filter chip's colour pairing, in one place so it can be held to a contrast floor
 * (`NimazFilterChipContrastTest`). Selected is `secondaryContainer` with `onSecondaryContainer`
 * — Material's own pairing, kept — and the theme is what makes that pairing readable.
 */
object NimazFilterChipDefaults {
    @Composable
    fun colors(): NimazFilterChipColors = NimazFilterChipColors(
        container = Color.Transparent,
        label = MaterialTheme.colorScheme.onSurfaceVariant,
        selectedContainer = MaterialTheme.colorScheme.secondaryContainer,
        selectedLabel = MaterialTheme.colorScheme.onSecondaryContainer,
    )
}

/**
 * Assist chip for actions.
 *
 * [trailingText] is a figure the chip carries beside its label — the verse count on a Topics
 * branch chip — set in the brand colour so a row of chips reads as names *and* sizes.
 * [swatch] replaces the leading icon with a small colour dot, for chips that key into a chart
 * drawn above them (the Themes card's proportion bar).
 * [tonal] fills the chip with `primaryContainer` (content `onPrimaryContainer`) and drops the
 * outline: a status that is also a door, such as the Quran reader's khatam pill in the top bar.
 */
@Composable
fun NimazAssistChip(
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    elevated: Boolean = false,
    shape: Shape = RoundedCornerShape(8.dp),
    trailingText: String? = null,
    swatch: Color? = null,
    tonal: Boolean = false,
) {
    val leadingIconContent: (@Composable () -> Unit)? = when {
        swatch != null -> {
            { Box(Modifier.size(8.dp).background(swatch, CircleShape)) }
        }
        leadingIcon != null -> {
            {
                NimazIcon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    size = NimazIconSize.SMALL,
                    modifier = Modifier.testTag(NimazAssistChipLeadingIconTag),
                )
            }
        }
        else -> null
    }
    val labelContent: @Composable () -> Unit = {
        if (trailingText == null) {
            Text(label)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label)
                Text(
                    text = trailingText,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }

    if (elevated) {
        ElevatedAssistChip(
            onClick = onClick,
            label = labelContent,
            modifier = modifier,
            enabled = enabled,
            leadingIcon = leadingIconContent,
            shape = shape
        )
    } else if (tonal) {
        TonalAssistChip(
            onClick = onClick,
            label = labelContent,
            modifier = modifier,
            enabled = enabled,
            leadingIcon = leadingIconContent,
            shape = shape,
        )
    } else {
        AssistChip(
            onClick = onClick,
            label = labelContent,
            modifier = modifier,
            enabled = enabled,
            leadingIcon = leadingIconContent,
            shape = shape
        )
    }
}

/**
 * The `tonal` [NimazAssistChip]: a `primaryContainer` pill with no outline.
 *
 * Not Material's `AssistChip`, because that pads 8dp before a leading icon and 16dp after the
 * label — the spec for a rectangular chip, and visibly lopsided on a pill: the Quran reader's
 * khatam pill had its progress icon against the left edge and twice the room after "31%". This
 * pads both ends by [TonalChipPadding] and centres icon and label on one line. It keeps what the
 * Material chip gave: 32dp tall, a 48dp touch target, a button role and the disabled alphas.
 */
@Composable
private fun TonalAssistChip(
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    leadingIcon: (@Composable () -> Unit)?,
    shape: Shape,
) {
    val container = MaterialTheme.colorScheme.primaryContainer
    val content = MaterialTheme.colorScheme.onPrimaryContainer
    Surface(
        onClick = onClick,
        modifier = modifier.semantics { role = Role.Button },
        enabled = enabled,
        shape = shape,
        color = if (enabled) container else container.copy(alpha = DisabledContainerAlpha),
        contentColor = if (enabled) content else content.copy(alpha = DisabledContentAlpha),
    ) {
        ProvideTextStyle(MaterialTheme.typography.labelLarge) {
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = TonalChipHeight)
                    .padding(horizontal = TonalChipPadding),
                horizontalArrangement = Arrangement.spacedBy(TonalChipGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                leadingIcon?.invoke()
                label()
            }
        }
    }
}

/** The tonal pill's inset at both ends: the icon from the left, the label from the right. */
private val TonalChipPadding = 12.dp

/** Material's chip height. */
private val TonalChipHeight = 32.dp

/** Between the icon and the label — Material's own chip gap. */
private val TonalChipGap = 8.dp

private const val DisabledContainerAlpha = 0.12f
private const val DisabledContentAlpha = 0.38f

/** The leading icon of a [NimazAssistChip] — tests measure the chip's padding against it. */
const val NimazAssistChipLeadingIconTag = "nimaz_assist_chip_leading_icon"

/**
 * Input chip for user input tags (dismissible).
 */
@Composable
fun NimazInputChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onDismiss: (() -> Unit)? = null,
    leadingIcon: ImageVector? = null,
    avatar: (@Composable () -> Unit)? = null,
    shape: Shape = RoundedCornerShape(8.dp)
) {
    InputChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        modifier = modifier,
        enabled = enabled,
        leadingIcon = leadingIcon?.let { icon ->
            {
                NimazIcon(
                    imageVector = icon,
                    contentDescription = null,
                    size = NimazIconSize.SMALL
                )
            }
        },
        avatar = avatar,
        trailingIcon = onDismiss?.let {
            {
                NimazIcon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.cd_dismiss),
                    size = NimazIconSize.SMALL
                )
            }
        },
        shape = shape
    )
}

/**
 * Suggestion chip for auto-complete or recommendations.
 */
@Composable
fun NimazSuggestionChip(
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    elevated: Boolean = false,
    shape: Shape = RoundedCornerShape(8.dp)
) {
    val iconContent: (@Composable () -> Unit)? = icon?.let {
        {
            NimazIcon(
                imageVector = it,
                contentDescription = null,
                size = NimazIconSize.SMALL
            )
        }
    }

    if (elevated) {
        ElevatedSuggestionChip(
            onClick = onClick,
            label = { Text(label) },
            modifier = modifier,
            enabled = enabled,
            icon = iconContent,
            shape = shape
        )
    } else {
        SuggestionChip(
            onClick = onClick,
            label = { Text(label) },
            modifier = modifier,
            enabled = enabled,
            icon = iconContent,
            shape = shape
        )
    }
}

/**
 * Revelation type chip for Quran (Meccan/Medinan).
 */
@Composable
fun RevelationTypeChip(
    isMeccan: Boolean,
    modifier: Modifier = Modifier
) {
    val (label, color) = if (isMeccan) {
        stringResource(R.string.quran_meccan) to NimazColors.QuranColors.Meccan
    } else {
        stringResource(R.string.quran_medinan) to NimazColors.QuranColors.Medinan
    }

    FilterChip(
        selected = true,
        onClick = { },
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        modifier = modifier,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = color.copy(alpha = 0.2f),
            selectedLabelColor = color
        ),
        shape = RoundedCornerShape(4.dp)
    )
}

// ==================== PREVIEWS ====================

@Preview(showBackground = true, name = "NimazChip Variants")
@Composable
private fun NimazChipVariantsPreview() {
    NimazTheme {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NimazChip(text = "Filter", onClick = {}, variant = NimazChipVariant.FILTER)
            NimazChip(text = "Suggestion", onClick = {}, variant = NimazChipVariant.SUGGESTION)
            NimazChip(text = "Assist", onClick = {}, variant = NimazChipVariant.ASSIST)
            NimazChip(text = "Input", onClick = {}, variant = NimazChipVariant.INPUT)
        }
    }
}

@Preview(showBackground = true, name = "Filter Chips")
@Composable
private fun FilterChipPreview() {
    NimazTheme {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NimazFilterChip(selected = false, onClick = {}, label = "Unselected")
            NimazFilterChip(selected = true, onClick = {}, label = "Selected")
            NimazFilterChip(
                selected = true,
                onClick = {},
                label = "With Icon",
                leadingIcon = Icons.Default.Star,
            )
            NimazFilterChip(selected = false, onClick = {}, label = "Elevated", elevated = true)
        }
    }
}

@Preview(showBackground = true, name = "Assist Chips")
@Composable
private fun AssistChipPreview() {
    NimazTheme {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NimazAssistChip(onClick = {}, label = "Action")
            NimazAssistChip(onClick = {}, label = "With Icon", leadingIcon = Icons.Default.Favorite)
            NimazAssistChip(onClick = {}, label = "Elevated", elevated = true)
        }
    }
}

@Preview(showBackground = true, name = "Input Chips")
@Composable
private fun InputChipPreview() {
    NimazTheme {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NimazInputChip(selected = false, onClick = {}, label = "Tag 1")
            NimazInputChip(selected = true, onClick = {}, label = "Selected Tag")
            NimazInputChip(selected = false, onClick = {}, label = "Dismissible", onDismiss = {})
        }
    }
}

@Preview(showBackground = true, name = "Suggestion Chips")
@Composable
private fun SuggestionChipPreview() {
    NimazTheme {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NimazSuggestionChip(onClick = {}, label = "Suggestion")
            NimazSuggestionChip(onClick = {}, label = "With Icon", icon = Icons.Default.Star)
            NimazSuggestionChip(onClick = {}, label = "Elevated", elevated = true)
        }
    }
}

@Preview(showBackground = true, name = "Revelation Type Chips")
@Composable
private fun RevelationTypeChipPreview() {
    NimazTheme {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RevelationTypeChip(isMeccan = true)
            RevelationTypeChip(isMeccan = false)
        }
    }
}
