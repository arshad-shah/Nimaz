package com.arshadshah.nimaz.domain.repository

import com.arshadshah.nimaz.domain.model.QaidaAudioState
import com.arshadshah.nimaz.domain.model.QaidaLearningSettings
import com.arshadshah.nimaz.domain.model.QaidaLessonContent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * The Qaida's three on-device engines, as `QaidaReaderViewModel` drives them.
 *
 * The implementations — ExoPlayer, the verified clip cache, a `SharedPreferences` file — live in
 * `:feature:content`'s `data/`, the only module that uses them, and are bound there. The
 * ViewModel used to inject them as concrete classes, two of them nullable with `= null` defaults
 * so a test could leave them out, which gave it a second code path for every call.
 */
interface QaidaPlayback {
    val state: StateFlow<QaidaAudioState>

    /** The key of every clip that played **to its end** — never one stopped or replaced. */
    val completions: Flow<String>

    fun play(key: String)
    fun playSequence(keys: List<String>)
    fun stop()
    fun setSlow(slow: Boolean)
}

/** A lesson's recordings: fetched, verified against the content, and cached. */
interface QaidaLessonAudioRepository {
    /** True when every clip of [content] is on the device and verified. */
    suspend fun prepare(
        content: QaidaLessonContent,
        refresh: Boolean = false,
        onProgress: (completed: Int, total: Int) -> Unit = { _, _ -> },
    ): Boolean

    suspend fun sizeBytes(): Long
    suspend fun clear()
}

/** The learning settings and each lesson's resume cell. Stars are the `progress` rows. */
interface QaidaJourneyRepository {
    val settings: StateFlow<QaidaLearningSettings>
    fun updateSettings(value: QaidaLearningSettings)
    fun resumeCell(lessonId: Int): Int?
    fun setResume(lessonId: Int, cellId: Int)

    /** Clears the resume points; the learning settings survive a journey reset. */
    fun reset()
}
