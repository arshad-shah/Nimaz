package com.arshadshah.nimaz.presentation.components.organisms.qibla

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * P10. CameraX hands the provider over asynchronously. Switch AR off before it arrives and the
 * listener used to bind anyway — after the preview had left, so nothing ever unbound it and the
 * camera (and its green privacy dot) stayed on until the reader left the Qibla screen.
 */
class CameraBindingTest {

    private val binds = mutableListOf<String>()
    private val unbinds = mutableListOf<String>()
    private val binding = CameraBinding<String>(bind = { binds += it }, unbind = { unbinds += it })

    @Test
    fun `a provider that arrives after the preview has gone is not bound`() {
        binding.dispose()

        binding.onProviderReady("camera")

        assertThat(binds).isEmpty()
    }

    @Test
    fun `a provider that arrives in time is bound, and unbound on dispose`() {
        binding.onProviderReady("camera")
        assertThat(binds).containsExactly("camera")

        binding.dispose()

        assertThat(unbinds).containsExactly("camera")
    }

    @Test
    fun `disposing before anything was bound unbinds nothing`() {
        binding.dispose()

        assertThat(unbinds).isEmpty()
    }
}
