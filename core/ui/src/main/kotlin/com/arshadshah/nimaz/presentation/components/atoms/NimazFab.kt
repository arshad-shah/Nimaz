package com.arshadshah.nimaz.presentation.components.atoms

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode

/**
 * The app's floating action button: the screen's one primary action, floating over its content.
 *
 * Material 3 Expressive's extended FAB (#830). With a [label] the action is **named**, not only
 * drawn ("Next surah", not a bare arrow), and [expanded] folds the label away (on scroll, say)
 * into the icon-only FAB, with Material's own spring between the two. Before this atom, four
 * screens called Material's `FloatingActionButton` directly, each with its own colours, which is
 * what rule 8 forbids.
 *
 * @param contentDescription what the action does, for TalkBack. Always required: an icon-only
 *   FAB has nothing else to announce, and a collapsed one hides its label.
 * @param label the action's name, shown beside the icon while [expanded]. `null` draws the
 *   icon-only FAB.
 * @param expanded whether the label shows. Ignored without a [label].
 * @param iconTint the glyph's colour when it should differ from [contentColor] — the filled
 *   heart of a favourite turns red while the button stays in its accent.
 */
@Composable
fun NimazFab(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    expanded: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = contentColorFor(containerColor),
    iconTint: Color? = null,
) {
    ExtendedFloatingActionButton(
        text = {
            if (label != null) Text(text = label, fontWeight = FontWeight.SemiBold)
        },
        icon = {
            // Decorative: the button carries the description, so TalkBack reads it once.
            NimazIcon(imageVector = icon, contentDescription = null, tint = iconTint ?: contentColor)
        },
        onClick = onClick,
        modifier = modifier.semantics { this.contentDescription = contentDescription },
        expanded = label != null && expanded,
        containerColor = containerColor,
        contentColor = contentColor,
    )
}

// ==================== PREVIEWS ====================

@Composable
private fun NimazFabShowcase() {
    Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        NimazFab(onClick = {}, icon = Icons.Default.Add, contentDescription = "New calculation")
        NimazFab(
            onClick = {}, icon = Icons.Default.CheckCircle, contentDescription = "Mark surah read",
            label = "Mark read", containerColor = MaterialTheme.colorScheme.primary,
        )
    }
}

@Preview(showBackground = true, widthDp = 360, name = "NimazFab — Light")
@Composable
private fun NimazFabLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) { NimazFabShowcase() }
}

@Preview(
    showBackground = true, widthDp = 360, name = "NimazFab — Dark",
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
@Composable
private fun NimazFabDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) { NimazFabShowcase() }
}
