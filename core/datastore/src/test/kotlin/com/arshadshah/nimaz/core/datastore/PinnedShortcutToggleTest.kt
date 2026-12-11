package com.arshadshah.nimaz.core.datastore

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.domain.model.PinnedShortcut
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * `togglePinnedShortcut` through a real DataStore.
 *
 * The More sheet used to compute the new pin list from the snapshot it had drawn and write the
 * whole list. Two taps before the store re-emitted both started from the same snapshot, so the
 * second write undid the first. The toggle is now one `edit {}` — read and write under the
 * store's own lock — and this pins that concurrent toggles all land and the cap holds on disk.
 */
@RunWith(RobolectricTestRunner::class)
class PinnedShortcutToggleTest {

    private lateinit var store: PreferencesDataStore

    @Before
    fun setUp() {
        store = PreferencesDataStore(ApplicationProvider.getApplicationContext<Context>())
    }

    @Test
    fun `concurrent toggles all land, in the order they were applied`() = runTest {
        store.setPinnedShortcuts(emptyList())

        listOf(PinnedShortcut.QIBLA, PinnedShortcut.FASTING, PinnedShortcut.QAIDA)
            .map { shortcut -> async { store.togglePinnedShortcut(shortcut) } }
            .awaitAll()

        assertThat(store.pinnedShortcuts.first()).containsExactly(
            PinnedShortcut.QIBLA, PinnedShortcut.FASTING, PinnedShortcut.QAIDA,
        )
    }

    @Test
    fun `toggling a pinned shortcut unpins it`() = runTest {
        store.setPinnedShortcuts(listOf(PinnedShortcut.TASBIH, PinnedShortcut.ZAKAT))

        store.togglePinnedShortcut(PinnedShortcut.TASBIH)

        assertThat(store.pinnedShortcuts.first()).containsExactly(PinnedShortcut.ZAKAT)
    }

    @Test
    fun `the cap holds on disk, not only in the sheet`() = runTest {
        val full = PinnedShortcut.entries.take(PinnedShortcut.MAX_PINS)
        store.setPinnedShortcuts(full)

        store.togglePinnedShortcut(PinnedShortcut.entries.first { it !in full })

        assertThat(store.pinnedShortcuts.first()).containsExactlyElementsIn(full).inOrder()
    }
}
