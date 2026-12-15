package com.arshadshah.nimaz.presentation.components.organisms

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.core.share.ContentShareManager
import com.arshadshah.nimaz.core.share.Shareables
import com.arshadshah.nimaz.domain.model.Ayah
import com.arshadshah.nimaz.presentation.components.molecules.AyahMarkers
import com.arshadshah.nimaz.presentation.components.molecules.AyahTap
import com.arshadshah.nimaz.presentation.components.molecules.AyahTooltip
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * What happens when a reader taps a verse: the verse popup and its five actions.
 *
 * This is one behaviour with two renderers. [MushafPage] draws continuous text and
 * [MushafLinePage] draws a line-accurate layout, but a tap means the same thing in both, and
 * the verse list (`QuranReaderScreen`) now means it too: the same popup, placed by the same
 * rules, with More opening the same `AyahActionSheet`. The renderers keep their layout, which is
 * all they actually differ in, and share this.
 *
 * The popup holds Play from here, Tafseer, Bookmark, Share and More. Favourite, Copy, Note,
 * Mark read and (in Mushaf view) Translation live in the sheet More opens, which the host owns.
 *
 * The state lives in [MushafAyahActionsState] rather than in the host so a renderer can *open*
 * the popup from wherever its own tap handling lives — a word in a printed line, or an offset
 * in a run of continuous text — without the host knowing anything about either.
 */
@Stable
class MushafAyahActionsState {

    /** The verse whose popup is open, or null. */
    var tooltipAyah by mutableStateOf<Ayah?>(null)
        private set

    /** Where the verse was tapped and where it is highlighted, in the host box's coordinates. */
    var anchor by mutableStateOf<AyahTap?>(null)
        private set

    /**
     * Optimistic bookmark state while the popup is open.
     *
     * The popup's button has to flip on tap, but the real value arrives back through a Flow from
     * the database a frame or two later. Null means "no local opinion — trust the ayah".
     */
    internal var bookmarkOverride by mutableStateOf<Boolean?>(null)

    /** Where the popup's pill was last placed, in the host box's coordinates. */
    internal var popupBounds: Rect? = null

    /** Open the popup for [ayah], placed against [anchor]. */
    fun show(ayah: Ayah, anchor: AyahTap) {
        // Cleared here rather than in a LaunchedEffect keyed on the ayah: the override belongs to
        // one opening of the popup, and a new opening is exactly when it stops applying.
        bookmarkOverride = null
        tooltipAyah = ayah
        this.anchor = anchor
    }

    /** Close the popup. */
    fun dismiss() {
        tooltipAyah = null
        anchor = null
        popupBounds = null
    }
}

/**
 * Close [state]'s popup on any touch outside it — put on the box the popup fills.
 *
 * Watched on the way **in** (the initial pass) and never consumed, so the touch carries on to
 * whatever is under it: a swipe that closes the popup also scrolls the page, and a tap on another
 * verse closes this popup and opens that verse's. A scrim would have swallowed both.
 */
fun Modifier.dismissAyahPopupOnTouch(state: MushafAyahActionsState): Modifier =
    pointerInput(state) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (state.tooltipAyah == null) return@awaitEachGesture
            val bounds = state.popupBounds
            if (bounds == null || !bounds.contains(down.position)) state.dismiss()
        }
    }

@Composable
fun rememberMushafAyahActionsState(): MushafAyahActionsState = remember { MushafAyahActionsState() }

/**
 * The box a Mushaf page draws its popup in.
 *
 * The renderers report a tap in window coordinates; [show] moves it into this box's, which is
 * what [AyahTooltip] places against. [onPlaced] also closes the popup when the box moves
 * sideways — which is what a page turn is — so a popup never rides off with the page it was
 * opened on, or waits on it to be swiped back.
 */
@Stable
class MushafPopupHost internal constructor(private val actions: MushafAyahActionsState) {
    private var coordinates: LayoutCoordinates? = null
    private var windowX = Float.NaN

    fun onPlaced(coordinates: LayoutCoordinates) {
        this.coordinates = coordinates
        val x = coordinates.positionInWindow().x
        if (!windowX.isNaN() && x != windowX && actions.tooltipAyah != null) actions.dismiss()
        windowX = x
    }

    fun show(ayah: Ayah, tapInWindow: AyahTap) {
        val origin = coordinates?.takeIf { it.isAttached }?.localToWindow(Offset.Zero) ?: Offset.Zero
        actions.show(ayah, tapInWindow.translate(-origin))
    }
}

@Composable
fun rememberMushafPopupHost(actions: MushafAyahActionsState): MushafPopupHost =
    remember(actions) { MushafPopupHost(actions) }

/** Close the popup when [scrollState] scrolls: the verse it points at has moved. */
@Composable
internal fun DismissOnScroll(scrollState: ScrollState, actions: MushafAyahActionsState) {
    LaunchedEffect(scrollState, actions) {
        snapshotFlow { scrollState.value }.drop(1).collect { actions.dismiss() }
    }
}

/**
 * The popup for [state]'s current verse, filling the host's box. Renders nothing when no verse
 * is selected, so it can sit unconditionally at the end of a renderer's `Box`.
 *
 * @param onMoreClick opens the full verse sheet; the popup closes first.
 */
@Composable
fun MushafAyahActions(
    state: MushafAyahActionsState,
    onPlayClick: (Ayah) -> Unit,
    onBookmarkClick: (Ayah) -> Unit,
    onTafseerClick: (Ayah) -> Unit,
    onMoreClick: (Ayah) -> Unit,
    onShareClick: (Ayah) -> Unit = {},
    /**
     * Whether [Ayah] is bookmarked now. The host's live answer, not [Ayah.isBookmarked]: that
     * flag is stamped when the page is fetched, so a cached page kept showing the old state.
     */
    isBookmarked: (Ayah) -> Boolean = { it.isBookmarked },
) {
    val context = LocalContext.current
    val shareScope = rememberCoroutineScope()

    val ayah = state.tooltipAyah ?: return
    val anchor = state.anchor ?: return
    val currentBookmarked = state.bookmarkOverride ?: isBookmarked(ayah)

    AyahTooltip(
        anchor = anchor,
        isBookmarked = currentBookmarked,
        onPlaced = { state.popupBounds = it },
        onPlayClick = {
            onPlayClick(ayah)
            state.dismiss()
        },
        onTafseerClick = {
            onTafseerClick(ayah)
            state.dismiss()
        },
        onBookmarkClick = {
            state.bookmarkOverride = !currentBookmarked
            onBookmarkClick(ayah)
        },
        onShareClick = {
            shareScope.launch {
                ContentShareManager.shareBranded(context, Shareables.ayah(context, ayah))
            }
            onShareClick(ayah)
            state.dismiss()
        },
        onMoreClick = {
            state.dismiss()
            onMoreClick(ayah)
        },
    )
}

/**
 * Whether [ayah] is bookmarked, by the host's live marks when it has them (#718), else by the
 * flag stamped on the ayah when its page was fetched.
 */
internal fun Map<Int, AyahMarkers>?.isBookmarked(ayah: Ayah): Boolean =
    if (this == null) ayah.isBookmarked else this[ayah.id]?.isBookmarked == true

/**
 * Whether the verse sheet offers "Translation" for [ayah] — in Mushaf view, where the
 * translation is not already on the screen.
 *
 * The two renderers disagreed here, and this is the stricter of the two answers. [MushafPage]
 * asked only whether the reader has translation or transliteration *switched on*;
 * [MushafLinePage] also required the verse to actually carry one, because it can synthesise a
 * minimal [Ayah] from the printed layout when the host supplies no content lookup, and such an
 * ayah never has either.
 *
 * The strict answer is right for both: a button that opens an empty sheet is a button that
 * should not have been there. The looser one could reach it whenever a verse's translation had
 * not been downloaded yet.
 */
internal fun showsTranslationButton(
    ayah: Ayah,
    showTranslation: Boolean,
    showTransliteration: Boolean,
): Boolean = (showTranslation || showTransliteration) &&
        (ayah.translation != null || ayah.transliteration != null)

/** The verse, its translation if it has one, and its reference — onto the clipboard. */
internal fun copyAyahToClipboard(context: Context, ayah: Ayah, copiedMessage: String) {
    val textToCopy = buildString {
        appendLine(ayah.textArabic)
        if (!ayah.translation.isNullOrBlank()) {
            appendLine(); appendLine(ayah.translation)
        }
        appendLine()
        append(
            context.getString(
                R.string.quran_copy_reference_format,
                ayah.surahNumber,
                ayah.ayahNumber
            )
        )
    }
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(
        ClipData.newPlainText(context.getString(R.string.quran_clipboard_label), textToCopy)
    )
    Toast.makeText(context, copiedMessage, Toast.LENGTH_SHORT).show()
}
