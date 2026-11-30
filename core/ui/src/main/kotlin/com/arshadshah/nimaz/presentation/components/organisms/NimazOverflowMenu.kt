package com.arshadshah.nimaz.presentation.components.organisms

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import com.arshadshah.nimaz.presentation.components.molecules.NimazDropdownMenu
import com.arshadshah.nimaz.presentation.components.molecules.NimazDropdownRow

/**
 * A single command in a [NimazOverflowMenu] or a top bar's [NimazTopBarActions].
 * [destructive] tints irreversible actions (delete, remove) with the error colour.
 * [selected] marks the current choice when the menu holds a set of options — the Quran reader's
 * reading mode, when a narrow bar moves it into the menu.
 */
data class NimazMenuAction(
    val text: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
    val destructive: Boolean = false,
    val enabled: Boolean = true,
    val selected: Boolean = false,
)

/**
 * The app's `⋮` overflow control: a muted [Icons.Default.MoreVert] button that pops a
 * [NimazDropdownMenu] of [actions]. The menu closes itself before each action fires, so
 * callers only supply the work to do. The button is a [NimazIconButton], so it reserves a
 * 48dp target.
 */
@Composable
fun NimazOverflowMenu(
    actions: List<NimazMenuAction>,
    modifier: Modifier = Modifier,
    contentDescription: String? = stringResource(R.string.cd_more_options),
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        NimazIconButton(
            icon = Icons.Default.MoreVert,
            onClick = { expanded = true },
            contentDescription = contentDescription,
            colors = IconButtonDefaults.iconButtonColors(
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        )
        NimazDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            actions.forEach { action ->
                NimazDropdownRow(
                    text = action.text,
                    leadingIcon = action.icon,
                    destructive = action.destructive,
                    enabled = action.enabled,
                    selected = action.selected,
                    onClick = {
                        expanded = false
                        action.onClick()
                    },
                )
            }
        }
    }
}

/**
 * A top bar's actions, never more than [NimazTopBarDefaults.MaxActions] icons wide (U22).
 *
 * Three icon actions squeezed a 360dp phone's title to "Dua…", and German labels made it worse.
 * Up to two actions show as icon buttons; with three or more, the first stays an icon and the
 * rest move into a `⋮` menu, where each one also reads as its label.
 *
 * Use it as the `actions` content of [NimazTopAppBar] / [NimazBackTopAppBar].
 */
@Composable
fun RowScope.NimazTopBarActions(actions: List<NimazMenuAction>) {
    val max = NimazTopBarDefaults.MaxActions
    val inline = if (actions.size <= max) actions else actions.take(max - 1)
    val overflow = if (actions.size <= max) emptyList() else actions.drop(max - 1)
    inline.forEach { action ->
        NimazIconButton(
            icon = action.icon,
            onClick = action.onClick,
            contentDescription = action.text,
            enabled = action.enabled,
        )
    }
    if (overflow.isNotEmpty()) {
        NimazOverflowMenu(actions = overflow)
    }
}

/** Shared limits for the top bar. */
object NimazTopBarDefaults {
    /** The most icons a top bar shows; the rest go in the overflow menu. */
    const val MaxActions: Int = 2
}
