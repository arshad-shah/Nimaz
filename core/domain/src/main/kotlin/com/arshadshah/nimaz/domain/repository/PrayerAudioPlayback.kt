package com.arshadshah.nimaz.domain.repository

import com.arshadshah.nimaz.domain.model.PrayerAudio
import com.arshadshah.nimaz.domain.model.PrayerAudioState
import kotlinx.coroutines.flow.StateFlow

/**
 * Learn to Pray's spoken recitations, one clip at a time. Screen-scoped: each lesson gets its own
 * player and releases it when it is done. The ExoPlayer implementation, `PrayerAudioManager`, is
 * `:feature:content`'s and is bound there.
 */
interface PrayerAudioPlayback {
    val state: StateFlow<PrayerAudioState>

    /** Plays [clip], or stops it if it is the one already playing. */
    fun toggle(clip: PrayerAudio)
    fun stop()
    fun release()
}
