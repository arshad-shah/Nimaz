package com.arshadshah.nimaz.presentation.viewmodel.quran

import androidx.lifecycle.ViewModel
import com.arshadshah.nimaz.core.monitoring.Telemetry
import com.arshadshah.nimaz.domain.model.AudioState
import com.arshadshah.nimaz.domain.repository.QuranPlayback
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/**
 * The Browse list's recitation bar: the player's state, and its transport controls.
 *
 * Browse used to resolve the whole home-and-reader `QuranViewModel` (#722) for this — nine
 * collectors to draw a bar that reads one `StateFlow`. It starts none: the bar reports on the
 * one `@Singleton` player, whoever started it (surah info's "Listen", or a reader).
 */
@HiltViewModel
class QuranRecitationViewModel @Inject constructor(
    // The `:core:domain` port, not `QuranAudioManager` — see `QuranPlayback`.
    private val audioManager: QuranPlayback,
    private val telemetry: Telemetry,
) : ViewModel() {

    val audioState: StateFlow<AudioState> = audioManager.audioState

    fun onEvent(event: QuranRecitationEvent) = audioManager.handle(event, telemetry)

    // Intentionally do NOT release the audio manager here: it is @Singleton and outlives any
    // one screen's ViewModel. The foreground service owns the playback lifecycle.
}
