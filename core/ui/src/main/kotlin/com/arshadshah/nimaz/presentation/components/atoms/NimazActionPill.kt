package com.arshadshah.nimaz.presentation.components.atoms

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.draw.alpha
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode

/**
 * How big a [NimazActionPill]'s buttons are, and how far they sit from its edge.
 *
 * The padding is the same on **all four sides**. It used to be horizontal only, so the outer
 * buttons sat 6dp from the ends and 0dp from the top and bottom — the pill hugged its buttons
 * vertically and floated them horizontally. A [REGULAR] pill is therefore exactly
 * `48 + 6 + 6 = 60dp` tall, which is also the height the reader bars' arrows are drawn at.
 */
enum class NimazPillSize(val button: Dp, val padding: Dp) {
    /** 48dp buttons, 6dp padding: the reader bars and the verse popup. */
    REGULAR(48.dp, 6.dp),

    /** 44dp buttons, 4dp padding: a pill at the foot of a card, where 60dp would dominate it. */
    COMPACT(44.dp, 4.dp),
}

/** What kind of action a [NimazPillActionButton] is. */
enum class NimazPillActionStyle {
    /** A plain action, or a toggle that fills when on. */
    DEFAULT,

    /**
     * An action that throws something away (Reset, Clear). Drawn in the error colour and
     * **never filled**: it is told apart from its neighbours by colour alone, not by a divider —
     * the pill has none.
     */
    DESTRUCTIVE,

    /**
     * The pill's main action, always filled in the primary colour: the reader bar's "next".
     * At most one per pill — two filled buttons cancel each other out.
     */
    PRIMARY,
}

/** The pill's size, read by the buttons inside it so a caller sets it once. */
private val LocalNimazPillSize = staticCompositionLocalOf { NimazPillSize.REGULAR }

/**
 * The shared "action pill" used across readers (Hadith, Dua, Tafseer, the hadith collection and
 * the Quran verse popup): a fully rounded `surfaceContainerHigh` capsule with a 1dp
 * `outlineVariant` border, hosting a row of [NimazPillActionButton]s 4dp apart.
 *
 * **There is no divider support, on purpose.** A destructive action is set apart by
 * [NimazPillActionStyle.DESTRUCTIVE]'s colour, not by a rule; the owner ruled dividers out of
 * the pill.
 *
 * @param size the buttons' size and the pill's (even) padding — see [NimazPillSize].
 * @param shadowElevation 0 in a bar, where the pill sits on the screen's own surface; raise it
 *   where the pill floats over content, as the verse popup does.
 */
@Composable
fun NimazActionPill(
    modifier: Modifier = Modifier,
    size: NimazPillSize = NimazPillSize.REGULAR,
    shadowElevation: Dp = 0.dp,
    content: @Composable RowScope.() -> Unit
) {
    // Material 3 Expressive (#830): the floating toolbar's container — its colour token, a full
    // pill, no outline. Material's HorizontalFloatingToolbar itself is not used because it brings
    // its own height and padding, and every pill here is measured (a REGULAR pill is exactly
    // 60dp, the reader arrows' size); the look comes over, the measurements stay ours.
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(percent = 50),
        color = FloatingToolbarDefaults.standardFloatingToolbarColors().toolbarContainerColor,
        shadowElevation = shadowElevation,
    ) {
        CompositionLocalProvider(LocalNimazPillSize provides size) {
            Row(
                modifier = Modifier.padding(size.padding),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }
    }
}

/**
 * A single circular action inside a [NimazActionPill].
 *
 * - **Off** (or a plain action): the icon in `onSurface` on the pill itself.
 * - **On** ([active]): a filled circle in [activeColor] (the theme's primary unless the caller
 *   brings its own accent — Tasbih's gold, a favourite's red) with an icon in a colour picked to
 *   contrast with it — see [NimazPillDefaults.activeContentColor]. The fill animates in and out.
 *   Changing only the icon tint, as this used to, made "on" a matter of spotting a slightly
 *   different grey.
 * - **Destructive** ([style]): the icon in the error colour, never filled.
 *
 * Mark an on/off action with [toggle] and TalkBack hears it as a switch that is "On" or "Off",
 * rather than a button whose state is only visible.
 */
@Composable
fun NimazPillActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    /** The icon colour while on. Unspecified picks one that contrasts with [activeColor]. */
    activeContentColor: Color = Color.Unspecified,
    toggle: Boolean = false,
    style: NimazPillActionStyle = NimazPillActionStyle.DEFAULT,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val filled = (active && style == NimazPillActionStyle.DEFAULT) || style == NimazPillActionStyle.PRIMARY
    val fill by animateColorAsState(
        targetValue = if (filled) activeColor else activeColor.copy(alpha = 0f),
        animationSpec = tween(200),
        label = "pill_action_fill"
    )
    val onActive = if (activeContentColor.isSpecified) activeContentColor
    else NimazPillDefaults.activeContentColor(activeColor, scheme)
    val tint by animateColorAsState(
        targetValue = when {
            style == NimazPillActionStyle.DESTRUCTIVE -> scheme.error
            filled -> onActive
            else -> scheme.onSurface
        },
        animationSpec = tween(200),
        label = "pill_action_tint"
    )
    val stateLabel = stringResource(if (active) R.string.state_on else R.string.state_off)

    val interaction = if (toggle) {
        Modifier
            .toggleable(value = active, enabled = enabled, role = Role.Switch, onValueChange = { onClick() })
            .semantics { stateDescription = stateLabel }
    } else {
        Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    }

    Box(
        modifier = modifier
            .size(LocalNimazPillSize.current.button)
            .alpha(if (enabled) 1f else DisabledAlpha)
            .clip(CircleShape)
            .background(fill, CircleShape)
            .then(interaction),
        contentAlignment = Alignment.Center
    ) {
        NimazIcon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            iconSize = 22.dp
        )
    }
}

/** The colour rules behind [NimazPillActionButton], pure so they can be checked on their own. */
object NimazPillDefaults {

    /**
     * The icon colour on a filled [activeColor].
     *
     * The theme's own pairing when the fill is the primary; otherwise whichever of the scheme's
     * `surface` and `inverseSurface` reads better on it. On the dark theme's gold or red that is
     * the near-black surface — the "dark icon on a filled colour" the design calls for — and on
     * a light theme it is the inverse, for the same reason. White on gold, which this replaced in
     * Tasbih, measured 2.0:1.
     */
    fun activeContentColor(activeColor: Color, scheme: ColorScheme): Color {
        if (activeColor == scheme.primary) return scheme.onPrimary
        return listOf(scheme.surface, scheme.inverseSurface)
            .maxBy { contrastRatio(it, activeColor) }
    }

    /** WCAG contrast ratio between two opaque colours, 1..21. */
    fun contrastRatio(a: Color, b: Color): Float {
        val la = a.luminance()
        val lb = b.luminance()
        return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
    }
}

@Preview
@Composable
private fun NimazActionPillPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) {
        NimazActionPill {
            NimazPillActionButton(
                icon = Icons.Default.Bookmark,
                contentDescription = "Bookmark",
                onClick = {},
                active = true,
                toggle = true,
            )
            NimazPillActionButton(
                icon = Icons.Default.Bookmark,
                contentDescription = "Sound",
                onClick = {},
                active = true,
                activeColor = NimazColors.Gold500,
                toggle = true,
            )
            NimazPillActionButton(
                icon = Icons.Default.Share,
                contentDescription = "Share",
                onClick = {},
            )
            NimazPillActionButton(
                icon = Icons.Default.Refresh,
                contentDescription = "Reset",
                onClick = {},
                style = NimazPillActionStyle.DESTRUCTIVE,
            )
        }
    }
}

/** Material 3's disabled-content alpha, as `NimazButton` uses. */
private const val DisabledAlpha = 0.38f
