package com.arshadshah.nimaz.core.di

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import com.arshadshah.nimaz.data.audio.PrayerAudioManager
import com.arshadshah.nimaz.data.audio.QaidaAudioManager
import com.arshadshah.nimaz.data.audio.QaidaLessonAudioStore
import com.arshadshah.nimaz.data.qaida.QaidaJourneyStore
import com.arshadshah.nimaz.domain.repository.PrayerAudioPlayback
import com.arshadshah.nimaz.domain.repository.QaidaJourneyRepository
import com.arshadshah.nimaz.domain.repository.QaidaLessonAudioRepository
import com.arshadshah.nimaz.domain.repository.QaidaPlayback
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * The Qaida's and Learn to Pray's on-device engines, bound to their `:core:domain` ports here
 * because this module owns the implementations (rule 5). The three Qaida classes are
 * `@Singleton` themselves; `PrayerAudioManager` is unscoped on purpose — each lesson screen gets
 * its own player and releases it in `onCleared`.
 */
@Module
@InstallIn(SingletonComponent::class)
@OptIn(UnstableApi::class)
abstract class ContentAudioModule {

    @Binds
    abstract fun bindQaidaPlayback(impl: QaidaAudioManager): QaidaPlayback

    @Binds
    abstract fun bindQaidaLessonAudio(impl: QaidaLessonAudioStore): QaidaLessonAudioRepository

    @Binds
    abstract fun bindQaidaJourney(impl: QaidaJourneyStore): QaidaJourneyRepository

    @Binds
    abstract fun bindPrayerAudio(impl: PrayerAudioManager): PrayerAudioPlayback
}
