package com.arshadshah.nimaz.presentation.components.molecules

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardLevel
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconContainerShape
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconType
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcons
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode

/**
 * The app's anchored menu system and its select field, in one place. Zero raw Material
 * `DropdownMenu` at call sites:
 *
 * - [NimazDropdownMenu] — a bare anchored menu, on the one [NimazDropdownDefaults] popover
 *   surface.
 * - [NimazDropdownRow] — an **action** row in a menu (share, archive, delete).
 * - [NimazDropdownChoiceRow] in a [NimazDropdownChoiceList] — a **pick-one** row in a menu (a
 *   filter, a sort order): a compact [NimazChoiceCard], the same look as every other pick-one
 *   list in the app.
 * - [NimazDropdownField] — a form field showing the current value that opens a
 *   [com.arshadshah.nimaz.presentation.components.organisms.NimazListPicker] sheet of choice
 *   cards. It is no longer a dropdown: the anchored menu it used to open was a sixth way of
 *   showing a choice, and could not carry a subtitle or a sample at a large font size.
 */

/**
 * Shared surface tokens for every anchored Nimaz menu. Centralising them is what makes the
 * field popup and the action menu read as one component: a rounded `surface` card lifted by
 * **tonal** elevation with only a hair of shadow and a faint outline — the app's popover
 * language, not Material's heavy drop-shadow menu.
 */
object NimazDropdownDefaults {
    /** Corner radius of the popup card — matches `NimazCard`'s soft 16dp. */
    val MenuShape: Shape = RoundedCornerShape(16.dp)

    /** Tonal lift that gives the popup its elevation tint (no harsh shadow). */
    val MenuTonalElevation: Dp = 3.dp

    /** A whisper of shadow purely to separate the popup from content beneath it. */
    val MenuShadowElevation: Dp = 3.dp

    /** Popup card fill. */
    val menuContainerColor: Color
        @Composable get() = MaterialTheme.colorScheme.surface

    /** Faint hairline so the card edge reads on same-colour backgrounds. */
    val menuBorder: BorderStroke
        @Composable get() = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)

    /** A menu of choice cards is never narrower than this, so "All" is not a sliver. */
    val ChoiceMenuMinWidth: Dp = 200.dp
}

/**
 * A single option in a [NimazDropdownField]. Generic over the underlying value type so
 * callers stay type-safe.
 *
 * - [value]: what gets reported back through `onSelected`.
 * - [label]: the visible option text.
 * - [description]: optional secondary line beneath the label.
 * - [leadingIcon]: optional icon shown before the label.
 * - [textFontFamily]: optional typeface for the label — handy for font pickers where each
 *   option should render in the font it represents.
 */
data class NimazDropdownItem<T>(
    val value: T,
    val label: String,
    val description: String? = null,
    val leadingIcon: ImageVector? = null,
    val textFontFamily: FontFamily? = null,
)

/**
 * An **action** row inside a [NimazDropdownMenu] — the design-system replacement for Material's
 * stock `DropdownMenuItem`. Pass [destructive] = true to tint an irreversible command (delete,
 * reset, …) with the error colour.
 *
 * A row that picks one of several values (a filter, a sort order) is a [NimazDropdownChoiceRow]
 * instead: this row used to take a `selected` flag and fill with `primaryContainer`, which was
 * one of the six looks a chosen item had before the stacked choice card.
 *
 * @param text the row label.
 * @param onClick invoked on tap; the caller closes the menu.
 * @param leadingIcon optional icon shown before the label.
 * @param description optional secondary line beneath the label.
 * @param textFontFamily optional typeface for the label (font pickers).
 * @param destructive tints an unselected action row with the error colour.
 * @param enabled when false the row is dimmed and ignores taps.
 */
@Composable
fun NimazDropdownRow(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    description: String? = null,
    textFontFamily: FontFamily? = null,
    destructive: Boolean = false,
    enabled: Boolean = true,
) {
    val contentColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        destructive -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    // Plain (enabled, non-destructive) icons sit muted; destructive/disabled icons share the
    // row's content colour.
    val iconTint = when {
        !enabled || destructive -> contentColor
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 3.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            NimazIcon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = iconTint,
                size = NimazIconSize.MEDIUM
            )
            Spacer(modifier = Modifier.width(12.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                fontFamily = textFontFamily,
                fontWeight = FontWeight.Normal,
                color = contentColor
            )
            if (!description.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * The stack of [NimazDropdownChoiceRow]s inside a [NimazDropdownMenu]: a [NimazChoiceList], inset
 * from the menu's edge so the cards' outlines clear it, and a selectable group so TalkBack reads
 * "Newest first, selected, 1 of 2".
 */
@Composable
fun <T> NimazDropdownChoiceList(
    items: List<T>,
    modifier: Modifier = Modifier,
    itemContent: @Composable (T) -> Unit,
) {
    NimazChoiceList(
        items = items,
        modifier = modifier
            .widthIn(min = NimazDropdownDefaults.ChoiceMenuMinWidth)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        itemContent = itemContent,
    )
}

/**
 * A **pick-one** row inside a [NimazDropdownMenu] — a filter, a sort order, a view mode. A
 * compact [NimazChoiceCard]: the same card, edge and mark as every other pick-one list in the
 * app, with tighter padding. Place them in a [NimazDropdownChoiceList].
 *
 * @param onClick invoked on tap; the caller closes the menu.
 */
@Composable
fun NimazDropdownChoiceRow(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
) {
    NimazChoiceCard(
        title = text,
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        subtitle = description,
        icon = leadingIcon,
        enabled = enabled,
        // The menu is `surface` lifted by tonal elevation; a BASE card would sit darker than it.
        level = NimazCardLevel.RAISED,
        compact = true,
    )
}

/**
 * An app-styled anchored menu for **action / overflow** commands (an icon-triggered list of
 * [NimazDropdownRow]s), as opposed to a single-select value field — for that use
 * [NimazDropdownField].
 *
 * A thin wrapper over Material's [DropdownMenu] (so it keeps correct anchoring, tap-outside /
 * back-press dismissal and edge-collision flipping) that swaps the bare Material surface for
 * the shared [NimazDropdownDefaults] popover.
 *
 * @param expanded whether the menu is open.
 * @param onDismissRequest called when the user taps outside or presses back.
 * @param offset shifts the popup from its anchor (passed straight to [DropdownMenu]).
 * @param content the menu rows — typically [NimazDropdownRow]s.
 */
@Composable
fun NimazDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(0.dp, 0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        offset = offset,
        shape = NimazDropdownDefaults.MenuShape,
        containerColor = NimazDropdownDefaults.menuContainerColor,
        tonalElevation = NimazDropdownDefaults.MenuTonalElevation,
        shadowElevation = NimazDropdownDefaults.MenuShadowElevation,
        border = NimazDropdownDefaults.menuBorder,
        content = content,
    )
}

/**
 * A form field that shows the current value and opens a
 * [com.arshadshah.nimaz.presentation.components.organisms.NimazListPicker] sheet of stacked
 * choice cards to change it — the design-system replacement for Material's
 * `ExposedDropdownMenuBox`.
 *
 * It used to drop an anchored menu of filled rows. That menu was its own way of showing a choice
 * (a teal pill with a round tick), and it could not show a subtitle comfortably or a sample at a
 * large font size; the sheet is the same picker every other pick-one setting opens. The name
 * stays because the field still *looks* like one: a filled box with the value and a chevron.
 *
 * Drawn on the shared [NimazFieldShell], so the field, [NimazTextField] and [NimazAmountInput]
 * cannot drift apart. The border goes primary while the sheet is open.
 *
 * @param items the selectable options, type-safe over [T].
 * @param selected the currently selected value, or null when nothing is chosen.
 * @param onSelected called with the chosen value; the sheet closes automatically.
 * @param label optional caption rendered above the field, and the sheet's title.
 * @param placeholder shown in the field when [selected] is null, and the sheet's title when
 *   there is no [label].
 * @param helper optional always-visible line beneath the field.
 * @param error a message (not a boolean) shown in place of [helper], outlining the field in red.
 * @param enabled when false the field is dimmed and ignores taps.
 */
@Composable
fun <T> NimazDropdownField(
    items: List<NimazDropdownItem<T>>,
    selected: T?,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = "Select",
    helper: String? = null,
    error: String? = null,
    required: Boolean = false,
    enabled: Boolean = true,
) {
    var open by remember { mutableStateOf(false) }

    val selectedItem = items.firstOrNull { it.value == selected }
    val isEmpty = selectedItem == null

    // The chevron well is the family's one piece of character, and it stays: a 26dp circle at
    // 12% primary that fills solid while the sheet is open.
    val chevronCircleColor = if (open) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
    val chevronTint = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
        open -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.primary
    }

    NimazFieldShell(
        modifier = modifier,
        label = label,
        required = required,
        helper = helper,
        error = error,
        // A select field has no caret, so "the sheet is open" is what focus means here.
        focused = open,
        enabled = enabled,
        onClick = { open = true },
    ) {
        if (selectedItem?.leadingIcon != null) {
            NimazIcon(
                imageVector = selectedItem.leadingIcon,
                contentDescription = null,
                type = NimazIconType.CONTAINED,
                containerShape = NimazIconContainerShape.ROUNDED_SQUARE,
                tint = MaterialTheme.colorScheme.primary,
                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                containerSize = 32.dp,
                iconSize = 18.dp,
                cornerRadius = 9.dp,
            )
            Spacer(modifier = Modifier.width(12.dp))
        }
        Text(
            text = selectedItem?.label ?: placeholder,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            fontFamily = selectedItem?.textFontFamily,
            color = if (isEmpty) MaterialTheme.colorScheme.onSurfaceVariant
            else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(chevronCircleColor),
            contentAlignment = Alignment.Center
        ) {
            NimazIcon(
                imageVector = NimazIcons.Expand,
                contentDescription = null,
                tint = chevronTint,
                iconSize = 16.dp,
            )
        }
    }

    if (open) {
        com.arshadshah.nimaz.presentation.components.organisms.NimazListPicker(
            title = label ?: placeholder,
            items = items.map { item ->
                com.arshadshah.nimaz.presentation.components.organisms.NimazPickerItem(
                    value = item.value,
                    title = item.label,
                    description = item.description,
                    icon = item.leadingIcon,
                    titleFontFamily = item.textFontFamily,
                )
            },
            selected = selected,
            onSelected = onSelected,
            onDismiss = { open = false },
        )
    }
}

// ──── Previews ───────────────────────────────────────────────────────────────

@Composable
private fun PreviewLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
    )
}

/** Every [NimazDropdownRow] flavour: description, leading icon, action, destructive, disabled. */
@Composable
private fun NimazDropdownRowShowcase() {
    Column {
        NimazDropdownRow(text = "Amiri", onClick = {})
        NimazDropdownRow(
            text = "Scheherazade New",
            description = "Classic naskh typeface",
            onClick = {}
        )
        NimazDropdownRow(
            text = "Standard",
            leadingIcon = Icons.Default.WbSunny,
            onClick = {}
        )
        NimazDropdownRow(text = "Share", leadingIcon = Icons.Filled.Share, onClick = {})
        NimazDropdownRow(
            text = "Reset Journey",
            leadingIcon = Icons.Filled.RestartAlt,
            destructive = true,
            onClick = {}
        )
        NimazDropdownRow(text = "Unavailable", enabled = false, onClick = {})
    }
}

/** A faux open menu — the real popup can't render in an isolated preview, so the rows are
 *  shown on a [NimazDropdownDefaults] surface to represent the dropped menu. */
@Composable
private fun NimazDropdownMenuShowcase() {
    Surface(
        shape = NimazDropdownDefaults.MenuShape,
        color = NimazDropdownDefaults.menuContainerColor,
        tonalElevation = NimazDropdownDefaults.MenuTonalElevation,
        border = NimazDropdownDefaults.menuBorder,
        modifier = Modifier.width(260.dp)
    ) {
        Column(modifier = Modifier.padding(vertical = 8.dp)) {
            NimazDropdownChoiceList(items = listOf("Standard", "Hanafi")) { name ->
                NimazDropdownChoiceRow(text = name, selected = name == "Standard", onClick = {})
            }
        }
    }
}

/** [NimazDropdownField] in each state: resting (selected), leading icon, placeholder, disabled. */
@Composable
private fun NimazDropdownFieldShowcase() {
    val fonts = listOf(
        NimazDropdownItem("amiri", "Amiri"),
        NimazDropdownItem("scheherazade", "Scheherazade New"),
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NimazDropdownField(
            label = "Arabic Font",
            items = fonts,
            selected = "amiri",
            onSelected = {})
        NimazDropdownField(
            label = "Asr Calculation",
            items = listOf(
                NimazDropdownItem("standard", "Standard", leadingIcon = Icons.Default.WbSunny),
                NimazDropdownItem("hanafi", "Hanafi"),
            ),
            selected = "standard",
            onSelected = {},
        )
        NimazDropdownField(
            label = "Exemption Reason",
            items = fonts,
            selected = null,
            placeholder = "Select reason",
            onSelected = {},
        )
        NimazDropdownField(
            label = "High Latitude Rule",
            items = fonts,
            selected = "amiri",
            enabled = false,
            onSelected = {},
        )
    }
}

@Composable
private fun NimazDropdownShowcase() {
    Column(modifier = Modifier.padding(16.dp)) {
        PreviewLabel("Field — resting · leading icon · placeholder · disabled")
        NimazDropdownFieldShowcase()
        PreviewLabel("Menu (open) — choice rows")
        NimazDropdownMenuShowcase()
        PreviewLabel("Rows — every flavour")
        NimazDropdownRowShowcase()
    }
}

@Preview(showBackground = true, widthDp = 360, name = "NimazDropdown — Light")
@Composable
private fun NimazDropdownLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) { NimazDropdownShowcase() }
}

@Preview(
    showBackground = true, widthDp = 360, name = "NimazDropdown — Dark",
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
@Composable
private fun NimazDropdownDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) { NimazDropdownShowcase() }
}
