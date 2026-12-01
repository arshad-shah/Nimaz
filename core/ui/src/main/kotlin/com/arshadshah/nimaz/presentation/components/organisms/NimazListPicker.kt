package com.arshadshah.nimaz.presentation.components.organisms

import android.content.res.Configuration
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.components.atoms.NimazButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardLevel
import com.arshadshah.nimaz.presentation.components.atoms.NimazButtonVariant
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButtonSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconVariant
import com.arshadshah.nimaz.presentation.components.molecules.NimazBottomSheet
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuDivider
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuGroup
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuItem
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuSelectionStyle
import com.arshadshah.nimaz.presentation.components.molecules.NimazSheetFooterButtons
import com.arshadshah.nimaz.presentation.theme.NimazTheme

/**
 * A single row in a [NimazListPicker]. Generic over the underlying value
 * type so callers stay type-safe.
 *
 * - [icon]: optional leading icon (region flag, reciter avatar etc.).
 *   Pass null to reserve no leading space; the title left-aligns.
 * - [group]: optional section label. Items with the same group appear in one
 *   grouped card under that label, in insertion order. Items with a null group
 *   render first, in a card of their own with no label.
 */
data class NimazPickerItem<T>(
    val value: T,
    val title: String,
    val description: String? = null,
    val icon: ImageVector? = null,
    val iconTint: Color? = null,
    val group: String? = null,
)

/**
 * A type-safe, searchable selection sheet. Use this anywhere the user picks
 * one option from a list (calculation method, reciter, translator, language,
 * etc.). Presented as a modal bottom sheet ([NimazBottomSheet]) — thumb-reachable,
 * swipe-dismissible, and less boxed-in than a dialog.
 *
 * **The options are one grouped list**: a [NimazMenuGroup] per section, rows separated by
 * [NimazMenuDivider], each row a [NimazMenuItem] in the radio role with the
 * [NimazMenuSelectionStyle.CHECK] look — the chosen row's name in the accent and a tick at its
 * end, and no filled block, which used to hide the very values ([trailingContent]) a reader
 * compares rows by.
 *
 * Defaults are tuned for the common case (single-select, auto-dismiss):
 * tapping an item calls [onSelected] and [onDismiss] together. Override
 * [autoDismiss] to require an explicit Confirm tap (rendered in the sheet footer) — the adhan
 * voice picker does, because a reader auditions several voices before settling on one.
 *
 * - [searchable]: shows a search bar that filters items by title +
 *   description (case-insensitive substring). Auto-enabled when the list has
 *   ≥ 8 items; pass true/false to override.
 * - The search stays pinned while the list scrolls inside the sheet.
 * - On open the chosen row is brought into view, so the reader sees where they are.
 * - [trailingContent]: optional per-row content at the end of the row, before the tick — today's
 *   time under each option, or an adhan preview button. It lives on the picker rather than on
 *   [NimazPickerItem] deliberately: the item stays pure data (so equality and the list keys are
 *   unaffected), and state that changes while the sheet is open — which voice is currently
 *   playing — stays with the caller. The row itself is the selection target, so anything
 *   interactive here handles its own taps.
 * - [intro]: one or two lines under the title saying what the choice is.
 * - [explainer]: the longer explanation — an illustration and its text — behind a "How it works"
 *   link that opens it in a sheet of its own, so the options start near the top.
 * - [onCancel]: with [autoDismiss] off every tap already applies, so a Cancel that only closes the
 *   sheet would keep a choice the reader backed out of. Pass this to restore the original value;
 *   it defaults to [onDismiss].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> NimazListPicker(
    title: String,
    items: List<NimazPickerItem<T>>,
    selected: T?,
    onSelected: (T) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    searchable: Boolean = items.size >= 8,
    autoDismiss: Boolean = true,
    confirmText: String = stringResource(R.string.done),
    cancelText: String = stringResource(R.string.cancel),
    searchPlaceholder: String = stringResource(R.string.search),
    emptySearchText: String = stringResource(R.string.picker_no_matches),
    trailingContent: (@Composable (NimazPickerItem<T>) -> Unit)? = null,
    intro: String? = null,
    explainer: (@Composable ColumnScope.() -> Unit)? = null,
    onCancel: () -> Unit = onDismiss,
) {
    var query by remember { mutableStateOf("") }
    var showExplainer by rememberSaveable { mutableStateOf(false) }

    // Filter items reactively against the search query. Description is part
    // of the search corpus because users often remember a method by where
    // it's used ("Karachi" vs "Used in Pakistan") rather than its name.
    val filtered by remember(items, query) {
        derivedStateOf {
            if (query.isBlank()) items
            else items.filter { item ->
                item.title.contains(query, ignoreCase = true) ||
                        (item.description?.contains(query, ignoreCase = true) ?: false)
            }
        }
    }

    // Unlabelled items first, then each labelled section in the order it first appears.
    val sections by remember(filtered) {
        derivedStateOf {
            val byGroup = filtered.groupBy { it.group }
            listOfNotNull(byGroup[null]?.let { null to it }) +
                byGroup.filterKeys { it != null }.toList()
        }
    }

    NimazBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        // An explicit Done/Cancel makes the sheet taller than its half-open height; opening
        // half-way would leave the footer off-screen.
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = !autoDismiss),
        title = title,
        onClose = onDismiss,
        scrollable = false,
        contentPadding = PaddingValues(horizontal = 16.dp),
        footer = if (autoDismiss) null else {
            {
                NimazSheetFooterButtons(
                    primaryText = confirmText,
                    onPrimary = onDismiss,
                    secondaryText = cancelText,
                    onSecondary = onCancel
                )
            }
        }
    ) {
        if (intro != null) {
            Text(
                text = intro,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (explainer != null) {
            NimazButton(
                text = stringResource(R.string.picker_how_it_works),
                onClick = { showExplainer = true },
                variant = NimazButtonVariant.TEXT,
                leadingIcon = Icons.Outlined.Info,
            )
        } else if (intro != null) {
            Spacer(modifier = Modifier.height(8.dp))
        }
        if (searchable) {
            NimazSearchBar(
                query = query,
                onQueryChange = { query = it },
                modifier = Modifier.padding(bottom = 4.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
        }

        if (filtered.isEmpty()) {
            EmptyState(
                text = emptySearchText,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 40.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier.heightIn(max = 480.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                sections.forEach { (group, groupItems) ->
                    if (group != null) {
                        item(key = "__label_$group") { SectionLabel(text = group) }
                    }
                    item(key = "__group_${group.orEmpty()}") {
                        // One inset rule for the whole card: a divider starts where the text
                        // does only when the rows have an icon column to clear.
                        val inset = groupItems.any { it.icon != null }
                        // RAISED: the sheet is `surface`, and a BASE group would vanish into it.
                        NimazMenuGroup(level = NimazCardLevel.RAISED) {
                            groupItems.forEachIndexed { index, item ->
                                if (index > 0) NimazMenuDivider(inset = inset)
                                PickerRow(
                                    item = item,
                                    isSelected = item.value == selected,
                                    onClick = {
                                        onSelected(item.value)
                                        if (autoDismiss) onDismiss()
                                    },
                                    trailingContent = trailingContent,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showExplainer && explainer != null) {
        NimazBottomSheet(
            onDismissRequest = { showExplainer = false },
            title = title,
            onClose = { showExplainer = false },
        ) {
            explainer()
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun <T> PickerRow(
    item: NimazPickerItem<T>,
    isSelected: Boolean,
    onClick: () -> Unit,
    trailingContent: (@Composable (NimazPickerItem<T>) -> Unit)? = null,
) {
    // The chosen row asks its list to scroll it into view once, so a sheet opened on the tenth
    // of eleven methods shows that method rather than the first screenful.
    val requester = remember { BringIntoViewRequester() }
    if (isSelected) {
        LaunchedEffect(Unit) { requester.bringIntoView() }
    }
    NimazMenuItem(
        title = item.title,
        onClick = onClick,
        modifier = Modifier.bringIntoViewRequester(requester),
        subtitle = item.description?.takeIf { it.isNotBlank() },
        icon = item.icon,
        iconTint = item.iconTint ?: MaterialTheme.colorScheme.primary,
        trailingIcon = null,
        trailing = trailingContent?.let { content -> { content(item) } },
        selected = isSelected,
        selectionRole = Role.RadioButton,
        selectionStyle = NimazMenuSelectionStyle.CHECK,
    )
}

/** The label above a section's card — "Today in Dublin", say. */
@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp)
    )
}


@Composable
private fun EmptyState(text: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            NimazIcon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                variant = NimazIconVariant.MUTED,
                iconSize = 28.dp
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ──── Previews ───────────────────────────────────────────────────────────────

private enum class CalcSample { MWL, EGYPT, KARACHI, UMM_AL_QURA, DUBAI, ISNA, KUWAIT, QATAR, SINGAPORE, TURKEY, MOON_SIGHTING }

@Preview(
    showBackground = true,
    widthDp = 412,
    heightDp = 700,
    name = "1. Searchable, with description"
)
@Composable
private fun NimazListPicker_Searchable_Preview() {
    NimazTheme {
        val items = listOf(
            NimazPickerItem(
                CalcSample.MWL,
                "Muslim World League",
                "Europe, Far East, parts of the US"
            ),
            NimazPickerItem(CalcSample.EGYPT, "Egyptian", "Africa, Syria, Lebanon, Malaysia"),
            NimazPickerItem(
                CalcSample.KARACHI,
                "Karachi",
                "Pakistan, Bangladesh, India, Afghanistan"
            ),
            NimazPickerItem(CalcSample.UMM_AL_QURA, "Umm al-Qura", "Arabian Peninsula"),
            NimazPickerItem(CalcSample.DUBAI, "Dubai", "UAE"),
            NimazPickerItem(CalcSample.ISNA, "ISNA (North America)", "US and Canada"),
            NimazPickerItem(CalcSample.KUWAIT, "Kuwait", "Kuwait"),
            NimazPickerItem(CalcSample.QATAR, "Qatar", "Qatar"),
            NimazPickerItem(CalcSample.SINGAPORE, "Singapore", "Singapore, Malaysia, Indonesia"),
            NimazPickerItem(CalcSample.TURKEY, "Turkey", "Turkey and Central Asia"),
            NimazPickerItem(
                CalcSample.MOON_SIGHTING,
                "Moon Sighting Committee",
                "UK, parts of Europe"
            ),
        )
        NimazListPicker(
            title = "Calculation Method",
            items = items,
            selected = CalcSample.KARACHI,
            onSelected = {},
            onDismiss = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 500, name = "2. Short list with icons")
@Composable
private fun NimazListPicker_WithIcons_Preview() {
    NimazTheme {
        val items = listOf(
            NimazPickerItem(
                value = "standard",
                title = "Standard",
                description = "Shafi'i, Maliki, Hanbali — shadow equals object length",
                icon = Icons.Default.WbSunny,
            ),
            NimazPickerItem(
                value = "hanafi",
                title = "Hanafi",
                description = "Shadow equals twice object length",
                icon = Icons.Default.Schedule,
            ),
        )
        NimazListPicker(
            title = "Asr Calculation",
            items = items,
            selected = "standard",
            onSelected = {},
            onDismiss = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 700, name = "3. Grouped (by region)")
@Composable
private fun NimazListPicker_Grouped_Preview() {
    NimazTheme {
        val items = listOf(
            NimazPickerItem(
                CalcSample.EGYPT,
                "Egyptian",
                "General Authority of Survey",
                group = "Africa & Middle East"
            ),
            NimazPickerItem(
                CalcSample.UMM_AL_QURA,
                "Umm al-Qura",
                "Saudi Arabia",
                group = "Africa & Middle East"
            ),
            NimazPickerItem(CalcSample.DUBAI, "Dubai", "UAE", group = "Africa & Middle East"),
            NimazPickerItem(CalcSample.KUWAIT, "Kuwait", "Kuwait", group = "Africa & Middle East"),
            NimazPickerItem(CalcSample.QATAR, "Qatar", "Qatar", group = "Africa & Middle East"),
            NimazPickerItem(
                CalcSample.KARACHI,
                "Karachi",
                "Pakistan, Bangladesh",
                group = "South Asia"
            ),
            NimazPickerItem(
                CalcSample.SINGAPORE,
                "Singapore",
                "Malaysia, Indonesia",
                group = "South Asia"
            ),
            NimazPickerItem(
                CalcSample.MWL,
                "Muslim World League",
                "Europe, parts of the US",
                group = "Other"
            ),
            NimazPickerItem(CalcSample.ISNA, "ISNA", "North America", group = "Other"),
            NimazPickerItem(CalcSample.TURKEY, "Turkey", "Turkey, Central Asia", group = "Other"),
            NimazPickerItem(
                CalcSample.MOON_SIGHTING,
                "Moon Sighting Committee",
                "UK",
                group = "Other"
            ),
        )
        NimazListPicker(
            title = "Calculation Method",
            items = items,
            selected = CalcSample.KARACHI,
            onSelected = {},
            onDismiss = {},
        )
    }
}

// The adhan picker's configuration: an explicit Confirm (you audition several
// voices before committing) and a per-row preview action.

@Preview(showBackground = true, widthDp = 412, heightDp = 600, name = "5. Trailing action")
@Composable
private fun NimazListPicker_TrailingAction_Preview() {
    NimazTheme {
        NimazListPicker(
            title = "Adhan voice",
            items = adhanPreviewItems,
            selected = "mishary",
            onSelected = {},
            onDismiss = {},
            autoDismiss = false,
            trailingContent = { item ->
                NimazIconButton(
                    icon = if (item.value == "mishary") Icons.Default.Stop else Icons.Default.PlayArrow,
                    contentDescription = "Preview ${item.title}",
                    onClick = {},
                    size = NimazIconButtonSize.SMALL
                )
            }
        )
    }
}

@Preview(
    showBackground = true,
    widthDp = 412,
    heightDp = 600,
    name = "6. Trailing action (dark)",
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
@Composable
private fun NimazListPicker_TrailingAction_Dark_Preview() {
    NimazTheme {
        NimazListPicker(
            title = "Adhan voice",
            items = adhanPreviewItems,
            selected = "makkah",
            onSelected = {},
            onDismiss = {},
            autoDismiss = false,
            trailingContent = { item ->
                NimazIconButton(
                    icon = Icons.Default.PlayArrow,
                    contentDescription = "Preview ${item.title}",
                    onClick = {},
                    size = NimazIconButtonSize.SMALL
                )
            }
        )
    }
}

private val adhanPreviewItems = listOf(
    NimazPickerItem(value = "mishary", title = "Mishary Rashid", description = "Kuwait"),
    NimazPickerItem(value = "makkah", title = "Makkah", description = "Masjid al-Haram"),
    NimazPickerItem(value = "madinah", title = "Madinah", description = "Masjid an-Nabawi"),
    NimazPickerItem(value = "aqsa", title = "Al-Aqsa", description = "Jerusalem"),
)

@Preview(showBackground = true, widthDp = 412, heightDp = 400, name = "4. Empty search result")
@Composable
private fun NimazListPicker_EmptySearch_Preview() {
    NimazTheme {
        // Force searchable + we'll show the search bar; can't simulate query
        // in a static preview, but the empty-state composable is exercised
        // in the Searchable preview when the user types junk.
        NimazListPicker(
            title = "Reciter",
            items = emptyList<NimazPickerItem<String>>(),
            selected = null,
            onSelected = {},
            onDismiss = {},
            searchable = true,
        )
    }
}
