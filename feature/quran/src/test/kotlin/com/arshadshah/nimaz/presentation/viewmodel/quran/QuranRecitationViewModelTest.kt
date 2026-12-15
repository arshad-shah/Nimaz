package com.arshadshah.nimaz.presentation.viewmodel.quran

import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.domain.model.AudioState
import com.arshadshah.nimaz.domain.model.RecitationRepeat
import com.arshadshah.nimaz.domain.repository.QuranPlayback
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Test

/**
 * The Browse recitation bar's ViewModel (#722): the player's state, and its transport controls
 * handed straight to the player — the same handling the reader's event table pins in
 * `QuranReaderViewModelEventsTest`, through the one shared `QuranPlayback.handle`.
 *
 * No coroutine is started here, so no test dispatcher is needed.
 */
class QuranRecitationViewModelTest {

    private val audio = MutableStateFlow(AudioState(isActive = true, isPlaying = true))
    private val audioManager: QuranPlayback = mockk(relaxed = true) {
        every { audioState } returns audio
    }

    private fun viewModel() = QuranRecitationViewModel(audioManager, RecordingTelemetry())

    @Test
    fun `the bar reports the player's own state`() {
        assertThat(viewModel().audioState.value).isEqualTo(audio.value)
    }

    @Test
    fun `pausing and resuming both go through the one toggle the player has`() {
        val vm = viewModel()

        vm.onEvent(QuranRecitationEvent.PauseAudio)
        vm.onEvent(QuranRecitationEvent.ResumeAudio)

        verify(exactly = 2) { audioManager.togglePlayPause() }
    }

    @Test
    fun `the transport controls reach the player`() {
        val vm = viewModel()
        val repeat = RecitationRepeat.Ayah(times = 3)

        vm.onEvent(QuranRecitationEvent.NextAyahAudio)
        vm.onEvent(QuranRecitationEvent.PreviousAyahAudio)
        vm.onEvent(QuranRecitationEvent.SeekAudioTo(-5L))
        vm.onEvent(QuranRecitationEvent.SetRecitationRepeat(repeat))
        vm.onEvent(QuranRecitationEvent.StopAudio)

        verify { audioManager.skipToNext() }
        verify { audioManager.skipToPrevious() }
        // A negative position is clamped, as the reader's seek is.
        verify { audioManager.seekToTotal(0L) }
        verify { audioManager.setRepeat(repeat) }
        verify { audioManager.stop() }
    }
}
