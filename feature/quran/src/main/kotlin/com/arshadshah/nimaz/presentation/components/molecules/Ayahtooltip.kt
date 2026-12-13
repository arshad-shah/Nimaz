package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.components.atoms.NimazActionPill
import com.arshadshah.nimaz.presentation.components.atoms.NimazPillActionButton
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import kotlin.math.roundToInt

/**
 * Where a verse was tapped, and where its highlight is drawn, in one coordinate space.
 *
 * The renderers report it in **window** coordinates (they cannot know which box the popup will
 * be drawn in); the host converts it to its own before handing it to [AyahTooltip], which takes
 * it in the coordinates of the box it fills.
 */
data class AyahTap(
    /** The touch's x — the beak points at it. */
    val x: Float,
    /** The touch's y. */
    val y: Float,
    /** The selected verse's highlighted bounds — the popup must never cover them. */
    val highlightBounds: Rect,
) {
    /** The same tap, moved by [by] — for converting between coordinate spaces. */
    fun translate(by: Offset): AyahTap = AyahTap(x + by.x, y + by.y, highlightBounds.translate(by))

    /**
     * This tap, given in [coordinates]' local space, in window coordinates. Every point goes
     * through the transform, so a renderer drawn through a scaled layer reports where things
     * are drawn, not where they would be unscaled — which [translate] by an origin cannot do.
     */
    fun toWindow(coordinates: LayoutCoordinates): AyahTap {
        val at = coordinates.localToWindow(Offset(x, y))
        return AyahTap(
            at.x, at.y,
            Rect(
                coordinates.localToWindow(highlightBounds.topLeft),
                coordinates.localToWindow(highlightBounds.bottomRight),
            ),
        )
    }
}

/** Which side of the verse the popup opened on. */
enum class PopupSide {
    /** Above the highlight; the beak points down at it. */
    ABOVE,

    /** Below the highlight (no room above); the beak points up at it. */
    BELOW,

    /** Neither fits — a verse that fills the page — so it sits at the top edge, beak hidden. */
    EDGE,
}

/** Where to draw the popup: its top-left corner, its side, and the beak's centre from its left. */
data class Placement(val x: Float, val y: Float, val side: PopupSide, val beakX: Float)

/**
 * Where the verse popup goes. Pure, so every case is a unit test rather than a screenshot.
 *
 * - **Vertically**: above [highlightBounds] with a [gap] when it fits, else below them, else at
 *   the top edge. Above or below, it never overlaps the selected verse's highlight — that was
 *   the old tooltip's failing: it anchored to the *tapped line's* centre, so on a long verse it
 *   covered the rest of the verse.
 * - **Horizontally**: centred on the tap's x, clamped [edge] from the container's sides.
 * - **The beak** points at the tap's x, clamped [beakInset] inside the popup's ends so it never
 *   leaves the rounded corners. Near a screen edge the popup slides but the beak stays on the
 *   word that was touched.
 *
 * All values are in the same unit (the renderer passes pixels).
 */
fun popupPlacement(
    highlightBounds: Rect,
    tapX: Float,
    popupSize: Size,
    containerSize: Size,
    gap: Float = 12f,
    edge: Float = 8f,
    beakInset: Float = popupSize.height / 2f,
): Placement {
    val (y, side) = when {
        highlightBounds.top - gap - popupSize.height >= 0f ->
            highlightBounds.top - gap - popupSize.height to PopupSide.ABOVE

        highlightBounds.bottom + gap + popupSize.height <= containerSize.height ->
            highlightBounds.bottom + gap to PopupSide.BELOW

        else -> 0f to PopupSide.EDGE
    }
    val maxX = containerSize.width - edge - popupSize.width
    val x = if (maxX < edge) {
        // Narrower than the popup plus its margins: centre it rather than clamp it off one side.
        (containerSize.width - popupSize.width) / 2f
    } else {
        (tapX - popupSize.width / 2f).coerceIn(edge, maxX)
    }
    val beakX = if (popupSize.width <= beakInset * 2f) {
        popupSize.width / 2f
    } else {
        (tapX - x).coerceIn(beakInset, popupSize.width - beakInset)
    }
    return Placement(x = x, y = y, side = side, beakX = beakX)
}

/** Test tag on the popup's pill, for reading back where it was placed. */
const val AYAH_POPUP_TAG = "ayah_popup"

/** The gap between the verse and the popup; the beak sits inside it. */
private val PopupGap = 12.dp
private val PopupEdge = 8.dp
private val BeakWidth = 16.dp
private val BeakHeight = 8.dp

/**
 * The verse popup: tap a verse, get its five most-used actions in the improved
 * [NimazActionPill] — **Play from here, Tafseer, Bookmark, Share, More** — and nothing else. No
 * title: the verse is highlighted right beside it. More opens the full `AyahActionSheet`, the
 * same sheet the verse list uses, which names the verse and holds every other action.
 *
 * It is drawn on the theme's own `surfaceContainerHigh` (the pill's surface), so it follows dark
 * and light rather than being a white card on a dark page as the old tooltip was. It was eight
 * 40dp buttons, too small to hit and, at 48dp, too wide for a 360dp phone; five 48dp buttons fit
 * with room to spare.
 *
 * Placed by [popupPlacement] against [anchor] (in the coordinates of the box this fills). It
 * takes no touches outside the pill — there is no scrim — so a swipe beside it still scrolls the
 * page under it; the host closes it on that touch instead (`dismissAyahPopupOnTouch`), using the
 * bounds reported through [onPlaced].
 */
@Composable
fun AyahTooltip(
    anchor: AyahTap,
    modifier: Modifier = Modifier,
    /** Where the pill was placed, in the box's coordinates. */
    onPlaced: (Rect) -> Unit = {},
    isBookmarked: Boolean = false,
    onPlayClick: () -> Unit = {},
    onTafseerClick: () -> Unit = {},
    onBookmarkClick: () -> Unit = {},
    onShareClick: () -> Unit = {},
    onMoreClick: () -> Unit = {},
) {
    val beakColor = MaterialTheme.colorScheme.surfaceContainerHigh
    Layout(
        modifier = modifier.fillMaxSize(),
        content = {
            NimazActionPill(
                modifier = Modifier.testTag(AYAH_POPUP_TAG),
                shadowElevation = 6.dp,
            ) {
                NimazPillActionButton(
                    icon = Icons.Default.PlayArrow,
                    contentDescription = stringResource(R.string.ayah_action_play_from_here),
                    onClick = onPlayClick,
                )
                NimazPillActionButton(
                    icon = Icons.AutoMirrored.Filled.MenuBook,
                    contentDescription = stringResource(R.string.cd_tafseer),
                    onClick = onTafseerClick,
                )
                NimazPillActionButton(
                    icon = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = stringResource(R.string.cd_bookmark),
                    onClick = onBookmarkClick,
                    active = isBookmarked,
                    toggle = true,
                )
                NimazPillActionButton(
                    icon = Icons.Default.Share,
                    contentDescription = stringResource(R.string.cd_share),
                    onClick = onShareClick,
                )
                NimazPillActionButton(
                    icon = Icons.Default.MoreHoriz,
                    contentDescription = stringResource(R.string.more),
                    onClick = onMoreClick,
                )
            }
            Beak(pointsDown = true, color = beakColor)
            Beak(pointsDown = false, color = beakColor)
        },
    ) { measurables, constraints ->
        val loose = Constraints(maxWidth = constraints.maxWidth, maxHeight = constraints.maxHeight)
        val pill = measurables[0].measure(loose)
        val beakDown = measurables[1].measure(loose)
        val beakUp = measurables[2].measure(loose)
        val placement = popupPlacement(
            highlightBounds = anchor.highlightBounds,
            tapX = anchor.x,
            popupSize = Size(pill.width.toFloat(), pill.height.toFloat()),
            containerSize = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat()),
            gap = PopupGap.toPx(),
            edge = PopupEdge.toPx(),
        )
        layout(constraints.maxWidth, constraints.maxHeight) {
            val x = placement.x.roundToInt()
            val y = placement.y.roundToInt()
            pill.place(x, y)
            onPlaced(Rect(placement.x, placement.y, placement.x + pill.width, placement.y + pill.height))
            val beakLeft = (placement.x + placement.beakX - beakDown.width / 2f).roundToInt()
            when (placement.side) {
                PopupSide.ABOVE -> beakDown.place(beakLeft, y + pill.height)
                PopupSide.BELOW -> beakUp.place(beakLeft, y - beakUp.height)
                PopupSide.EDGE -> Unit
            }
        }
    }
}

/** The triangle that points from the popup at the touched word. */
@Composable
private fun Beak(pointsDown: Boolean, color: androidx.compose.ui.graphics.Color) {
    Canvas(modifier = Modifier.size(BeakWidth, BeakHeight)) {
        val path = Path().apply {
            if (pointsDown) {
                moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width / 2f, size.height)
            } else {
                moveTo(size.width / 2f, 0f); lineTo(size.width, size.height); lineTo(0f, size.height)
            }
            close()
        }
        drawPath(path, color)
    }
}

// ==================== PREVIEWS ====================

@Preview(showBackground = true, widthDp = 360, heightDp = 400, name = "Verse popup — above")
@Composable
private fun AyahTooltipAbovePreview() {
    NimazTheme(themeMode = ThemeMode.DARK) {
        Box(Modifier.fillMaxSize()) {
            AyahTooltip(
                anchor = AyahTap(x = 300f, y = 600f, highlightBounds = Rect(20f, 560f, 700f, 640f)),
                isBookmarked = true,
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 400, name = "Verse popup — below")
@Composable
private fun AyahTooltipBelowPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) {
        Box(Modifier.fillMaxSize()) {
            AyahTooltip(
                anchor = AyahTap(x = 60f, y = 40f, highlightBounds = Rect(20f, 10f, 700f, 80f)),
            )
        }
    }
}
