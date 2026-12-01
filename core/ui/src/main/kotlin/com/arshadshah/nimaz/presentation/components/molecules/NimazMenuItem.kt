package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.domain.model.TranslationLanguage
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardDefaults
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardLevel
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazDivider
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconVariant
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconWell
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcons
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.asLanguageLabel

/**
 * A row inside a [NimazMenuGroup].
 *
 * @param selected marks this row as the group's current choice. A picker list is otherwise
 *   indistinguishable from a navigation list — the row you are already on looks exactly like
 *   the twelve you are not — so a selected row fills with the accent container, sets its title
 *   in the on-container colour, and swaps [trailingIcon] for a check. Selection is announced
 *   to accessibility services too, which a colour fill alone never is.
 * @param subtitleStyle overrides the subtitle's style. Needed where the subtitle is not Latin
 *   text: an Urdu endonym set in the body font falls back to a system Naskh face (see
 *   [com.arshadshah.nimaz.presentation.theme.asLanguageLabel]).
 * @param selectionRole set this on the rows of a *picker* (e.g. `Role.RadioButton`): every row
 *   then reports its role and its selected state, "selected" and "not selected" alike. Leave it
 *   null on navigation rows, which only announce "selected" when they are the current one — a
 *   plain row saying "not selected" is noise (D3).
 * @param leadingContent a leading element that is not an icon (a language code, say), laid out
 *   in the same 40dp column the icon well uses. Ignored when [icon] is set.
 * @param trailing optional content rendered before [trailingIcon] — a status [NimazBadge], for
 *   instance, on a row whose state the reader needs at a glance. The row is the tap target, so
 *   anything interactive placed here handles its own taps. The title has priority for width:
 *   when its longest word and this content cannot share a line, this content moves under the
 *   text rather than the title breaking mid-word (see `TextWithTrailing`).
 * @param selectionStyle how a [selected] row looks — see [NimazMenuSelectionStyle].
 */
@Composable
fun NimazMenuItem(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    trailingIcon: ImageVector? = NimazIcons.Forward,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    enabled: Boolean = true,
    selected: Boolean = false,
    subtitleStyle: TextStyle = MaterialTheme.typography.bodySmall,
    selectionRole: Role? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    /**
     * Cap the subtitle at this many lines, ending in "…". Cut by the layout, at the row's real
     * width — not by character count, which cut mid-word on a phone and early on a tablet (U25).
     */
    subtitleMaxLines: Int = Int.MAX_VALUE,
    selectionStyle: NimazMenuSelectionStyle = NimazMenuSelectionStyle.FILL,
) {
    NimazMenuItem(
        title = AnnotatedString(title),
        onClick = onClick,
        modifier = modifier,
        subtitle = subtitle,
        icon = icon,
        iconTint = iconTint,
        trailingIcon = trailingIcon,
        trailing = trailing,
        enabled = enabled,
        selected = selected,
        subtitleStyle = subtitleStyle,
        selectionRole = selectionRole,
        leadingContent = leadingContent,
        subtitleMaxLines = subtitleMaxLines,
        selectionStyle = selectionStyle,
    )
}

/**
 * A [NimazMenuItem] whose title carries its own styling — a search result with the typed letters
 * marked, say. Everything else is the plain row: the styles in [title] are drawn over the row's
 * own title colour and weight, so an unstyled span still reads as a normal title.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NimazMenuItem(
    title: AnnotatedString,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    trailingIcon: ImageVector? = NimazIcons.Forward,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    enabled: Boolean = true,
    selected: Boolean = false,
    subtitleStyle: TextStyle = MaterialTheme.typography.bodySmall,
    selectionRole: Role? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    /**
     * Cap the subtitle at this many lines, ending in "…". Cut by the layout, at the row's real
     * width — not by character count, which cut mid-word on a phone and early on a tablet (U25).
     */
    subtitleMaxLines: Int = Int.MAX_VALUE,
    selectionStyle: NimazMenuSelectionStyle = NimazMenuSelectionStyle.FILL,
) {
    // A disabled row is the same transparent row with its content at the Material disabled
    // alpha — not the disabled Card's grey fill under full-strength text (D4).
    val contentAlpha = if (enabled) 1f else NimazMenuDefaults.DisabledContentAlpha
    val checkStyle = selectionStyle == NimazMenuSelectionStyle.CHECK
    NimazCard(
        style = NimazCardStyle.FILLED,
        onClick = onClick,
        enabled = enabled,
        // A CHECK row never fills: the name and the tick say which one is chosen.
        selected = selected && !checkStyle,
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                if (selectionRole != null) {
                    role = selectionRole
                    this.selected = selected
                } else if (selected) {
                    this.selected = true
                }
            },
        shape = RoundedCornerShape(0.dp),
        colors = NimazCardDefaults.selectable(
            container = Color.Transparent,
            content = MaterialTheme.colorScheme.onSurface,
            activeContainer = MaterialTheme.colorScheme.primaryContainer,
        ),
        elevation = 0.dp,
    ) {
        val titleColor = when {
            selected && checkStyle -> MaterialTheme.colorScheme.primary
            selected -> MaterialTheme.colorScheme.onPrimaryContainer
            else -> MaterialTheme.colorScheme.onSurface
        }.let { it.copy(alpha = it.alpha * contentAlpha) }
        val subtitleColor = if (selected && !checkStyle) {
            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }.let { it.copy(alpha = it.alpha * contentAlpha) }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = NimazMenuDefaults.RowMinHeight)
                .padding(
                    horizontal = NimazMenuDefaults.RowHorizontalPadding,
                    vertical = NimazMenuDefaults.RowVerticalPadding,
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                NimazIconWell(
                    icon,
                    contentDescription = null,
                    color = iconTint.copy(alpha = iconTint.alpha * contentAlpha),
                )
                Spacer(modifier = Modifier.width(NimazMenuDefaults.IconTextGap))
            } else if (leadingContent != null) {
                Box(
                    modifier = Modifier
                        .size(NimazMenuDefaults.IconWellSize)
                        .alpha(contentAlpha),
                    contentAlignment = Alignment.Center,
                ) { leadingContent() }
                Spacer(modifier = Modifier.width(NimazMenuDefaults.IconTextGap))
            }

            val text: @Composable () -> Unit = {
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = titleColor
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = subtitleStyle,
                            color = subtitleColor,
                            maxLines = subtitleMaxLines,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (trailing == null) {
                Box(modifier = Modifier.weight(1f)) { text() }
            } else {
                TextWithTrailing(
                    modifier = Modifier.weight(1f),
                    text = text,
                    trailing = { Row(verticalAlignment = Alignment.CenterVertically) { trailing() } },
                )
            }

            when {
                // A CHECK picker row marks only the chosen one, with a tick in the accent; the
                // others keep the tick's width so trailing values line up down the list.
                checkStyle && selectionRole != null -> if (selected) {
                    NimazIcon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.let { it.copy(alpha = it.alpha * contentAlpha) },
                        iconSize = 22.dp,
                    )
                } else {
                    Spacer(modifier = Modifier.width(22.dp))
                }

                // A picker row shows a radio mark in both states; the row's own semantics already
                // say "selected" / "not selected", so the mark itself is silent.
                selectionRole == Role.RadioButton -> NimazIcon(
                    imageVector = if (selected) {
                        Icons.Default.RadioButtonChecked
                    } else {
                        Icons.Default.RadioButtonUnchecked
                    },
                    contentDescription = null,
                    tint = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }.let { it.copy(alpha = it.alpha * contentAlpha) },
                    iconSize = 22.dp
                )

                selected -> NimazIcon(
                    imageVector = Icons.Default.Check,
                    // The row's `selected` semantics already say it; a described check would
                    // make TalkBack say "selected" twice.
                    contentDescription = null,
                    tint = titleColor,
                    iconSize = 20.dp
                )

                trailingIcon != null -> NimazIcon(
                    imageVector = trailingIcon,
                    contentDescription = null,
                    variant = NimazIconVariant.MUTED,
                    iconSize = 18.dp,
                    modifier = Modifier.alpha(contentAlpha),
                )
            }
        }
    }
}

/**
 * How a selected [NimazMenuItem] shows that it is the chosen one.
 *
 * Added for the shared list picker (`NimazListPicker`), whose approved look is a plain grouped
 * list: a filled accent block behind the chosen row drowned its subtitle and any trailing value
 * (today's Fajr under a method, say), which is the very thing the reader compares. Navigation rows
 * keep [FILL].
 */
enum class NimazMenuSelectionStyle {
    /** The row fills with the accent container and its title turns on-container (the default). */
    FILL,

    /** No fill: the title turns the accent colour and a tick sits at the end of the row. */
    CHECK,
}

/**
 * A card of [NimazMenuItem]/`NimazSettingsItem` rows.
 *
 * @param level [NimazCardLevel.BASE] fills with `surface`, which reads as a card on a screen's
 *   background. On a bottom sheet — itself `surface` — a BASE group vanishes into the sheet, so a
 *   group placed on one passes [NimazCardLevel.RAISED] (the shared list picker does).
 */
@Composable
fun NimazMenuGroup(
    modifier: Modifier = Modifier,
    level: NimazCardLevel = NimazCardLevel.BASE,
    content: @Composable ColumnScope.() -> Unit
) {
    NimazCard(
        style = NimazCardStyle.FILLED,
        level = level,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = 1.dp
    ) {
        // The dividers inside need to know what they are drawn on — see [NimazMenuDivider].
        CompositionLocalProvider(LocalNimazMenuGroupLevel provides level) {
            Column(content = content)
        }
    }
}

/** The [NimazCardLevel] of the [NimazMenuGroup] a row or divider sits in. */
internal val LocalNimazMenuGroupLevel = staticCompositionLocalOf { NimazCardLevel.BASE }

/**
 * The measurements every [NimazMenuGroup] and its rows share — [NimazMenuItem] *and*
 * `NimazSettingsItem`, which sit in the same cards and used to differ by 4dp of height, 2dp of
 * icon and a grey-versus-tinted well (D5). One geometry now: the same padding, the same 40dp
 * [NimazIconWell], the same gap to the text.
 */
/**
 * The row's text beside its [NimazMenuItem] `trailing` content — or above it, when they cannot
 * share a line.
 *
 * The text has priority for width. Side by side, the text gets whatever the trailing content
 * leaves, so a status badge on a small phone at large text squeezed "Battery optimisation" into
 * "optimisatio / n". Now, when the text's longest word plus the trailing content does not fit,
 * the trailing content moves under the text, start-aligned. Moving beats shrinking it: the badge
 * *is* the row's answer ("Restricted"), and an ellipsised "Restr…" would hide it.
 *
 * A single word wider than the whole row still breaks — nothing short of hyphenation avoids that.
 */
@Composable
private fun TextWithTrailing(
    modifier: Modifier,
    text: @Composable () -> Unit,
    trailing: @Composable () -> Unit,
) {
    Layout(contents = listOf(text, trailing), modifier = modifier) { (textMeasurables, trailingMeasurables), constraints ->
        val textMeasurable = textMeasurables.single()
        val trailingMeasurable = trailingMeasurables.single()
        val width = constraints.maxWidth
        val gap = NimazMenuDefaults.TrailingGap.roundToPx()
        val trailingWidth = trailingMeasurable.maxIntrinsicWidth(Constraints.Infinity)
        // The narrowest the text can be without breaking a word: its longest word.
        val textMinWidth = textMeasurable.minIntrinsicWidth(Constraints.Infinity)

        if (textMinWidth + gap + trailingWidth + gap <= width) {
            val trailingPlaceable = trailingMeasurable.measure(Constraints(maxWidth = width))
            val textPlaceable = textMeasurable.measure(
                Constraints(maxWidth = (width - trailingPlaceable.width - gap * 2).coerceAtLeast(0))
            )
            val height = maxOf(textPlaceable.height, trailingPlaceable.height)
                .coerceIn(constraints.minHeight, constraints.maxHeight)
            layout(width, height) {
                textPlaceable.placeRelative(0, (height - textPlaceable.height) / 2)
                trailingPlaceable.placeRelative(
                    width - gap - trailingPlaceable.width,
                    (height - trailingPlaceable.height) / 2,
                )
            }
        } else {
            val textPlaceable = textMeasurable.measure(Constraints(maxWidth = width))
            val trailingPlaceable = trailingMeasurable.measure(Constraints(maxWidth = width))
            val below = NimazMenuDefaults.StackedTrailingGap.roundToPx()
            val height = (textPlaceable.height + below + trailingPlaceable.height)
                .coerceIn(constraints.minHeight, constraints.maxHeight)
            layout(width, height) {
                textPlaceable.placeRelative(0, 0)
                trailingPlaceable.placeRelative(0, textPlaceable.height + below)
            }
        }
    }
}

object NimazMenuDefaults {
    /** Space on each side of a row's `trailing` content when it sits beside the text. */
    val TrailingGap: Dp = 8.dp

    /** Space between the text and the `trailing` content when the latter moves under it. */
    val StackedTrailingGap: Dp = 6.dp

    /** Side padding of a row. */
    val RowHorizontalPadding: Dp = 16.dp

    /** Top and bottom padding of a row. */
    val RowVerticalPadding: Dp = 14.dp

    /** A row is never shorter than this, so a title-only row is still a comfortable target. */
    val RowMinHeight: Dp = 56.dp

    /** The leading icon well's size ([NimazIconWellSize.STANDARD]). */
    val IconWellSize: Dp = 40.dp

    /** Gap between the icon well and the text. */
    val IconTextGap: Dp = 16.dp

    /** Strength of `onSurface` for a [NimazMenuDivider] inside a raised or nested group. */
    const val RaisedDividerAlpha: Float = 0.16f

    /** Material's disabled-content alpha, applied to a disabled row's text and icons. */
    const val DisabledContentAlpha: Float = 0.38f

    /**
     * How far a [NimazMenuDivider] is pushed in on a row that carries a leading icon: padding,
     * icon well and gap, so the line begins where the **text** begins (72dp).
     */
    val RowDividerInset: Dp = RowHorizontalPadding + IconWellSize + IconTextGap

    /**
     * The symmetric inset for a divider between blocks that are *not* icon rows — a slider, a
     * dropdown, a free-form section. Matches the block's own content padding.
     */
    val SectionDividerInset: Dp = 16.dp
}

/**
 * The hairline between two rows of a [NimazMenuGroup].
 *
 * This exists because the same line was being written out by hand at every call site, and it
 * drifted: `padding(start = 56.dp), alpha = 0.5f` in More and Settings, `padding(horizontal =
 * 16.dp)` at full strength in the Qur'an settings, nothing at all on the Qur'an home — four rows
 * that behave identically, separated four different ways. There is one line now, at one weight,
 * and a group that wants no separation simply omits it.
 *
 * @param inset `true` (the default) starts the line where the row's text starts — past the
 *   padding, the icon well and the gap ([NimazMenuDefaults.RowDividerInset]) — which is what a
 *   group of [NimazMenuItem]/`NimazSettingsItem` rows wants. Pass `false` between blocks that
 *   have no icon column — a slider, a dropdown, a section of prose — where a start-inset line
 *   would hang off the content it is meant to divide.
 *
 * The line's colour follows the group it sits in: `outlineVariant` on a default group, and
 * `onSurface` at [NimazMenuDefaults.RaisedDividerAlpha] on a [NimazCardLevel.RAISED] or `NESTED`
 * one, whose container would otherwise swallow it.
 */
@Composable
fun NimazMenuDivider(
    modifier: Modifier = Modifier,
    inset: Boolean = true,
) {
    // A raised group fills with surfaceContainer, which in dark theme *is* outlineVariant
    // (Stone800): the line vanished into the card on the picker and "Adjust by minutes" sheets.
    // On a raised or nested group the line is onSurface at a fixed strength instead, so it
    // reads against whichever container it lands on, in both themes. A default group keeps
    // outlineVariant exactly (NimazMenuDividerRaisedTest).
    // (The strength goes through `alpha`: NimazDivider replaces a colour's own alpha with it.)
    val raised = LocalNimazMenuGroupLevel.current != NimazCardLevel.BASE
    NimazDivider(
        color = if (raised) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
        alpha = if (raised) NimazMenuDefaults.RaisedDividerAlpha else 1f,
        modifier = modifier.padding(
            start = if (inset) {
                NimazMenuDefaults.RowDividerInset
            } else {
                NimazMenuDefaults.SectionDividerInset
            },
            end = if (inset) 0.dp else NimazMenuDefaults.SectionDividerInset,
        )
    )
}

@Preview(showBackground = true, widthDp = 400, name = "NimazMenuItem")
@Composable
private fun NimazMenuItemPreview() {
    NimazTheme {
        NimazMenuItem(
            title = "Prayer Tracker",
            subtitle = "Track your daily prayers & qada",
            icon = Icons.Default.Schedule,
            onClick = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 400, name = "NimazMenuGroup")
@Composable
private fun NimazMenuGroupPreview() {
    NimazTheme {
        NimazMenuGroup(modifier = Modifier.padding(16.dp)) {
            NimazMenuItem(
                title = "Prayer Tracker",
                subtitle = "Track your daily prayers",
                icon = Icons.Default.Schedule,
                onClick = {}
            )
            NimazMenuDivider()
            NimazMenuItem(
                title = "Fasting",
                subtitle = "2 make-up fasts",
                icon = Icons.Default.Fastfood,
                onClick = {}
            )
            NimazMenuDivider()
            NimazMenuItem(
                title = "Khatam",
                subtitle = "Juz 14 of 30",
                icon = Icons.AutoMirrored.Filled.MenuBook,
                onClick = {}
            )
        }
    }
}

/** The picker shape: one row selected, its neighbours not — the contrast is the point. */
@Preview(showBackground = true, widthDp = 400, name = "NimazMenuItem — selected")
@Composable
private fun NimazMenuItemSelectedPreview() {
    NimazTheme {
        NimazMenuGroup(modifier = Modifier.padding(16.dp)) {
            NimazMenuItem(
                title = "Saheeh International",
                subtitle = "English",
                trailingIcon = null,
                onClick = {}
            )
            NimazMenuDivider(inset = false)
            NimazMenuItem(
                title = "Abul A'ala Maududi",
                subtitle = "اردو",
                // The endonym is Arabic-script, so it needs the Nastaliq face and its
                // leading — the body font would fall back to a system Naskh.
                subtitleStyle = MaterialTheme.typography.bodySmall
                    .asLanguageLabel(TranslationLanguage.URDU),
                trailingIcon = null,
                selected = true,
                onClick = {}
            )
            NimazMenuDivider(inset = false)
            NimazMenuItem(
                title = "Marmaduke Pickthall",
                subtitle = "English",
                trailingIcon = null,
                onClick = {}
            )
        }
    }
}
