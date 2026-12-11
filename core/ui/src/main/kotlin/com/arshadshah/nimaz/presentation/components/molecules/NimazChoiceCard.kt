package com.arshadshah.nimaz.presentation.components.molecules

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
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
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardDefaults
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardLevel
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButtonSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcons
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode

/**
 * One choice in a pick-one list — the **stacked choice card**.
 *
 * Every pick-one list in the app is a vertical stack of these, one card per choice, 4dp apart,
 * with no group background and no dividers ([NimazChoiceList]). A card is a 14dp-rounded
 * card-surface tile with a 1dp edge ([NimazChoiceDefaults.borderColor]) and a selection mark at its end: an empty
 * ring when it is not chosen, a filled `primary` circle with a tick when it is. The chosen card
 * also gets a 2dp `primary` edge, a 12% `primary` tint composited **opaque** over the card
 * colour, and a SemiBold title. Nothing changes size between the two states — the edge is drawn
 * inside the card, and the mark is the same 24dp circle either way — so a list never jumps when
 * the reader picks something.
 *
 * Before this, a chosen item looked six different ways depending on the screen (a tick and an
 * accent name, a filled row with a tick, a filled row with radio circles, a pill with a round
 * tick, a bordered card, a coloured tile edge). This is the one look now.
 *
 * Built on [NimazCard]'s `onClick`, so the ripple is clipped to the card's rounded shape. Each
 * card reports `Role.RadioButton` and its selected state; inside a [NimazChoiceList] it also
 * reports its position, so TalkBack reads "Dark, selected, 3 of 3".
 *
 * @param title the choice's name.
 * @param selected whether this is the current choice.
 * @param subtitle an optional second line in `onSurfaceVariant`.
 * @param titleFontFamily sets the title in another face — a font picker shows each name in its
 *   own font.
 * @param subtitleStyle overrides the subtitle style — an Arabic sample, or an Urdu endonym that
 *   needs its own face and leading.
 * @param icon an optional leading icon, drawn in a 40dp rounded square that turns `primary` (with
 *   an `onPrimary` icon) on the chosen card.
 * @param leading a leading element that is not an icon — a flag, a language code — laid out in
 *   the same 40dp column. Ignored when [icon] is set.
 * @param trailing optional content between the text and the mark — today's Fajr and Isha under a
 *   method, a play button. The card is the tap target, so anything interactive here handles its
 *   own taps. When the title's longest word and this content cannot share a line, it moves under
 *   the text rather than squeezing the title.
 * @param supporting content under the title and subtitle that is not plain text — a dhikr's
 *   Arabic, set in the Arabic face.
 * @param level the card's surface rung. [NimazCardLevel.BASE] (`surface`) on a screen;
 *   [NimazCardLevel.RAISED] on a bottom sheet or a popup menu, which are themselves `surface`.
 * @param compact tighter padding for a popup menu. Same look, same mark.
 */
@Composable
fun NimazChoiceCard(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    titleFontFamily: FontFamily? = null,
    subtitleStyle: TextStyle = MaterialTheme.typography.bodySmall,
    icon: ImageVector? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    supporting: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    level: NimazCardLevel = NimazCardLevel.BASE,
    compact: Boolean = false,
    subtitleMaxLines: Int = Int.MAX_VALUE,
) {
    NimazChoiceCard(
        title = AnnotatedString(title),
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        subtitle = subtitle,
        titleFontFamily = titleFontFamily,
        subtitleStyle = subtitleStyle,
        icon = icon,
        leading = leading,
        trailing = trailing,
        supporting = supporting,
        enabled = enabled,
        level = level,
        compact = compact,
        subtitleMaxLines = subtitleMaxLines,
    )
}

/**
 * A [NimazChoiceCard] whose title carries its own styling — a search result with the typed
 * letters marked, say. The spans are drawn over the card's own title colour and weight.
 */
@Composable
fun NimazChoiceCard(
    title: AnnotatedString,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    titleFontFamily: FontFamily? = null,
    subtitleStyle: TextStyle = MaterialTheme.typography.bodySmall,
    icon: ImageVector? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    supporting: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    level: NimazCardLevel = NimazCardLevel.BASE,
    compact: Boolean = false,
    subtitleMaxLines: Int = Int.MAX_VALUE,
) {
    val position = LocalNimazChoicePosition.current
    val contentAlpha = if (enabled) 1f else NimazMenuDefaults.DisabledContentAlpha
    val container = NimazChoiceDefaults.containerColor(level)
    NimazCard(
        style = NimazCardStyle.FILLED,
        onClick = onClick,
        enabled = enabled,
        selected = selected,
        shape = NimazChoiceDefaults.Shape,
        colors = NimazCardDefaults.selectable(
            container = container,
            content = MaterialTheme.colorScheme.onSurface,
            border = NimazChoiceDefaults.borderColor(level),
            borderWidth = NimazChoiceDefaults.BorderWidth,
            activeContainer = NimazChoiceDefaults.selectedContainerColor(level),
            activeContent = MaterialTheme.colorScheme.onSurface,
            activeBorder = MaterialTheme.colorScheme.primary,
            activeBorderWidth = NimazChoiceDefaults.SelectedBorderWidth,
        ),
        elevation = 0.dp,
        modifier = modifier.semantics {
            role = Role.RadioButton
            this.selected = selected
            if (position != null) {
                collectionItemInfo = CollectionItemInfo(
                    rowIndex = position.index / position.columns,
                    rowSpan = 1,
                    columnIndex = position.index % position.columns,
                    columnSpan = 1,
                )
            }
        },
    ) {
        val padding = if (compact) NimazChoiceDefaults.CompactPadding else NimazChoiceDefaults.Padding
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (compact) NimazChoiceDefaults.CompactMinHeight else NimazChoiceDefaults.MinHeight)
                .padding(padding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                NimazChoiceIcon(icon = icon, selected = selected, compact = compact, modifier = Modifier.alpha(contentAlpha))
                Spacer(Modifier.width(if (compact) 12.dp else NimazChoiceDefaults.LeadingGap))
            } else if (leading != null) {
                Box(
                    modifier = Modifier
                        .size(if (compact) NimazChoiceDefaults.CompactLeadingSize else NimazChoiceDefaults.LeadingSize)
                        .alpha(contentAlpha),
                    contentAlignment = Alignment.Center,
                ) { leading() }
                Spacer(Modifier.width(if (compact) 12.dp else NimazChoiceDefaults.LeadingGap))
            }

            val titleColor = MaterialTheme.colorScheme.onSurface.let { it.copy(alpha = it.alpha * contentAlpha) }
            val subtitleColor = MaterialTheme.colorScheme.onSurfaceVariant.let { it.copy(alpha = it.alpha * contentAlpha) }
            val text: @Composable () -> Unit = {
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontFamily = titleFontFamily,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = titleColor,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = subtitleStyle,
                            color = subtitleColor,
                            maxLines = subtitleMaxLines,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    supporting?.invoke()
                }
            }
            if (trailing == null) {
                Box(modifier = Modifier.weight(1f)) { text() }
                Spacer(Modifier.width(NimazChoiceDefaults.MarkGap))
            } else {
                TextWithTrailing(
                    modifier = Modifier.weight(1f),
                    text = text,
                    trailing = { Row(verticalAlignment = Alignment.CenterVertically) { trailing() } },
                )
            }
            NimazChoiceMark(selected = selected, modifier = Modifier.alpha(contentAlpha))
        }
    }
}

/**
 * The selection mark at the end of a [NimazChoiceCard], also used as the corner badge of a chosen
 * picture tile (a background pattern, a bead design). A 24dp circle: an empty 2dp ring when not
 * chosen, a filled `primary` circle with an `onPrimary` tick when chosen. Silent to accessibility
 * — the card or tile it sits on already says "selected".
 */
@Composable
fun NimazChoiceMark(selected: Boolean, modifier: Modifier = Modifier) {
    val shape = CircleShape
    Box(
        modifier = modifier
            .size(NimazChoiceDefaults.MarkSize)
            .clip(shape)
            .then(
                if (selected) {
                    Modifier.background(MaterialTheme.colorScheme.primary)
                } else {
                    // onSurfaceVariant, not `outline`: in the dark theme `outline` is Stone800, the
                    // very colour of a raised card, and the ring vanished on every sheet.
                    Modifier.border(NimazChoiceDefaults.MarkRingWidth, MaterialTheme.colorScheme.onSurfaceVariant, shape)
                }
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            NimazIcon(
                imageVector = NimazIcons.Chosen,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                iconSize = NimazChoiceDefaults.MarkIconSize,
            )
        }
    }
}

/**
 * A pick-one choice that is chosen **by eye** — a background pattern, a bead design — shown as a
 * picture with a label under it, in a row or grid of others. The same language as
 * [NimazChoiceCard]: the chosen picture gets a 2dp `primary` outline and the filled
 * [NimazChoiceMark] in its top-end corner; the others a 1dp `outlineVariant` edge. Nothing
 * changes size between the two states.
 *
 * The whole tile is the tap target, built on [NimazCard]'s `onClick` so the ripple follows the
 * tile's rounded shape, and it reports `Role.RadioButton` with its selected state. Put the tiles
 * in a parent with `Modifier.selectableGroup()`.
 *
 * @param pictureModifier sizes the picture — `Modifier.size(48.dp)`, or
 *   `Modifier.fillMaxWidth().aspectRatio(1f)`.
 * @param pictureShape the picture's outline: a rounded square, or a circle for a bead.
 * @param picture the picture itself, drawn inside the clipped, outlined frame.
 */
@Composable
fun NimazChoiceTile(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    pictureModifier: Modifier = Modifier.size(48.dp),
    pictureShape: Shape = RoundedCornerShape(12.dp),
    picture: @Composable BoxScope.() -> Unit,
) {
    NimazCard(
        style = NimazCardStyle.FILLED,
        onClick = onClick,
        shape = NimazChoiceDefaults.Shape,
        colors = NimazCardDefaults.colors(
            container = Color.Transparent,
            content = MaterialTheme.colorScheme.onSurface,
        ),
        elevation = 0.dp,
        modifier = modifier.semantics {
            role = Role.RadioButton
            this.selected = selected
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box {
                Box(
                    modifier = pictureModifier
                        .clip(pictureShape)
                        .border(
                            width = if (selected) NimazChoiceDefaults.SelectedBorderWidth else NimazChoiceDefaults.BorderWidth,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            shape = pictureShape,
                        ),
                    contentAlignment = Alignment.Center,
                    content = picture,
                )
                if (selected) {
                    // A ring of the surface around the badge, so it reads on any picture.
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 6.dp, y = (-6).dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(2.dp),
                    ) {
                        NimazChoiceMark(selected = true, modifier = Modifier.size(NimazChoiceDefaults.TileMarkSize))
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The leading icon square: quiet on an unchosen card, `primary` on the chosen one. */
@Composable
private fun NimazChoiceIcon(
    icon: ImageVector,
    selected: Boolean,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(if (compact) NimazChoiceDefaults.CompactLeadingSize else NimazChoiceDefaults.LeadingSize)
            .clip(RoundedCornerShape(if (compact) 10.dp else NimazChoiceDefaults.LeadingCorner))
            .background(
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceContainerHighest
            ),
        contentAlignment = Alignment.Center,
    ) {
        NimazIcon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            iconSize = if (compact) 18.dp else 20.dp,
        )
    }
}

/** Where a card sits in its [NimazChoiceList], published so the card can report it. */
@Immutable
internal data class NimazChoicePosition(val index: Int, val columns: Int)

internal val LocalNimazChoicePosition = compositionLocalOf<NimazChoicePosition?> { null }

/**
 * A pick-one list: [NimazChoiceCard]s stacked [NimazChoiceDefaults.Gap] apart, with no group
 * background and no dividers.
 *
 * The stack is a `selectableGroup` that reports its size (`collectionInfo`), and each card reports
 * its place in it, so TalkBack reads "X, selected, 2 of 5".
 *
 * Not lazy: a pick-one list is short (the longest, the reciters, is a few dozen), and a lazy
 * screen places one of these per section inside a single lazy item.
 *
 * @param adaptiveColumns lay the cards two to a row once the list itself is at least
 *   [NimazChoiceDefaults.TwoColumnMinWidth] wide — a tablet's full-screen list. Measured on the
 *   list, not the window, so a narrow pane on a wide screen stays one column.
 * @param itemContent one [NimazChoiceCard] per item.
 */
@Composable
fun <T> NimazChoiceList(
    items: List<T>,
    modifier: Modifier = Modifier,
    adaptiveColumns: Boolean = false,
    itemContent: @Composable (T) -> Unit,
) {
    if (!adaptiveColumns) {
        ChoiceStack(items = items, columns = 1, modifier = modifier, itemContent = itemContent)
    } else {
        BoxWithConstraints(modifier = modifier) {
            val columns = if (maxWidth >= NimazChoiceDefaults.TwoColumnMinWidth) 2 else 1
            ChoiceStack(items = items, columns = columns, modifier = Modifier, itemContent = itemContent)
        }
    }
}

@Composable
private fun <T> ChoiceStack(
    items: List<T>,
    columns: Int,
    modifier: Modifier,
    itemContent: @Composable (T) -> Unit,
) {
    val rows = (items.size + columns - 1) / columns
    Column(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup()
            .semantics { collectionInfo = CollectionInfo(rowCount = rows, columnCount = columns) },
        verticalArrangement = Arrangement.spacedBy(NimazChoiceDefaults.Gap),
    ) {
        if (columns == 1) {
            items.forEachIndexed { index, item ->
                CompositionLocalProvider(LocalNimazChoicePosition provides NimazChoicePosition(index, 1)) {
                    itemContent(item)
                }
            }
        } else {
            items.chunked(columns).forEachIndexed { row, rowItems ->
                Row(horizontalArrangement = Arrangement.spacedBy(NimazChoiceDefaults.Gap)) {
                    rowItems.forEachIndexed { column, item ->
                        Box(modifier = Modifier.weight(1f)) {
                            CompositionLocalProvider(
                                LocalNimazChoicePosition provides NimazChoicePosition(row * columns + column, columns)
                            ) { itemContent(item) }
                        }
                    }
                    // A short last row keeps its card at a column's width, not the whole row's.
                    repeat(columns - rowItems.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** Measurements and colours of the stacked choice card. */
object NimazChoiceDefaults {
    /** The space between two cards. */
    val Gap: Dp = 4.dp

    val Shape: Shape = RoundedCornerShape(14.dp)

    val BorderWidth: Dp = 1.dp

    val SelectedBorderWidth: Dp = 2.dp

    val Padding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 13.dp)

    /** A popup menu's card: the same card, a little tighter. */
    val CompactPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 8.dp)

    val MinHeight: Dp = 56.dp

    val CompactMinHeight: Dp = 44.dp

    val LeadingSize: Dp = 40.dp

    /** The leading square on a [compact][NimazChoiceCard] card. */
    val CompactLeadingSize: Dp = 32.dp

    val LeadingCorner: Dp = 12.dp

    val LeadingGap: Dp = 14.dp

    /** Space between the text and the mark when there is no trailing content. */
    val MarkGap: Dp = 12.dp

    val MarkSize: Dp = 24.dp

    val MarkRingWidth: Dp = 2.dp

    val MarkIconSize: Dp = 16.dp

    /** The tick badge in the corner of a chosen [NimazChoiceTile]. */
    val TileMarkSize: Dp = 20.dp

    /** How strongly the chosen card is tinted with `primary`. */
    const val SelectedTintAlpha: Float = 0.12f

    /** An adaptive [NimazChoiceList] at least this wide lays its cards two to a row. */
    val TwoColumnMinWidth: Dp = 600.dp

    /** Strength of `onSurface` for a raised card's edge — see [borderColor]. */
    const val RaisedBorderAlpha: Float = 0.14f

    /**
     * An unchosen card's 1dp edge: `outlineVariant` on a [NimazCardLevel.BASE] card. A raised
     * card fills with `surfaceContainer`, which in the dark theme *is* `outlineVariant`
     * (Stone800), so there the edge is `onSurface` at [RaisedBorderAlpha] — the same fix
     * `NimazMenuDivider` needed. (A border's alpha is safe: it is stroked on top.)
     */
    @Composable
    fun borderColor(level: NimazCardLevel): Color =
        if (level == NimazCardLevel.BASE) MaterialTheme.colorScheme.outlineVariant
        else MaterialTheme.colorScheme.onSurface.copy(alpha = RaisedBorderAlpha)

    /** An unchosen card's fill: the card surface for [level]. */
    @Composable
    fun containerColor(level: NimazCardLevel): Color = NimazCardDefaults.tone(NimazTone.NEUTRAL, level).containerColor

    /**
     * The chosen card's fill: `primary` at [SelectedTintAlpha] composited over the card surface,
     * so the result is **opaque**. A translucent container lets a card's shadow show through it
     * as a dark smear (the nisab cards had exactly that), and an opaque colour is one the
     * contrast checks can measure.
     */
    @Composable
    fun selectedContainerColor(level: NimazCardLevel): Color =
        MaterialTheme.colorScheme.primary.copy(alpha = SelectedTintAlpha)
            .compositeOver(containerColor(level))
}

// ──── Previews ───────────────────────────────────────────────────────────────

@Composable
private fun NimazChoiceShowcase() {
    var theme by remember { mutableStateOf("dark") }
    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        NimazChoiceList(
            items = listOf(
                Triple("device", "Follow device", Icons.Default.PhoneAndroid),
                Triple("light", "Light", Icons.Default.LightMode),
                Triple("dark", "Dark", Icons.Default.DarkMode),
            ),
        ) { (key, label, icon) ->
            NimazChoiceCard(
                title = label,
                subtitle = if (key == "device") "Match your device's light or dark setting" else null,
                icon = icon,
                selected = theme == key,
                onClick = { theme = key },
            )
        }
        NimazChoiceList(items = listOf("Mishary Rashid Alafasy", "Abdul Basit Abdul Samad")) { name ->
            NimazChoiceCard(
                title = name,
                subtitle = "Murattal",
                selected = name.startsWith("Mishary"),
                onClick = {},
                trailing = {
                    NimazIconButton(
                        icon = Icons.Default.PlayArrow,
                        contentDescription = "Play",
                        onClick = {},
                        size = NimazIconButtonSize.SMALL,
                    )
                },
            )
        }
        NimazChoiceList(items = listOf("Newest first", "Oldest first")) { label ->
            NimazChoiceCard(
                title = label,
                selected = label.startsWith("Newest"),
                onClick = {},
                compact = true,
                level = NimazCardLevel.RAISED,
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360, name = "NimazChoiceCard — Light")
@Composable
private fun NimazChoiceCardLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) { NimazChoiceShowcase() }
}

@Preview(
    showBackground = true, widthDp = 360, name = "NimazChoiceCard — Dark",
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL,
)
@Composable
private fun NimazChoiceCardDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) { NimazChoiceShowcase() }
}

@Preview(showBackground = true, widthDp = 720, name = "NimazChoiceList — tablet, two columns")
@Composable
private fun NimazChoiceListTabletPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) {
        NimazChoiceList(
            items = listOf("English", "Deutsch", "Français", "Bahasa Indonesia", "Türkçe"),
            adaptiveColumns = true,
            modifier = Modifier.padding(16.dp),
        ) { name ->
            NimazChoiceCard(title = name, selected = name == "English", onClick = {})
        }
    }
}
