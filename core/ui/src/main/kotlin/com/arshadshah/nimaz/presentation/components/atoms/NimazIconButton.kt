package com.arshadshah.nimaz.presentation.components.atoms

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.presentation.theme.NimazTheme

/**
 * Icon button style variants
 */
enum class NimazIconButtonStyle {
    STANDARD,
    FILLED,
    FILLED_TONAL,
    OUTLINED
}

/**
 * Icon button size presets
 */
enum class NimazIconButtonSize(val containerSize: Dp, val iconSize: Dp) {
    SMALL(32.dp, 18.dp),
    MEDIUM(40.dp, 24.dp),
    LARGE(48.dp, 28.dp),
    EXTRA_LARGE(56.dp, 32.dp)
}

/**
 * Primary icon button component for Nimaz app with multiple styles.
 *
 * Every size draws at its own [NimazIconButtonSize.containerSize] but **lays out and takes taps
 * over at least 48dp** (U15): a SMALL or MEDIUM button is centred in a 48dp target, so swapping a
 * raw `IconButton` for this one never shrinks what a thumb can hit.
 */
@Composable
fun NimazIconButton(
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    style: NimazIconButtonStyle = NimazIconButtonStyle.STANDARD,
    size: NimazIconButtonSize = NimazIconButtonSize.MEDIUM,
    enabled: Boolean = true,
    colors: IconButtonColors? = null,
    /**
     * Observes the button's presses. The number stepper reads it to repeat while a +/- is held;
     * leave it null otherwise.
     */
    interactionSource: MutableInteractionSource? = null,
) {
    when (style) {
        NimazIconButtonStyle.STANDARD -> {
            IconButton(
                onClick = onClick,
                modifier = modifier.touchTarget().size(size.containerSize),
                enabled = enabled,
                colors = colors ?: IconButtonDefaults.iconButtonColors(),
                interactionSource = interactionSource,
            ) {
                NimazIcon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    iconSize = size.iconSize
                )
            }
        }

        NimazIconButtonStyle.FILLED -> {
            FilledIconButton(
                onClick = onClick,
                modifier = modifier.touchTarget().size(size.containerSize),
                enabled = enabled,
                colors = colors ?: IconButtonDefaults.filledIconButtonColors(),
                interactionSource = interactionSource,
            ) {
                NimazIcon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    iconSize = size.iconSize
                )
            }
        }

        NimazIconButtonStyle.FILLED_TONAL -> {
            FilledTonalIconButton(
                onClick = onClick,
                modifier = modifier.touchTarget().size(size.containerSize),
                enabled = enabled,
                colors = colors ?: IconButtonDefaults.filledTonalIconButtonColors(),
                interactionSource = interactionSource,
            ) {
                NimazIcon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    iconSize = size.iconSize
                )
            }
        }

        NimazIconButtonStyle.OUTLINED -> {
            OutlinedIconButton(
                onClick = onClick,
                modifier = modifier.touchTarget().size(size.containerSize),
                enabled = enabled,
                colors = colors ?: IconButtonDefaults.outlinedIconButtonColors(),
                interactionSource = interactionSource,
            ) {
                NimazIcon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    iconSize = size.iconSize
                )
            }
        }
    }
}


// ==================== PREVIEWS ====================

@Preview(showBackground = true, name = "Icon Button Styles")
@Composable
private fun IconButtonStylesPreview() {
    NimazTheme {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NimazIconButton(Icons.Default.Star, onClick = {}, style = NimazIconButtonStyle.STANDARD)
            NimazIconButton(Icons.Default.Star, onClick = {}, style = NimazIconButtonStyle.FILLED)
            NimazIconButton(
                Icons.Default.Star,
                onClick = {},
                style = NimazIconButtonStyle.FILLED_TONAL
            )
            NimazIconButton(Icons.Default.Star, onClick = {}, style = NimazIconButtonStyle.OUTLINED)
        }
    }
}

@Preview(showBackground = true, name = "Icon Button Sizes")
@Composable
private fun IconButtonSizesPreview() {
    NimazTheme {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NimazIconButton(
                Icons.Default.Star,
                onClick = {},
                size = NimazIconButtonSize.SMALL,
                style = NimazIconButtonStyle.FILLED
            )
            NimazIconButton(
                Icons.Default.Star,
                onClick = {},
                size = NimazIconButtonSize.MEDIUM,
                style = NimazIconButtonStyle.FILLED
            )
            NimazIconButton(
                Icons.Default.Star,
                onClick = {},
                size = NimazIconButtonSize.LARGE,
                style = NimazIconButtonStyle.FILLED
            )
            NimazIconButton(
                Icons.Default.Star,
                onClick = {},
                size = NimazIconButtonSize.EXTRA_LARGE,
                style = NimazIconButtonStyle.FILLED
            )
        }
    }
}

/**
 * At least 48dp in each direction, enforced regardless of
 * `LocalMinimumInteractiveComponentSize` (which a parent may switch off), with the visual button
 * centred inside it.
 */
private fun Modifier.touchTarget(): Modifier = this
    .defaultMinSize(minWidth = NimazIconButtonDefaults.MinTouchTarget, minHeight = NimazIconButtonDefaults.MinTouchTarget)
    .wrapContentSize(Alignment.Center)

/** Measurements shared by every [NimazIconButton]. */
object NimazIconButtonDefaults {
    /** Android's minimum touch target; every icon button lays out at least this big. */
    val MinTouchTarget: Dp = 48.dp
}
