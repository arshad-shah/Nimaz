package com.arshadshah.nimaz.presentation.viewmodel.quran

import com.arshadshah.nimaz.domain.model.RecitationRepeat
import com.arshadshah.nimaz.domain.model.RecitationSpeed

/**
 * The recitation player's transport controls.
 *
 * Two surfaces draw the same player: the reader, and the Browse list's recitation bar. Both
 * hand these straight to the one `QuranPlayback`, so they are one event family —
 * [QuranRecitationViewModel] takes exactly these, and [QuranReaderViewModel] takes them as part
 * of [QuranReaderEvent] — rather than a copy per screen.
 */
sealed interface QuranRecitationEvent : QuranReaderEvent {
    /** Scrub to a position in the *whole surah*, which is what the seek rail measures. */
    data class SeekAudioTo(val positionMs: Long) : QuranRecitationEvent
    data object NextAyahAudio : QuranRecitationEvent
    data object PreviousAyahAudio : QuranRecitationEvent

    /** Repeat a verse N times, a range, or the whole surah. */
    data class SetRecitationRepeat(val repeat: RecitationRepeat) : QuranRecitationEvent

    /** 0.75x / 1x / 1.25x / 1.5x. Not persisted — it belongs to the sitting. */
    data class SetPlaybackSpeed(val speed: RecitationSpeed) : QuranRecitationEvent

    /** Whether the reader scrolls (or turns pages) to keep the recited verse visible. */
    data class SetFollowAlong(val enabled: Boolean) : QuranRecitationEvent

    data object PauseAudio : QuranRecitationEvent
    data object ResumeAudio : QuranRecitationEvent
    data object StopAudio : QuranRecitationEvent
}
