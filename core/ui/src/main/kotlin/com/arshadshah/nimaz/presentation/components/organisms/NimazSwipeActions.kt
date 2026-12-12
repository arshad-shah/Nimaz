package com.arshadshah.nimaz.presentation.components.organisms

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.gestures.snapTo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardDefaults
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** Where a swipe row rests. [Dismissed] is reached only by a long swipe, and runs the destructive action. */
enum class NimazSwipeValue { Closed, Open, Dismissed }

/**
 * The state of one [NimazSwipeActions] row. Hoist it with [rememberNimazSwipeActionsState] when
 * something outside the row needs to know whether it is open, or to open it in a preview.
 */
@Stable
class NimazSwipeActionsState(initial: NimazSwipeValue = NimazSwipeValue.Closed) {
    internal val drag = AnchoredDraggableState(
        initialValue = initial,
        anchors = DraggableAnchors { NimazSwipeValue.Closed at 0f },
    )

    /** Where the row is resting now. */
    val currentValue: NimazSwipeValue get() = drag.currentValue

    /** True while the tray is showing. */
    val isOpen: Boolean get() = drag.currentValue == NimazSwipeValue.Open

    /** Slide the row home. */
    suspend fun close() = drag.animateTo(NimazSwipeValue.Closed)
}

@Composable
fun rememberNimazSwipeActionsState(initial: NimazSwipeValue = NimazSwipeValue.Closed): NimazSwipeActionsState =
    remember { NimazSwipeActionsState(initial) }

/** What a [NimazSwipeActions] row hands its content. */
@Stable
interface NimazSwipeActionsScope {
    /** True while the tray is showing. */
    val isOpen: Boolean

    /**
     * Wraps the content's own tap: while the tray is open, a tap on the content closes it instead
     * of opening the item, as a tap anywhere outside a menu dismisses the menu.
     */
    fun closeOr(onClick: () -> Unit): () -> Unit
}

/** Sizes shared by every [NimazSwipeActions] row. */
object NimazSwipeActionsDefaults {
    /** The width each tray action takes. */
    val ActionWidth = 76.dp

    /** Matches the cards a swipe row usually wraps. */
    val Shape: Shape = RoundedCornerShape(20.dp)

    /** How far past the tray a swipe has to travel before letting go runs the destructive action. */
    val FullSwipeThreshold = 24.dp

    /**
     * The least row height that fits a tray button with its label under it (6dp + a 48dp circle
     * + 6dp + a label line + 6dp). Below it the tray drops the labels rather than clip them.
     */
    val LabelledTrayHeight = 84.dp
}

/**
 * A row whose actions sit **under** it: swipe toward the start to reveal them as a tray of round
 * buttons, each labelled; a long swipe past the tray runs the destructive one.
 *
 * It replaces the `⋮` on every list row. The actions are the same [NimazMenuAction]s an overflow
 * menu takes, so a call site can move between the two without rewriting its actions.
 *
 * - **Nothing is reachable only by gesture.** Every action is also a TalkBack custom action on the
 *   row, so a screen-reader user picks it from the actions menu without swiping.
 * - **The long swipe is for actions that can be undone.** It runs the first `destructive` action
 *   the moment the finger lifts, with no confirmation, so the caller must back it with an Undo
 *   snackbar. Pass `allowFullSwipe = false` where it cannot be.
 * - **Tapping the content while the tray is open closes it.** Route the content's tap through
 *   [NimazSwipeActionsScope.closeOr].
 * - **RTL mirrors itself.** "Toward the start" is a left swipe in English and a right swipe in
 *   Arabic, because `offset` and `anchoredDraggable` both follow the layout direction.
 *
 * @param actions the tray, in reading order; the destructive one sits last, nearest the edge.
 * @param shape the content's own corner shape, so the long-swipe red takes the same outline.
 */
@Composable
fun NimazSwipeActions(
    actions: List<NimazMenuAction>,
    modifier: Modifier = Modifier,
    allowFullSwipe: Boolean = true,
    shape: Shape = NimazSwipeActionsDefaults.Shape,
    state: NimazSwipeActionsState = rememberNimazSwipeActionsState(),
    content: @Composable NimazSwipeActionsScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val destructive = actions.firstOrNull { it.destructive && it.enabled }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                customActions = actions.filter { it.enabled }.map { action ->
                    CustomAccessibilityAction(action.text) { action.onClick(); true }
                }
            },
    ) {
        val trayPx = with(density) { (NimazSwipeActionsDefaults.ActionWidth * actions.size + 8.dp).toPx() }
        val widthPx = constraints.maxWidth.toFloat()
        val canOpen = actions.isNotEmpty()
        val canDismiss = allowFullSwipe && destructive != null
        // Only when the geometry changes. `updateAnchors` with new anchors and no drag in progress
        // snaps the row to its current anchor, so calling it on every recomposition yanked a row
        // home mid-swipe whenever anything recomposed. The anchors are a remembered *value*, applied
        // by an effect keyed on it: mutating the state inside `remember` would run during
        // composition, which may be thrown away (lint's RememberReturnType).
        val anchors = remember(trayPx, widthPx, canOpen, canDismiss) {
            DraggableAnchors {
                NimazSwipeValue.Closed at 0f
                if (canOpen) NimazSwipeValue.Open at -trayPx
                if (canDismiss) NimazSwipeValue.Dismissed at -widthPx
            }
        }
        LaunchedEffect(anchors) { state.drag.updateAnchors(anchors) }
        val offset = state.drag.offset.takeUnless { it.isNaN() } ?: 0f
        val thresholdPx = with(density) { NimazSwipeActionsDefaults.FullSwipeThreshold.toPx() }
        val pastTray = canDismiss && abs(offset) > trayPx + thresholdPx

        if (state.drag.currentValue == NimazSwipeValue.Dismissed && destructive != null) {
            LaunchedEffect(Unit) {
                destructive.onClick()
                state.drag.snapTo(NimazSwipeValue.Closed)
            }
        }

        if (offset < 0f) {
            SwipeTray(
                actions = actions,
                expandDestructive = pastTray,
                revealedPx = -offset,
                shape = shape,
                onAction = { action ->
                    scope.launch { state.close() }
                    action.onClick()
                },
                modifier = Modifier.matchParentSize(),
            )
        }

        val contentScope = remember(state, scope) { SwipeScope(state, scope) }
        // Full width whatever the content's own size: the whole row is the swipe target, not just
        // the part a narrow card happens to cover.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offset.roundToInt(), 0) }
                .anchoredDraggable(state.drag, Orientation.Horizontal),
        ) {
            contentScope.content()
        }
    }
}

private class SwipeScope(
    private val state: NimazSwipeActionsState,
    private val scope: CoroutineScope,
) : NimazSwipeActionsScope {
    override val isOpen: Boolean get() = state.currentValue != NimazSwipeValue.Closed
    override fun closeOr(onClick: () -> Unit): () -> Unit = {
        if (isOpen) scope.launch { state.close() } else onClick()
    }
}

@Composable
private fun SwipeTray(
    actions: List<NimazMenuAction>,
    expandDestructive: Boolean,
    revealedPx: Float,
    shape: Shape,
    onAction: (NimazMenuAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.CenterEnd) {
        // A row shorter than a labelled button (a two-line dhikr is ~70dp) would cut the labels
        // in half, so there the tray shows its circles alone. The label stays the button's
        // spoken name, and every action is a custom action on the row besides.
        val compact = maxHeight < NimazSwipeActionsDefaults.LabelledTrayHeight
        if (expandDestructive) {
            // Past the tray: the destructive action takes the whole reveal, its icon riding just
            // behind the content's edge, so letting go now visibly means "delete".
            val action = actions.first { it.destructive && it.enabled }
            NimazCard(
                onClick = { onAction(action) },
                shape = shape,
                colors = NimazCardDefaults.colors(
                    container = MaterialTheme.colorScheme.error,
                    content = MaterialTheme.colorScheme.onError,
                ),
                elevation = 0.dp,
                modifier = Modifier
                    .width(with(density) { revealedPx.toDp() })
                    .fillMaxHeight(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NimazIcon(action.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onError)
                    Spacer(Modifier.width(8.dp))
                    Text(action.text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                }
            }
        } else {
            Row(
                modifier = Modifier.padding(start = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                actions.forEach { action -> TrayButton(action, compact, onAction) }
            }
        }
    }
}

/**
 * A round action with its label underneath — the shape of a share-sheet target. The circle and the
 * label are **one** tap target: a label that did nothing when tapped is the first thing a finger
 * aiming at "Share" would find.
 */
@Composable
private fun TrayButton(action: NimazMenuAction, compact: Boolean, onAction: (NimazMenuAction) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = if (action.destructive) {
        colors.errorContainer to colors.onErrorContainer
    } else {
        colors.surfaceContainerHighest to colors.onSurface
    }
    NimazCard(
        onClick = { onAction(action) },
        enabled = action.enabled,
        shape = RoundedCornerShape(16.dp),
        colors = NimazCardDefaults.colors(container = Color.Transparent, content = content),
        elevation = 0.dp,
        modifier = Modifier.width(NimazSwipeActionsDefaults.ActionWidth),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(container),
                contentAlignment = Alignment.Center,
            ) {
                NimazIcon(
                    action.icon,
                    contentDescription = if (compact) action.text else null,
                    tint = content,
                    modifier = Modifier.size(22.dp),
                )
            }
            if (!compact) Text(
                text = action.text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = if (action.destructive) colors.error else colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

// ── Previews ──────────────────────────────────────────────────────────────────
// Swipe the closed row in Android Studio's interactive preview to try the tray and the long swipe.

@Composable
private fun PreviewRows() {
    val actions = listOf(
        NimazMenuAction(stringResource(R.string.edit_note), Icons.Default.Edit, {}),
        NimazMenuAction(stringResource(R.string.share), Icons.Default.Share, {}),
        NimazMenuAction(stringResource(R.string.delete), Icons.Default.Delete, {}, destructive = true),
    )
    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        listOf(NimazSwipeValue.Closed, NimazSwipeValue.Open).forEach { initial ->
            NimazSwipeActions(actions = actions, state = rememberNimazSwipeActionsState(initial)) {
                NimazCard(onClick = closeOr {}, shape = NimazSwipeActionsDefaults.Shape, elevation = 0.dp) {
                    Text(
                        text = stringResource(R.string.saved_kind_bookmark),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            }
        }
    }
}

@Preview(name = "Swipe actions — light", widthDp = 400, showBackground = true)
@Composable
private fun NimazSwipeActionsLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) { PreviewRows() }
}

@Preview(name = "Swipe actions — dark", widthDp = 400, showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun NimazSwipeActionsDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) { PreviewRows() }
}
