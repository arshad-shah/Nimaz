package com.arshadshah.nimaz.core.di

import com.arshadshah.nimaz.core.common.ApplicationScope
import com.arshadshah.nimaz.core.common.DefaultDispatcher
import com.arshadshah.nimaz.core.common.IoDispatcher
import com.arshadshah.nimaz.core.common.MainDispatcher
import com.arshadshah.nimaz.domain.time.SystemZoneClock
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * The JVM values that stayed in `:app` when PR 22 of #551 dissolved `core/di`: the three
 * dispatchers, the application scope, and the `Clock`.
 *
 * The qualifiers are declared in `:core:domain` (package `core.common`), and `SingletonComponent`
 * is what says *where* these install — so the natural home would be a lower module. Neither
 * `:core:common` nor `:core:domain` exists to hold `Dispatchers.*` bindings, and adding a KSP
 * processor to a module for five one-line `@Provides` costs more build time than the tidiness is
 * worth. `TimeBindingsModule` did move: `SystemTodayProvider` is a `:core:domain` type, so its
 * binding sits beside it.
 *
 * **This is the one place production code builds a `CoroutineScope`.** Everything that needs work
 * to outlive its caller injects [provideApplicationScope]; see `ApplicationScope`.
 */
@Module
@InstallIn(SingletonComponent::class)
object TimeModule {

    /**
     * [SystemZoneClock], never `Clock.systemDefaultZone()`: that reads the zone once, and as a
     * singleton "once" is process start — after a time-zone change every injectee went on
     * computing today in the old zone until the process died (#696).
     */
    @Provides
    @Singleton
    fun provideClock(): java.time.Clock = SystemZoneClock

    @Provides
    @DefaultDispatcher
    fun provideDefaultDispatcher(): CoroutineDispatcher = Dispatchers.Default

    @Provides
    @IoDispatcher
    fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides
    @MainDispatcher
    fun provideMainDispatcher(): CoroutineDispatcher = Dispatchers.Main

    /**
     * A `SupervisorJob`, so one failed launch does not cancel every other; on `@IoDispatcher`,
     * because everything that uses it — receivers, start-up, widget writes — reads DataStore or
     * the database. A class that needs another thread takes a `childScope(dispatcher)`.
     */
    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
    ): CoroutineScope = CoroutineScope(SupervisorJob() + ioDispatcher)
}
