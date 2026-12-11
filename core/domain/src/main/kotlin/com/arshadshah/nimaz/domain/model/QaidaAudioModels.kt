package com.arshadshah.nimaz.domain.model

/**
 * The Qaida tap-to-hear engine's state. Deliberately tiny beside the Quran's [AudioState]:
 * these are sub-second single clips, so there is no playlist position, duration or seek.
 */
data class QaidaAudioState(
    /** The `audio_key` of the clip currently loaded/playing, or null when idle. */
    val currentKey: String? = null,
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
)

/** Learning preferences are independent of progress and survive a journey reset. */
data class QaidaLearningSettings(
    val showTransliteration: Boolean = true,
    val slowPlayback: Boolean = false,
)
