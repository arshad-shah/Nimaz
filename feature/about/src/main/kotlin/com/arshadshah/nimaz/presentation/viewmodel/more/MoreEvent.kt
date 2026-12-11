package com.arshadshah.nimaz.presentation.viewmodel.more

import com.arshadshah.nimaz.domain.model.PinnedShortcut

sealed interface MoreEvent {

    /**
     * Pin [shortcut] if it is not pinned, unpin it if it is.
     *
     * A toggle rather than the whole list: the sheet used to send `SetPins(list)` computed from
     * the snapshot it had drawn, so two taps before the store re-emitted both started from the
     * same list and the second silently undid the first. The new list is now computed from what
     * is *stored*, inside one DataStore edit, which is also where the cap is enforced.
     */
    data class TogglePin(val shortcut: PinnedShortcut) : MoreEvent

    /**
     * Re-resolve the snapshot figures.
     *
     * The flow-backed rows re-emit on their own. The next worship reminder does not — it is a
     * suspend computation over a dozen settings — so the screen asks for it when it comes into
     * view, rather than a timer keeping it warm behind a menu.
     */
    data object Refresh : MoreEvent
}
