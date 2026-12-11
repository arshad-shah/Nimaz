package com.arshadshah.nimaz.data.qaida

import android.content.Context
import com.arshadshah.nimaz.domain.model.QaidaLearningSettings
import com.arshadshah.nimaz.domain.repository.QaidaJourneyRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The Qaida's on-device learning settings and where the learner is in each lesson. No account,
 * network calls or microphone scoring. Stars and progress are the user database's `progress` rows.
 */
@Singleton
class QaidaJourneyStore @Inject constructor(@ApplicationContext context: Context) : QaidaJourneyRepository {
    private val preferences = context.getSharedPreferences("qaida_journey_v2", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(QaidaLearningSettings(
        showTransliteration = preferences.getBoolean("setting_transliteration", true),
        slowPlayback = preferences.getBoolean("setting_slow", false),
    ))
    override val settings = _settings.asStateFlow()
    override fun updateSettings(value: QaidaLearningSettings) {
        preferences.edit().putBoolean("setting_transliteration", value.showTransliteration)
            .putBoolean("setting_slow", value.slowPlayback).apply()
        _settings.value = value
    }
    override fun resumeCell(lessonId: Int): Int? = preferences.getInt("resume_$lessonId", -1).takeIf { it >= 0 }
    override fun setResume(lessonId: Int, cellId: Int) { preferences.edit().putInt("resume_$lessonId",cellId).apply() }
    /**
     * Clears everything but the learning settings: the resume points, and the `cell_*` /
     * `today_*` entries older builds wrote for the self-check review schedule, which nothing
     * reads or writes any more.
     */
    override fun reset() {
        val edit = preferences.edit()
        preferences.all.keys.filterNot { it.startsWith("setting_") }.forEach(edit::remove)
        edit.apply()
    }
}

