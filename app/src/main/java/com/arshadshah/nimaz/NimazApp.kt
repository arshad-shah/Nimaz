package com.arshadshah.nimaz

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.arshadshah.nimaz.core.init.AppInitializer
import com.arshadshah.nimaz.core.init.FirstActivityCallbacks
import com.arshadshah.nimaz.core.monitoring.AppAnalytics
import com.arshadshah.nimaz.core.monitoring.CrashReporter
import com.arshadshah.nimaz.data.local.database.NimazDatabase
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class NimazApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var appInitializer: AppInitializer

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        AppAnalytics.init(this)
        CrashReporter.log("NimazApp.onCreate")
        CrashReporter.setCustomKey("db_schema_version", NimazDatabase.SCHEMA_VERSION)
        // Every start, with or without a screen: the language and the preference migration a
        // receiver needs. The rest waits for the first Activity, which an alarm, widget or push
        // start never creates (D9).
        appInitializer.initializeProcess()
        registerActivityLifecycleCallbacks(FirstActivityCallbacks { appInitializer.initialize() })
    }
}
