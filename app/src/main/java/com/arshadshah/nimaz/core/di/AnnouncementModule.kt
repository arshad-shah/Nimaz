package com.arshadshah.nimaz.core.di

import com.arshadshah.nimaz.BuildConfig
import com.arshadshah.nimaz.data.announcement.AnnouncementChannelLabels
import com.arshadshah.nimaz.core.ui.R
import dagger.hilt.android.qualifiers.ApplicationContext
import android.content.Context
import com.arshadshah.nimaz.core.navigation.announcementRoute
import com.arshadshah.nimaz.data.repository.AnnouncementRepositoryImpl
import com.arshadshah.nimaz.domain.repository.AnnouncementRepository
import com.arshadshah.nimaz.domain.repository.SettingsRepository
import com.arshadshah.nimaz.domain.usecase.AnnouncementUseCases
import com.arshadshah.nimaz.domain.usecase.DismissAnnouncementUseCase
import com.arshadshah.nimaz.domain.usecase.ObserveActiveAnnouncementUseCase
import com.arshadshah.nimaz.domain.usecase.ObserveEventCardsUseCase
import com.arshadshah.nimaz.domain.usecase.ObserveLocalEventsUseCase
import com.arshadshah.nimaz.domain.usecase.ResolveAnnouncementRouteUseCase
import com.arshadshah.nimaz.domain.usecase.SetAnnouncementUseCase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AnnouncementModule {

    @Provides
    @Singleton
    fun provideAnnouncementRepository(impl: AnnouncementRepositoryImpl): AnnouncementRepository =
        impl

    @Provides
    @Singleton
    fun provideAnnouncementUseCases(repository: AnnouncementRepository): AnnouncementUseCases =
        AnnouncementUseCases(
            observeActiveAnnouncement = ObserveActiveAnnouncementUseCase(
                repository = repository,
                currentVersionCode = BuildConfig.VERSION_CODE,
            ),
            setAnnouncement = SetAnnouncementUseCase(repository),
            dismissAnnouncement = DismissAnnouncementUseCase(repository),
            resolveAnnouncementRoute = ResolveAnnouncementRouteUseCase(
                isKnownFeatureKey = { announcementRoute(it) != null },
            ),
        )

    /**
     * The announcements channel's labels, in the app's language. `AnnouncementBootstrap` lives in
     * `:core:data`, which cannot see `:core:ui`'s strings; read lazily so the channel picks up a
     * language change the next time it is created.
     */
    @Provides
    @Singleton
    fun provideAnnouncementChannelLabels(
        @ApplicationContext context: Context,
    ): AnnouncementChannelLabels = AnnouncementChannelLabels(
        name = { context.getString(R.string.notif_channel_announcements_name) },
        description = { context.getString(R.string.notif_channel_announcements_description) },
    )

    @Provides
    @Singleton
    fun provideObserveLocalEventsUseCase(
        settingsRepository: SettingsRepository,
    ): ObserveLocalEventsUseCase = ObserveLocalEventsUseCase(settingsRepository)

    @Provides
    @Singleton
    fun provideObserveEventCardsUseCase(
        observeLocalEvents: ObserveLocalEventsUseCase,
        announcementUseCases: AnnouncementUseCases,
    ): ObserveEventCardsUseCase = ObserveEventCardsUseCase(
        local = { observeLocalEvents() },
        observe = { announcementUseCases.observeActiveAnnouncement() },
    )
}
