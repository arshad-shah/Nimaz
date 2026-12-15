package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp

/*
 * Where an empty state sits.
 *
 * [NimazEmptyState] is a card that wraps its content, so on its own it lands wherever its parent
 * puts the first child — the top of the screen, right under the top bar. An empty state is the
 * whole answer to "what is on this screen", and it reads as one only when it sits in the middle
 * of the space the list would have filled. The two helpers here are the only two places that
 * centring happens:
 *
 * - **[NimazEmptyStateContainer]** — anywhere that is not a lazy list: directly in the scaffold
 *   content, or in a `Column` below a search bar (where it takes the *remaining* height).
 * - **[nimazEmptyStateItem]** — inside a `LazyColumn`, in place of `item { NimazEmptyState(…) }`.
 *   A lazy item has no height constraint to centre in, so the bare form always sat at the top.
 *
 * A small empty state that belongs to one section of a screen — inside a card, under one heading
 * among several — stays a bare [NimazEmptyState]. Centring it would detach it from its section.
 */

/** Lazy-list key [nimazEmptyStateItem] uses when the caller passes none. */
const val NimazEmptyStateItemKey: String = "nimaz-empty-state"

/**
 * Fills the space it is given and centres [content] — an [NimazEmptyState] — in it.
 *
 * Give it the region the list would have occupied: the scaffold's content (with its padding), or
 * `Modifier.weight(1f)` in a `Column` below a header that should stay at the top. When that
 * region is shorter than the card (landscape, or a search field with the keyboard up), the
 * container scrolls instead of clipping it.
 */
@Composable
fun NimazEmptyStateContainer(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val minHeight = if (constraints.hasBoundedHeight) maxHeight else Dp.Unspecified
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = minHeight),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            content()
        }
    }
}

/**
 * A lazy-list item that centres [content] — an [NimazEmptyState] — in the viewport space left
 * below the items before it.
 *
 * Use it instead of `item { NimazEmptyState(…) }`; `LazyColumnEmptyStateGuardTest` fails on the
 * bare form. Headers above it (a search field, tabs, a summary card) keep their place at the top
 * and the empty state centres in what is left, so an empty list does not become scrollable. When
 * the headers leave less room than the card needs, it keeps its natural height and the list
 * scrolls as it would for any other item.
 *
 * @param listState the state of the enclosing `LazyColumn`. The item reads its own offset from
 *   it — a lazy item is measured with no height constraint, so nothing else can tell it how
 *   much of the viewport is left.
 * @param key the item's key; must be unique in the list. Pass a distinct one if a list can show
 *   more than one of these.
 */
fun LazyListScope.nimazEmptyStateItem(
    listState: LazyListState,
    key: Any = NimazEmptyStateItemKey,
    content: @Composable () -> Unit,
) {
    item(key = key, contentType = NimazEmptyStateItemKey) {
        val remainingPx by remember(listState, key) {
            derivedStateOf { listState.layoutInfo.remainingHeightBelow(key) }
        }
        // Before the list has laid out once, there is no offset to read: fill the viewport, which
        // is exactly right when nothing sits above the empty state and close when something does.
        val sizing = when (val px = remainingPx) {
            null -> Modifier.fillParentMaxHeight()
            else -> Modifier.heightIn(min = with(LocalDensity.current) { px.toDp() })
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(sizing),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            content()
        }
    }
}

/**
 * The viewport height (inside the content padding) below the top of the item keyed [key], or
 * null when it cannot be known yet.
 *
 * Measured from the top of the *content*, not from the item's on-screen offset: the offset moves
 * as the list scrolls, and an item that grew whenever it was scrolled up would grow the list
 * without bound. The first item's offset gives the scroll position, so this needs item 0 on
 * screen — which it always is when the empty state has room to centre in.
 */
internal fun LazyListLayoutInfo.remainingHeightBelow(key: Any): Int? {
    val visible = visibleItemsInfo
    val first = visible.firstOrNull()?.takeIf { it.index == 0 } ?: return null
    val self = visible.firstOrNull { it.key == key } ?: return null
    val topInContent = self.offset - first.offset
    val viewport = viewportEndOffset - afterContentPadding
    return (viewport - topInContent).coerceAtLeast(0)
}
