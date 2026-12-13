package com.arshadshah.nimaz.data.audio

import com.arshadshah.nimaz.core.monitoring.AppAnalytics
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.arshadshah.nimaz.R
import com.arshadshah.nimaz.core.ui.R as CoreUiR
import com.arshadshah.nimaz.core.monitoring.CrashReporter
import com.arshadshah.nimaz.core.util.PrayerNotificationScheduler
import com.arshadshah.nimaz.presentation.theme.NimazPalette
import dagger.hilt.android.AndroidEntryPoint
import java.io.File
import javax.inject.Inject

/**
 * Foreground service for playing adhan audio.
 * Uses ExoPlayer with Media3 MediaSession for lock screen controls and media-style notification.
 */
@AndroidEntryPoint
class AdhanPlaybackService : Service() {

    @Inject
    lateinit var adhanAudioManager: AdhanAudioManager

    private var exoPlayer: ExoPlayer? = null
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var wakeLock: PowerManager.WakeLock? = null

    // Prayer notification content to merge into the service notification
    private var notificationTitle: String = ""
    private var notificationMessage: String = ""
    private var notificationColor: Int = 0
    private var currentPrayerName: String = "Prayer"

    /** Whether the prayer notification is still attached to this service as its foreground one. */
    private var isForeground = false

    /** The user's vibration preference, carried by the play intent. */
    private var vibrate: Boolean = true

    companion object {
        const val NOTIFICATION_ID = 6666

        const val ACTION_PLAY = "com.arshadshah.nimaz.ACTION_PLAY_ADHAN"
        const val ACTION_STOP = "com.arshadshah.nimaz.ACTION_STOP_ADHAN"

        /**
         * The playing notification was swiped away (#735). Unlike [ACTION_STOP], nothing is
         * re-posted: the swipe *is* the user's dismissal — the deliberate way to stop an adhan
         * (tapping opens the app and keeps it playing, by the owner's decision on #713).
         */
        const val ACTION_DISMISS = "com.arshadshah.nimaz.ACTION_DISMISS_ADHAN"

        const val EXTRA_ADHAN_SOUND = "adhan_sound"
        const val EXTRA_IS_FAJR = "is_fajr"
        const val EXTRA_PRAYER_NAME = "prayer_name"
        const val EXTRA_PRAYER_TYPE = "prayer_type"
        const val EXTRA_PRAYER_TIME = "prayer_time"
        const val EXTRA_NOTIFICATION_TITLE = "notification_title"
        const val EXTRA_NOTIFICATION_MESSAGE = "notification_message"
        const val EXTRA_NOTIFICATION_COLOR = "notification_color"
        const val EXTRA_VIBRATE = "vibrate"

        /**
         * Start playing adhan for a prayer notification.
         * The service notification will serve as both the prayer notification and adhan playback notification.
         */
        /**
         * Start the adhan, and say whether Android allowed it.
         *
         * A broadcast may start a foreground service from the background only when an *exact*
         * alarm delivered it. The inexact fallback `armAlarm` uses when exact alarms are not
         * allowed earns no such exemption, so Android 12+ refuses the start with
         * `ForegroundServiceStartNotAllowedException` (an [IllegalStateException]). That is an
         * expected outcome, not a crash: the caller posts the prayer notification instead
         * (#739).
         */
        fun playAdhan(
            context: Context,
            adhanSound: AdhanSound,
            isFajr: Boolean,
            prayerName: String,
            prayerType: String = "",
            prayerTime: String = "",
            notificationTitle: String = "",
            notificationMessage: String = "",
            notificationColor: Int = 0,
            vibrate: Boolean = true,
        ): Boolean {
            val intent = Intent(context, AdhanPlaybackService::class.java).apply {
                action = ACTION_PLAY
                putExtra(EXTRA_ADHAN_SOUND, adhanSound.name)
                putExtra(EXTRA_IS_FAJR, isFajr)
                putExtra(EXTRA_PRAYER_NAME, prayerName)
                putExtra(EXTRA_PRAYER_TYPE, prayerType)
                putExtra(EXTRA_PRAYER_TIME, prayerTime)
                putExtra(EXTRA_NOTIFICATION_TITLE, notificationTitle)
                putExtra(EXTRA_NOTIFICATION_MESSAGE, notificationMessage)
                putExtra(EXTRA_NOTIFICATION_COLOR, notificationColor)
                putExtra(EXTRA_VIBRATE, vibrate)
            }
            return try {
                context.startForegroundService(intent)
                true
            } catch (e: IllegalStateException) {
                AppAnalytics.logError("adhan_start_refused", e.javaClass.simpleName, e.message)
                false
            }
        }

        /**
         * Stop any currently playing adhan.
         */
        fun stopAdhan(context: Context) {
            val intent = Intent(context, AdhanPlaybackService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    override fun onCreate() {
        super.onCreate()
        PrayerNotificationScheduler.createAdhanChannels(this)
        audioManager = getSystemService(AUDIO_SERVICE) as AudioManager

        // Acquire wake lock to keep CPU running during playback
        val powerManager = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "nimaz:adhan_playback"
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY -> {
                val soundName = intent.getStringExtra(EXTRA_ADHAN_SOUND) ?: AdhanSound.MISHARY.name
                val isFajr = intent.getBooleanExtra(EXTRA_IS_FAJR, false)
                val prayerName = intent.getStringExtra(EXTRA_PRAYER_NAME) ?: "Prayer"

                // Store prayer notification content for merged notification
                currentPrayerName = prayerName
                notificationTitle = intent.getStringExtra(EXTRA_NOTIFICATION_TITLE).orEmpty()
                notificationMessage = intent.getStringExtra(EXTRA_NOTIFICATION_MESSAGE).orEmpty()
                notificationColor = intent.getIntExtra(EXTRA_NOTIFICATION_COLOR, 0)
                vibrate = intent.getBooleanExtra(EXTRA_VIBRATE, true)

                // Foreground first, before anything can fail. The service was started with
                // startForegroundService, and stopping without having called startForeground
                // is a crash on Android 12+ — at prayer time (S7).
                goForeground(prayerName)

                val adhanSound = AdhanSound.fromName(soundName)
                startPlayback(adhanSound, isFajr, prayerName)
            }

            ACTION_STOP -> {
                // The playing notification is also the prayer notification. Stopping the sound
                // must not take the reminder out of the shade with it.
                stopPlayback()
                if (isForeground) leavePrayerNotificationAndStop(currentPrayerName) else stopSelf()
            }

            ACTION_DISMISS -> {
                // The user already took the notification away: stop the sound and leave the
                // shade empty. ACTION_STOP re-posted it, so a swipe on Android 14+ came back.
                stopPlayback()
                isForeground = false
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }

            else -> {
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private var fallbackFile: File? = null
    private var fallbackPrayerName: String? = null

    private fun isValidAudioFile(file: File): Boolean {
        return file.exists() && file.length() > 1000 // Must be > 1KB to be a real audio file
    }

    private fun startPlayback(adhanSound: AdhanSound, isFajr: Boolean, prayerName: String) {
        // Stop any existing playback
        stopPlayback()

        val adhanDir = File(filesDir, "adhan")
        val primaryFile = File(adhanDir, adhanSound.getFileName(isFajr))

        // Fallback to beep sound — never fall back to the wrong adhan variant
        // (e.g. playing fajr adhan at Dhuhr is incorrect)
        val beepFile = File(adhanDir, AdhanSound.SIMPLE_BEEP.getFileName(false))
        fallbackFile = if (isValidAudioFile(beepFile)) beepFile else null
        fallbackPrayerName = prayerName

        if (isValidAudioFile(primaryFile)) {
            android.util.Log.d(
                "AdhanPlayback",
                "Playing primary file: ${primaryFile.name} (isFajr=$isFajr)"
            )
            playFile(primaryFile, prayerName)
            return
        }

        // Primary file missing or corrupt — fall back to beep, NOT the other variant
        android.util.Log.w(
            "AdhanPlayback",
            "Primary file invalid: ${primaryFile.name} (exists=${primaryFile.exists()}, size=${if (primaryFile.exists()) primaryFile.length() else 0})"
        )

        if (isValidAudioFile(beepFile)) {
            android.util.Log.d("AdhanPlayback", "Falling back to beep sound")
            fallbackFile = null // Already using fallback
            playFile(beepFile, prayerName)
            return
        }

        android.util.Log.w(
            "AdhanPlayback",
            "No valid adhan or beep file found for ${adhanSound.name}"
        )
        leavePrayerNotificationAndStop(prayerName)
    }

    private fun goForeground(prayerName: String) {
        isForeground = true
        currentPrayerName = prayerName
        val notifId = prayerName.hashCode()
        val notification = createPlaybackNotification(prayerName)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(notifId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(notifId, notification)
        }
    }

    /**
     * Nothing can be played, but this notification is also the prayer notification: detach it
     * from the service so it stays in the shade, drop the Stop action that would now do nothing,
     * and stop.
     */
    private fun leavePrayerNotificationAndStop(prayerName: String) {
        isForeground = false
        stopForeground(STOP_FOREGROUND_DETACH)
        getSystemService(android.app.NotificationManager::class.java).notify(
            prayerName.hashCode(),
            createPlaybackNotification(prayerName, playing = false),
        )
        stopSelf()
    }

    private fun playFile(audioFile: File, prayerName: String) {
        try {
            // Acquire wake lock
            wakeLock?.acquire(10 * 60 * 1000L) // 10 minutes max

            // Request audio focus
            requestAudioFocus()

            // Create ExoPlayer with alarm audio attributes
            val player = ExoPlayer.Builder(this)
                .setAudioAttributes(
                    androidx.media3.common.AudioAttributes.Builder()
                        .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MUSIC)
                        .setUsage(androidx.media3.common.C.USAGE_ALARM)
                        .build(),
                    false // don't handle audio focus via ExoPlayer — we manage it ourselves
                )
                .setWakeMode(androidx.media3.common.C.WAKE_MODE_LOCAL)
                .build()

            player.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED) {
                        // Detach, don't stop: stopping a foreground service removes its
                        // notification, and this one is the only prayer notification there is.
                        stopPlayback()
                        leavePrayerNotificationAndStop(prayerName)
                    }
                }

                override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                    android.util.Log.e("AdhanPlayback", "Playback error: ${error.message}")
                    // Try fallback file if primary failed (e.g. corrupted Fajr variant)
                    val fb = fallbackFile
                    val fbName = fallbackPrayerName
                    if (fb != null && fbName != null) {
                        android.util.Log.d("AdhanPlayback", "Trying fallback: ${fb.name}")
                        fallbackFile = null // Prevent infinite retry
                        stopPlayback()
                        playFile(fb, fbName)
                    } else {
                        stopPlayback()
                        leavePrayerNotificationAndStop(prayerName)
                    }
                }
            })

            exoPlayer = player

            // Set media item
            val mediaItem = MediaItem.Builder()
                .setUri(audioFile.toURI().toString())
                .build()

            player.setMediaItem(mediaItem)
            player.prepare()
            player.play()
        } catch (e: Exception) {
            CrashReporter.recordException(e)
            e.printStackTrace()
            stopPlayback()
            leavePrayerNotificationAndStop(prayerName)
        }
    }

    private fun stopPlayback() {
        try {
            exoPlayer?.stop()
            exoPlayer?.release()
            exoPlayer = null
        } catch (e: Exception) {
            CrashReporter.recordException(e)
            e.printStackTrace()
        }

        // Release audio focus
        abandonAudioFocus()

        // Release wake lock
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (e: Exception) {
            CrashReporter.recordException(e)
            e.printStackTrace()
        }
    }

    private fun requestAudioFocus() {
        audioFocusRequest =
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .build()
        audioFocusRequest?.let { audioManager?.requestAudioFocus(it) }
    }

    private fun abandonAudioFocus() {
        audioFocusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
    }

    /** The service's notification; [playing] false leaves out the Stop action. */
    private fun createPlaybackNotification(prayerName: String, playing: Boolean = true): Notification {
        // Create stop action intent
        val stopIntent = Intent(this, AdhanPlaybackService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            0,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Swiping the notification away stops the adhan and leaves nothing behind (#735)
        val dismissIntent = Intent(this, AdhanPlaybackService::class.java).apply {
            action = ACTION_DISMISS
        }
        val dismissPendingIntent = PendingIntent.getService(
            this,
            1,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Create open app intent
        val openAppIntent = packageManager.getLaunchIntentForPackage(packageName)
        val openAppPendingIntent = openAppIntent?.let {
            PendingIntent.getActivity(
                this,
                0,
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        // Use prayer notification content if available, otherwise fallback
        val title = notificationTitle.ifEmpty {
            getString(CoreUiR.string.notif_adhan_fallback_title, prayerName)
        }
        val message = notificationMessage.ifEmpty { getString(CoreUiR.string.notif_adhan_tap_to_stop) }

        // Style the "Stop Adhan" action text in the brand's red
        val stopLabel = SpannableString(getString(CoreUiR.string.notif_adhan_stop)).apply {
            setSpan(ForegroundColorSpan(NimazPalette.Red600.toArgb()), 0, length, 0)
        }

        // A soundless channel — the adhan is the sound — chosen by the vibration preference.
        val channelId = PrayerNotificationScheduler.channelForAdhan(vibrate)

        val builder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_stat_nimaz)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(false)
            .setContentIntent(openAppPendingIntent)
            .apply {
                // Only while playing: the detached reminder left after a stop has no service
                // behind it, and swiping that away should not start one.
                if (playing) setDeleteIntent(dismissPendingIntent)
            }
            .setColorized(notificationColor != 0)
            .apply {
                if (notificationColor != 0) setColor(notificationColor)
            }
        if (playing) {
            builder.addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                stopLabel,
                stopPendingIntent
            )
        }

        builder.setStyle(NotificationCompat.BigTextStyle().bigText(message))

        return builder.build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        stopPlayback()
    }
}
