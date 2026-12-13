package com.arshadshah.nimaz.data.audio

import kotlinx.coroutines.CancellationException
import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.R as AppR
import com.arshadshah.nimaz.core.common.ApplicationScope
import com.arshadshah.nimaz.core.common.IoDispatcher
import com.arshadshah.nimaz.core.common.childScope
import com.arshadshah.nimaz.core.monitoring.CrashReporter
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Foreground service for downloading adhan audio files.
 * Shows real-time progress in the notification with step indicators.
 */
@AndroidEntryPoint
class AdhanDownloadService : Service() {

    @Inject
    lateinit var adhanAudioManager: AdhanAudioManager

    @Inject
    @ApplicationScope
    lateinit var applicationScope: CoroutineScope

    @Inject
    @IoDispatcher
    lateinit var ioDispatcher: CoroutineDispatcher

    /**
     * A child of the application scope, so [onDestroy] can cancel this service's downloads and
     * nothing else. Lazy because the fields above are injected in `super.onCreate()`. Built here
     * rather than as `CoroutineScope(Dispatchers.IO)`, which ran on real threads a test could only
     * wait out with `Thread.sleep`.
     */
    private val serviceScope by lazy { applicationScope.childScope(ioDispatcher) }
    private var notificationManager: NotificationManager? = null

    companion object {
        private const val TAG = "AdhanDownloadService"
        const val CHANNEL_ID = "adhan_download_channel"
        const val NOTIFICATION_ID = 7777

        /**
         * Where the outcome goes — never [NOTIFICATION_ID]. That one belongs to the foreground
         * service, and stopping the service takes it away, so a result posted there flashed
         * and vanished: a failed download looked like a finished one (#736).
         */
        const val RESULT_NOTIFICATION_ID = 7778
        const val EXTRA_ADHAN_SOUND = "adhan_sound"
        const val ACTION_DOWNLOAD_DEFAULT = "com.arshadshah.nimaz.DOWNLOAD_DEFAULT_ADHAN"
        const val ACTION_DOWNLOAD_SELECTED = "com.arshadshah.nimaz.DOWNLOAD_SELECTED_ADHAN"

        fun downloadDefault(context: Context) {
            // Automatic, non-interactive maintenance download triggered during
            // app initialization. No user is watching for progress, and on a
            // cold start the main thread can be too busy to deliver
            // onStartCommand() — and therefore call startForeground() — within
            // the system's foreground-service start deadline, crashing with
            // ForegroundServiceDidNotStartInTimeException. That exception is
            // delivered asynchronously and cannot be caught at the call site, so
            // we skip the foreground service entirely and use WorkManager, the
            // supported mechanism for background work.
            AdhanDownloadWorker.enqueue(context, null)
        }

        fun downloadSelected(context: Context, adhanSound: AdhanSound) {
            val intent = Intent(context, AdhanDownloadService::class.java).apply {
                action = ACTION_DOWNLOAD_SELECTED
                putExtra(EXTRA_ADHAN_SOUND, adhanSound.name)
            }
            startServiceWithFallback(
                canStartForeground = isAppInForeground(),
                start = { startForegroundCompat(context, intent) },
                fallback = { AdhanDownloadWorker.enqueue(context, adhanSound) }
            )
        }

        private fun startForegroundCompat(context: Context, intent: Intent) {
            context.startForegroundService(intent)
        }

        /**
         * Whether the app process is currently in the foreground and may
         * therefore reliably start a foreground service.
         *
         * Foreground starts from the background are the source of two distinct
         * Android 12+ crashes: [android.app.ForegroundServiceStartNotAllowedException]
         * (thrown synchronously at the call site) and
         * [android.app.ForegroundServiceDidNotStartInTimeException] (thrown
         * asynchronously on the main thread when startForeground() is not reached
         * within the system deadline, and therefore impossible to catch). Gating
         * the start on foreground importance avoids both, sending background
         * triggers (e.g. boot) to the WorkManager fallback instead.
         */
        private fun isAppInForeground(): Boolean {
            val state = ActivityManager.RunningAppProcessInfo()
            ActivityManager.getMyMemoryState(state)
            return state.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
        }

        /**
         * Launches the foreground download service via [start] when
         * [canStartForeground] is true, degrading to [fallback] (a background
         * WorkManager job) when the app is not in the foreground or when the
         * foreground start is rejected at the call site.
         *
         * Visible for testing.
         */
        internal fun startServiceWithFallback(
            canStartForeground: Boolean,
            start: () -> Unit,
            fallback: () -> Unit
        ) {
            if (!canStartForeground) {
                Log.d(TAG, "App not in foreground; using background download")
                fallback()
                return
            }
            try {
                start()
            } catch (e: Exception) {
                Log.w(TAG, "Foreground service start not allowed; using background download", e)
                fallback()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(NotificationManager::class.java)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val initialNotification = buildNotification(
            title = getString(R.string.adhan_download_preparing),
            subtitle = null,
            progress = -1 // indeterminate
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                initialNotification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, initialNotification)
        }

        when (intent?.action) {
            ACTION_DOWNLOAD_DEFAULT -> downloadDefaultAdhan(startId)
            ACTION_DOWNLOAD_SELECTED -> {
                val soundName = intent.getStringExtra(EXTRA_ADHAN_SOUND)
                if (soundName != null) {
                    downloadSelectedAdhan(AdhanSound.fromName(soundName), startId)
                } else {
                    stopSelf()
                }
            }

            else -> stopSelf()
        }

        return START_NOT_STICKY
    }

    /**
     * `stopSelf(startId)`, not `stopSelf()`, in both: the first download to finish used to stop
     * the service, and `onDestroy` cancelled whichever download was still running.
     */
    private fun downloadDefaultAdhan(startId: Int) {
        serviceScope.launch {
            try {
                adhanAudioManager.cleanupTempFiles()
                val sound = AdhanSound.MISHARY
                val results = downloadBothVariants(sound)
                ensureBeepExists()
                showCompletionNotification(sound.displayName, results)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                CrashReporter.recordException(e)
                Log.e(TAG, "Download service error", e)
                showErrorNotification()
            } finally {
                stopSelf(startId)
            }
        }
    }

    private fun downloadSelectedAdhan(sound: AdhanSound, startId: Int) {
        serviceScope.launch {
            try {
                adhanAudioManager.cleanupTempFiles()
                val results = downloadBothVariants(sound)
                ensureBeepExists()
                showCompletionNotification(sound.displayName, results)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                CrashReporter.recordException(e)
                Log.e(TAG, "Download service error", e)
                showErrorNotification()
            } finally {
                stopSelf(startId)
            }
        }
    }

    private data class DownloadResults(
        val regularSuccess: Boolean,
        val fajrSuccess: Boolean
    )

    private suspend fun downloadBothVariants(sound: AdhanSound): DownloadResults {
        val totalSteps = 2
        var regularSuccess = adhanAudioManager.isDownloaded(sound, false)
        var fajrSuccess = adhanAudioManager.isDownloaded(sound, true)

        // Step 1: Regular variant
        if (!regularSuccess) {
            updateProgressNotification(
                muezzinName = sound.displayName,
                step = 1,
                totalSteps = totalSteps,
                variantLabel = getString(R.string.adhan_variant_regular),
                progress = 0
            )

            regularSuccess = adhanAudioManager.downloadAdhan(sound, false) { progress ->
                updateProgressNotification(
                    muezzinName = sound.displayName,
                    step = 1,
                    totalSteps = totalSteps,
                    variantLabel = getString(R.string.adhan_variant_regular),
                    progress = progress
                )
            }

            if (regularSuccess && !adhanAudioManager.isDownloaded(sound, false)) {
                Log.e(TAG, "Regular variant reported success but file is invalid")
                regularSuccess = false
            }
        }

        // Step 2: Fajr variant
        if (!fajrSuccess) {
            updateProgressNotification(
                muezzinName = sound.displayName,
                step = 2,
                totalSteps = totalSteps,
                variantLabel = getString(R.string.adhan_variant_fajr),
                progress = 0
            )

            fajrSuccess = adhanAudioManager.downloadAdhan(sound, true) { progress ->
                updateProgressNotification(
                    muezzinName = sound.displayName,
                    step = 2,
                    totalSteps = totalSteps,
                    variantLabel = getString(R.string.adhan_variant_fajr),
                    progress = progress
                )
            }

            if (fajrSuccess && !adhanAudioManager.isDownloaded(sound, true)) {
                Log.e(TAG, "Fajr variant reported success but file is invalid")
                fajrSuccess = false
            }
        }

        return DownloadResults(regularSuccess, fajrSuccess)
    }

    private suspend fun ensureBeepExists() {
        if (!adhanAudioManager.isDownloaded(AdhanSound.SIMPLE_BEEP, false)) {
            val success = adhanAudioManager.downloadAdhan(AdhanSound.SIMPLE_BEEP, false)
            if (!success) Log.e(TAG, "Failed to generate beep sound")
        }
    }

    // --- Notification builders ---

    private fun updateProgressNotification(
        muezzinName: String,
        step: Int,
        totalSteps: Int,
        variantLabel: String,
        progress: Int
    ) {
        val title = getString(R.string.adhan_download_title, muezzinName)
        val subtitle = getString(R.string.adhan_download_step, step, totalSteps, variantLabel)
        val notification = buildNotification(title, subtitle, progress)
        notificationManager?.notify(NOTIFICATION_ID, notification)
    }

    private fun showCompletionNotification(muezzinName: String, results: DownloadResults) {
        val (title, subtitle) = when {
            results.regularSuccess && results.fajrSuccess -> Pair(
                getString(R.string.adhan_download_complete),
                getString(R.string.adhan_download_complete_subtitle, muezzinName)
            )

            results.regularSuccess || results.fajrSuccess -> Pair(
                getString(R.string.adhan_download_partial),
                getString(R.string.adhan_download_partial_subtitle, muezzinName)
            )

            else -> Pair(
                getString(R.string.adhan_download_failed),
                getString(R.string.adhan_download_failed_subtitle)
            )
        }

        val notification = buildNotification(title, subtitle, progress = 100, ongoing = false)
        notificationManager?.notify(RESULT_NOTIFICATION_ID, notification)
    }

    private fun showErrorNotification() {
        val notification = buildNotification(
            title = getString(R.string.adhan_download_failed),
            subtitle = getString(R.string.adhan_download_failed_subtitle),
            progress = 100,
            ongoing = false
        )
        notificationManager?.notify(RESULT_NOTIFICATION_ID, notification)
    }

    /**
     * Builds a download notification.
     * @param progress 0-100 for determinate, -1 for indeterminate, 100 for complete (no bar).
     * @param ongoing true while downloading, false for completion/error.
     */
    private fun buildNotification(
        title: String,
        subtitle: String?,
        progress: Int,
        ongoing: Boolean = true
    ): Notification {
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(AppR.drawable.ic_stat_nimaz)
            .setContentTitle(title)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(ongoing)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)

        if (subtitle != null) {
            builder.setContentText(subtitle)
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(subtitle))
        }

        when {
            progress == -1 -> {
                // Indeterminate
                builder.setProgress(100, 0, true)
            }

            progress < 100 -> {
                // Determinate progress bar
                builder.setProgress(100, progress, false)
            }

            else -> {
                // Complete — no progress bar
                builder.setProgress(0, 0, false)
                builder.setAutoCancel(true)
            }
        }

        return builder.build()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.adhan_download_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.adhan_download_channel_description)
            setShowBadge(false)
            setSound(null, null)
        }
        notificationManager?.createNotificationChannel(channel)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
