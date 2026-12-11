package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconContainerShape
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconType
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconVariant
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconWell
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconWellSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcons
import com.arshadshah.nimaz.presentation.components.atoms.NimazSwitch
import com.arshadshah.nimaz.presentation.theme.NimazTheme

/**
 * A settings row that **opens or shows** something: a title, an optional second line, and a
 * trailing chevron, value or custom slot.
 *
 * A row that **toggles** a setting is the other overload, which takes `checked` and
 * `onCheckedChange` as a non-null pair. They used to be two nullable parameters here, which let a
 * caller pass one without the other — a row that drew a switch nothing could flip, or forced
 * `!!` inside. Two overloads make the half-wired row a compile error instead.
 */
@Composable
fun NimazSettingsItem(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    iconBackground: Color = Color.Unspecified,
    tintIcon: Boolean = false,
    value: String? = null,
    onClick: (() -> Unit)? = null,
    showArrow: Boolean = false,
    enabled: Boolean = true,
    trailingContent: (@Composable () -> Unit)? = null
) {
    SettingsItemRow(
        title = title,
        modifier = modifier,
        subtitle = subtitle,
        icon = icon,
        iconTint = iconTint,
        iconBackground = iconBackground,
        tintIcon = tintIcon,
        value = value,
        toggle = null,
        onClick = onClick,
        showArrow = showArrow,
        enabled = enabled,
        trailingContent = trailingContent,
    )
}

/**
 * A settings row that **toggles** a setting: the whole row is one switch control.
 *
 * @param checked the switch's current state.
 * @param onCheckedChange called with the new state when the row is tapped.
 */
@Composable
fun NimazSettingsItem(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    iconBackground: Color = Color.Unspecified,
    tintIcon: Boolean = false,
    value: String? = null,
    enabled: Boolean = true,
) {
    SettingsItemRow(
        title = title,
        modifier = modifier,
        subtitle = subtitle,
        icon = icon,
        iconTint = iconTint,
        iconBackground = iconBackground,
        tintIcon = tintIcon,
        value = value,
        toggle = SettingsToggle(checked, onCheckedChange),
        onClick = null,
        showArrow = false,
        enabled = enabled,
        trailingContent = null,
    )
}

/** A switch row's state and callback — always both, never one. */
private class SettingsToggle(val checked: Boolean, val onCheckedChange: (Boolean) -> Unit)

@Composable
private fun SettingsItemRow(
    title: String,
    modifier: Modifier,
    subtitle: String?,
    icon: ImageVector?,
    iconTint: Color,
    iconBackground: Color,
    tintIcon: Boolean,
    value: String?,
    toggle: SettingsToggle?,
    onClick: (() -> Unit)?,
    showArrow: Boolean,
    enabled: Boolean,
    trailingContent: (@Composable () -> Unit)?,
) {
    // A switch row is ONE control: the row carries `toggleable` with `Role.Switch`, so TalkBack
    // says "Haptic feedback, switch, on" and the whole row flips it. It used to be a plain
    // `clickable` row ("double-tap to activate", never on or off) with a mute switch drawn
    // inside. `enabled = false` reaches the semantics too, so a disabled row cannot be toggled.
    val clickModifier = when {
        toggle != null -> Modifier.toggleable(
            value = toggle.checked,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = toggle.onCheckedChange,
        )
        !enabled -> Modifier
        onClick != null -> Modifier.clickable(onClick = onClick)
        else -> Modifier
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else NimazMenuDefaults.DisabledContentAlpha)
            .then(clickModifier)
            .heightIn(min = NimazMenuDefaults.RowMinHeight)
            // The same geometry as NimazMenuItem — the two share cards (D5).
            .padding(
                horizontal = NimazMenuDefaults.RowHorizontalPadding,
                vertical = NimazMenuDefaults.RowVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            if (iconBackground != Color.Unspecified) {
                // A caller-chosen well colour: same 40dp well, same corner, its own fill.
                NimazIcon(
                    imageVector = icon,
                    contentDescription = null,
                    type = NimazIconType.CONTAINED,
                    containerShape = NimazIconContainerShape.ROUNDED_SQUARE,
                    tint = if (tintIcon) iconTint else MaterialTheme.colorScheme.onPrimaryContainer,
                    containerColor = iconBackground,
                    containerSize = NimazMenuDefaults.IconWellSize,
                    iconSize = NimazIconWellSize.STANDARD.icon,
                    cornerRadius = NimazMenuDefaults.IconWellSize / 3,
                )
            } else {
                // The same well NimazMenuItem draws: its default hue unless the caller tints it.
                NimazIconWell(
                    icon,
                    contentDescription = null,
                    color = if (tintIcon) iconTint else MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Spacer(modifier = Modifier.width(NimazMenuDefaults.IconTextGap))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            val displaySubtitle = subtitle ?: value
            if (displaySubtitle != null) {
                Text(
                    text = displaySubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // `value` alone is the second line (above). When a caller supplies *both*, it means
        // two different things — a description and the current setting — so the value moves
        // to the trailing slot instead of being dropped on the floor, which is what
        // `subtitle ?: value` used to do: the Quran settings translation row passed
        // `value = translator` and only ever rendered the language.
        if (subtitle != null && value != null) {
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        when {
            trailingContent != null -> trailingContent()
            toggle != null -> {
                // The enclosing Row is the toggleable control, so the switch is drawing only:
                // no click of its own and no semantics of its own (one node, not two).
                NimazSwitch(
                    checked = toggle.checked,
                    onCheckedChange = null,
                    enabled = enabled,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }

            showArrow || onClick != null -> {
                // Same glyph, same tint, same 18dp as NimazMenuItem's trailing chevron. It used
                // to be a 20dp chevron at half opacity here and an 18dp one at full
                // `onSurfaceVariant` there, so the identical affordance on the Settings list and
                // the More list did not read as identical.
                NimazIcon(
                    imageVector = NimazIcons.Forward,
                    contentDescription = null,
                    variant = NimazIconVariant.MUTED,
                    iconSize = 18.dp
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 400, name = "NimazSettingsItem - Navigation")
@Composable
private fun NimazSettingsItemNavPreview() {
    NimazTheme {
        NimazSettingsItem(
            title = "Calculation Method",
            subtitle = "Prayer time calculation settings",
            icon = Icons.Default.Notifications,
            iconTint = MaterialTheme.colorScheme.primary,
            iconBackground = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
            onClick = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 400, name = "NimazSettingsItem - Toggle")
@Composable
private fun NimazSettingsItemTogglePreview() {
    NimazTheme {
        Column {
            NimazSettingsItem(
                title = "Haptic Feedback",
                subtitle = "Vibration on interactions",
                checked = true,
                onCheckedChange = {}
            )
            NimazSettingsItem(
                title = "Haptic Feedback",
                subtitle = "Vibration on interactions",
                checked = false,
                onCheckedChange = {}
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 400, name = "NimazSettingsItem - With Value")
@Composable
private fun NimazSettingsItemValuePreview() {
    NimazTheme {
        NimazSettingsItem(
            title = "High Latitude Method",
            value = "Middle of the Night",
            onClick = {}
        )
    }
}
