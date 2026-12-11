package com.arshadshah.nimaz.presentation.components.molecules

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazDivider
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconVariant
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconWell
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconWellSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcons
import com.arshadshah.nimaz.presentation.components.atoms.NimazSwitch
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.theme.NimazTheme

/**
 * Whether the accordion draws its own surface.
 *
 * [CARD] is the standalone row used across Help &amp; Support. [FLAT] draws no card and no
 * elevation, for rows that are already inside one — five nested cards inside a day card reads as
 * a stack of receipts rather than a list.
 */
enum class NimazAccordionStyle { CARD, FLAT }

/**
 * Centralised expand/collapse ("accordion") card used across the app — most
 * notably to render every expandable row in the Help &amp; Support screen
 * (FAQs, troubleshooting steps, feature guides) from a single component.
 *
 * A tap on the **header** toggles [content]'s visibility; the body is not a tap target, so
 * controls inside an open section never collapse it. The header announces "Expanded" /
 * "Collapsed" and offers the expand/collapse accessibility actions, and the self-owned overload
 * keeps its state across configuration changes. The trailing chevron
 * rotates 180° to signal state. Pass a [leadingIcon] for a small tinted accent
 * badge on the left; omit it for a plain header.
 *
 * The header can also carry a [subtitle] under the title and a [trailing] slot
 * before the chevron, so a row can summarise its own state without being opened
 * ("Adhan · 10 min before", plus the time and an enable switch). The header
 * itself is the expand/collapse target, so anything interactive placed in
 * [trailing] handles its own taps — a `NimazSwitch` there toggles without
 * expanding the body.
 *
 * @param title header text, always visible.
 * @param subtitle optional summary line under the title, always visible.
 * @param leadingIcon optional accent icon shown in a rounded badge.
 * @param trailing optional header content rendered between the title and the
 *   chevron, laid out in the header's [RowScope].
 * @param initiallyExpanded whether the body starts open.
 * @param style whether the accordion draws its own card.
 * @param content the collapsible body; laid out in a [ColumnScope].
 */
@Composable
fun NimazAccordion(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    initiallyExpanded: Boolean = false,
    style: NimazAccordionStyle = NimazAccordionStyle.CARD,
    content: @Composable ColumnScope.() -> Unit,
) {
    // rememberSaveable: an open section stays open across rotation and process death (D2).
    var expanded by rememberSaveable { mutableStateOf(initiallyExpanded) }
    NimazAccordion(
        title = title,
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier,
        subtitle = subtitle,
        leadingIcon = leadingIcon,
        trailing = trailing,
        style = style,
        content = content,
    )
}

/**
 * The state-hoisted accordion.
 *
 * Exists because "only one row open at a time" is impossible to express against the overload
 * above: it owns `expanded` in a private `remember`, so no caller can close a row it did not
 * click. A day card of five prayers that all unfold at once is a wall, not a list.
 *
 * @param expanded whether the body is open. The caller owns it.
 * @param onExpandedChange invoked with the value the header tap is asking for. Nothing moves
 *   until the caller feeds a new [expanded] back in.
 * @param style whether the accordion draws its own card.
 */
@Composable
fun NimazAccordion(
    title: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    style: NimazAccordionStyle = NimazAccordionStyle.CARD,
    content: @Composable ColumnScope.() -> Unit,
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "accordion_chevron"
    )

    val stateLabel = stringResource(
        if (expanded) R.string.cd_state_expanded else R.string.cd_state_collapsed
    )

    // Only the HEADER is the tap target (D2). The whole card used to be one clickable, so a tap
    // beside a control inside the open body collapsed it, and TalkBack read header and body as
    // one button that never said open or closed. The header is a design-system `NimazCard`
    // (transparent, radius-matched) so its ripple keeps the card's shape.
    val headerShape = when (style) {
        NimazAccordionStyle.CARD -> RoundedCornerShape(12.dp)
        NimazAccordionStyle.FLAT -> RoundedCornerShape(0.dp)
    }
    val body: @Composable () -> Unit = {
        Column {
            NimazCard(
                style = NimazCardStyle.FILLED,
                tone = NimazTone.TRANSPARENT,
                onClick = { onExpandedChange(!expanded) },
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        stateDescription = stateLabel
                        if (expanded) {
                            collapse { onExpandedChange(false); true }
                        } else {
                            expand { onExpandedChange(true); true }
                        }
                    },
                shape = headerShape,
                elevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (leadingIcon != null) {
                        NimazIconWell(
                            icon = leadingIcon,
                            color = MaterialTheme.colorScheme.primary,
                            size = NimazIconWellSize.SMALL,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (trailing != null) {
                        Spacer(modifier = Modifier.width(12.dp))
                        trailing()
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    NimazIcon(
                        imageVector = NimazIcons.Expand,
                        contentDescription = null,
                        variant = NimazIconVariant.MUTED,
                        modifier = Modifier.rotate(chevronRotation)
                    )
                }
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    content = content
                )
            }
        }
    }

    when (style) {
        NimazAccordionStyle.CARD -> NimazCard(
            style = NimazCardStyle.FILLED,
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            elevation = 1.dp
        ) { body() }

        // A FLAT accordion is already inside a card, so it must not paint another one.
        NimazAccordionStyle.FLAT -> Column(modifier = modifier.fillMaxWidth()) { body() }
    }
}

@Preview(showBackground = true, widthDp = 400, name = "Accordion — collapsed")
@Composable
private fun NimazAccordion_Collapsed_Preview() {
    NimazTheme {
        NimazAccordion(
            title = "How are prayer times calculated?",
            leadingIcon = Icons.AutoMirrored.Filled.HelpOutline,
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = "Nimaz calculates prayer times from your saved location and the calculation method you choose.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 400, name = "Accordion — expanded")
@Composable
private fun NimazAccordion_Expanded_Preview() {
    NimazTheme {
        NimazAccordion(
            title = "How are prayer times calculated?",
            initiallyExpanded = true,
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = "Nimaz calculates prayer times from your saved location and the calculation method you choose.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// The subtitle + trailing configuration the prayer rows are built from: the header
// has to carry the name, its summary, the prayer time and the enable switch without
// crowding, which is the first thing that breaks at a large font scale.

@Preview(showBackground = true, widthDp = 400, name = "Accordion — subtitle + trailing")
@Composable
private fun NimazAccordion_Trailing_Preview() {
    NimazTheme {
        NimazAccordion(
            title = "Fajr",
            subtitle = "Adhan · 10 min before",
            trailing = {
                Text(
                    text = "05:12",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(12.dp))
                NimazSwitch(checked = true, onCheckedChange = {})
            },
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = "Alert style and reminder settings for Fajr.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Preview(
    showBackground = true,
    widthDp = 400,
    name = "Accordion — subtitle + trailing (dark)",
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
@Composable
private fun NimazAccordion_Trailing_Dark_Preview() {
    NimazTheme {
        NimazAccordion(
            title = "Maghrib",
            subtitle = "Notification only · no reminder",
            initiallyExpanded = true,
            trailing = {
                Text(
                    text = "20:47",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(12.dp))
                NimazSwitch(checked = false, onCheckedChange = {})
            },
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = "Alert style and reminder settings for Maghrib.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// The FLAT style exists for exactly this arrangement: several accordions nested inside one
// enclosing NimazCard, the way the five prayer rows sit inside a single day card. A FLAT row
// must not paint a second card and its ripple must not leave a sharp-cornered artifact against
// the parent card's radius -- both only show up once the row is actually nested, which is why
// this preview wraps the rows in a real NimazCard rather than previewing FLAT in isolation.
@Preview(showBackground = true, widthDp = 400, name = "Accordion — FLAT nested in a card")
@Composable
private fun NimazAccordion_FlatNested_Preview() {
    NimazTheme {
        NimazCard(
            style = NimazCardStyle.FILLED,
            shape = RoundedCornerShape(12.dp),
            elevation = 1.dp,
            modifier = Modifier.padding(16.dp)
        ) {
            Column {
                NimazAccordion(
                    title = "Fajr",
                    subtitle = "Adhan · 10 min before",
                    expanded = false,
                    onExpandedChange = {},
                    style = NimazAccordionStyle.FLAT,
                    trailing = {
                        Text(
                            text = "05:12",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        NimazSwitch(checked = true, onCheckedChange = {})
                    }
                ) {
                    Text(
                        text = "Alert style and reminder settings for Fajr.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                NimazDivider(modifier = Modifier.padding(horizontal = 16.dp))
                NimazAccordion(
                    title = "Dhuhr",
                    subtitle = "Adhan only",
                    expanded = true,
                    onExpandedChange = {},
                    style = NimazAccordionStyle.FLAT,
                    trailing = {
                        Text(
                            text = "12:31",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        NimazSwitch(checked = true, onCheckedChange = {})
                    }
                ) {
                    Text(
                        text = "Alert style and reminder settings for Dhuhr.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                NimazDivider(modifier = Modifier.padding(horizontal = 16.dp))
                NimazAccordion(
                    title = "Asr",
                    subtitle = "Notification only · no reminder",
                    expanded = false,
                    onExpandedChange = {},
                    style = NimazAccordionStyle.FLAT,
                    trailing = {
                        Text(
                            text = "15:58",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        NimazSwitch(checked = false, onCheckedChange = {})
                    }
                ) {
                    Text(
                        text = "Alert style and reminder settings for Asr.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
