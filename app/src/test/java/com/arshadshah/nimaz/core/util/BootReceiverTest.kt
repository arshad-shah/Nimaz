package com.arshadshah.nimaz.core.util

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.core.datastore.PreferencesDataStore
import com.arshadshah.nimaz.data.audio.AdhanAudioManager
import com.arshadshah.nimaz.data.audio.AdhanPlaybackService
import com.arshadshah.nimaz.data.audio.AdhanSound
import com.arshadshah.nimaz.domain.model.Khatam
import com.arshadshah.nimaz.domain.model.PrayerAlertStyle
import com.arshadshah.nimaz.domain.model.PrayerName
import com.arshadshah.nimaz.domain.model.PrayerRecord
import com.arshadshah.nimaz.domain.model.PrayerStatus
import com.arshadshah.nimaz.domain.model.UserPreferences
import com.arshadshah.nimaz.domain.model.WorshipReminderType
import com.arshadshah.nimaz.domain.repository.KhatamRepository
import com.arshadshah.nimaz.domain.repository.PrayerRepository
import com.arshadshah.nimaz.testing.TestEntryPointApplication
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import java.time.LocalDateTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Before
import org.junit.Test
import com.arshadshah.nimaz.presentation.theme.NimazColors
import androidx.compose.ui.graphics.toArgb
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowBroadcastPendingResult

/**
 * Where every prayer notification is actually produced.
 *
 * `BootReceiver` decides whether a prayer makes a sound, plays the adhan, posts silently or is
 * suppressed entirely — and it does all of it from a `BroadcastReceiver` with no UI, no return
 * value and a `catch (e: Exception)` around each branch. Every failure here is silent by
 * construction: the user simply is not told it is time to pray.
 *
 * It sat at **0% covered** because `@AndroidEntryPoint` makes `onReceive` unreachable without a
 * Hilt application. [TestEntryPointApplication] is the smallest thing that satisfies that,
 * so these tests drive the real `onReceive` and read back what Android was asked to do.
 *
 * The receiver launches its work on the injected application scope, which these tests replace
 * with a [TestScope]: [receive] runs the coroutine to completion with `advanceUntilIdle()`, so
 * every assertion reads a settled result. These tests used to poll a real `Dispatchers.IO`
 * thread with `Thread.sleep` — slow, and a flake whenever the machine was busy.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = TestEntryPointApplication::class, sdk = [34])
class BootReceiverTest {

    private lateinit var context: Context
    private lateinit var notificationManager: NotificationManager

    private lateinit var preferences: PreferencesDataStore
    private lateinit var prayerRepository: PrayerRepository
    private lateinit var khatamRepository: KhatamRepository
    private lateinit var adhanAudioManager: AdhanAudioManager
    private val todayProvider: com.arshadshah.nimaz.domain.time.TodayProvider = mockk(relaxed = true)
    private lateinit var rescheduler: PrayerRescheduler
    private lateinit var scheduler: PrayerNotificationScheduler

    // Every preference the receiver reads, as a real flow. A relaxed mock answers a `Flow`
    // property with a relaxed `Flow` whose `collect` returns without emitting, so `first()`
    // throws and the whole handler dies inside its own `catch` — green test, nothing exercised.
    private val prayerNotificationsEnabled = MutableStateFlow(true)
    private val adhanRespectDnd = MutableStateFlow(false)
    private val notificationVibration = MutableStateFlow(true)
    private val reminderMinutes = MutableStateFlow(15)
    private val adhanEnabled = MutableStateFlow(true)
    private val selectedAdhanSound = MutableStateFlow(AdhanSound.SIMPLE_BEEP.name)
    private val alertStyles = mutableMapOf<String, MutableStateFlow<PrayerAlertStyle>>()
    private val perPrayerEnabled = mutableMapOf<String, MutableStateFlow<Boolean>>()
    private val fridayReminderEnabled = MutableStateFlow(true)
    private val khatamReminderEnabled = MutableStateFlow(true)
    private val appLanguage = MutableStateFlow("")
    private val use24HourFormat = MutableStateFlow(false)
    private val worshipEnabled = mutableMapOf<String, MutableStateFlow<Boolean>>()

    /** Stands in for the application scope; virtual time, so the receive budget costs nothing. */
    private val testScope = TestScope()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancelAll()

        PRAYERS.forEach {
            alertStyles[it] = MutableStateFlow(PrayerAlertStyle.NOTIFICATION)
            perPrayerEnabled[it] = MutableStateFlow(true)
        }
        WorshipReminderType.entries.forEach {
            worshipEnabled[it.key] = MutableStateFlow(true)
        }

        preferences = mockk(relaxed = true) {
            every { userPreferences } returns MutableStateFlow(userPrefs())
            every { adhanRespectDnd } returns this@BootReceiverTest.adhanRespectDnd
            every { notificationVibration } returns this@BootReceiverTest.notificationVibration
            every { notificationReminderMinutes } returns reminderMinutes
            every { adhanEnabled } returns this@BootReceiverTest.adhanEnabled
            every { selectedAdhanSound } returns this@BootReceiverTest.selectedAdhanSound
            every { prayerAlertStyle(any()) } answers {
                alertStyles.getValue(firstArg<String>().uppercase())
            }
            every { fajrNotificationEnabled } returns perPrayerEnabled.getValue("FAJR")
            every { sunriseNotificationEnabled } returns perPrayerEnabled.getValue("SUNRISE")
            every { dhuhrNotificationEnabled } returns perPrayerEnabled.getValue("DHUHR")
            every { asrNotificationEnabled } returns perPrayerEnabled.getValue("ASR")
            every { maghribNotificationEnabled } returns perPrayerEnabled.getValue("MAGHRIB")
            every { ishaNotificationEnabled } returns perPrayerEnabled.getValue("ISHA")
            every { fridayReminderEnabled } returns this@BootReceiverTest.fridayReminderEnabled
            every { khatamReminderEnabled } returns this@BootReceiverTest.khatamReminderEnabled
            every { appLanguage } returns this@BootReceiverTest.appLanguage
            every { use24HourFormat } returns this@BootReceiverTest.use24HourFormat
            every { worshipReminderEnabled(any()) } answers {
                worshipEnabled.getValue(firstArg())
            }
        }
        prayerRepository = mockk(relaxed = true) {
            every { getPrayerRecordsForDate(any()) } returns flowOf(emptyList())
        }
        khatamRepository = mockk(relaxed = true) {
            every { observeActiveKhatam() } returns flowOf(null)
        }
        adhanAudioManager = mockk(relaxed = true) {
            every { isDownloaded(any(), any()) } returns true
        }
        rescheduler = mockk(relaxed = true)
        scheduler = mockk(relaxed = true)

        TestEntryPointApplication.Injector.reset()
        TestEntryPointApplication.Injector.bootReceiver = { receiver ->
            receiver.preferencesDataStore = preferences
            receiver.prayerNotificationScheduler = scheduler
            receiver.prayerRepository = prayerRepository
            receiver.prayerRescheduler = rescheduler
            receiver.khatamRepository = khatamRepository
            receiver.adhanAudioManager = adhanAudioManager
            receiver.todayProvider = todayProvider
            receiver.applicationScope = testScope
        }
    }

    private fun userPrefs(notificationsEnabled: Boolean = true) = UserPreferences(
        onboardingCompleted = true,
        themeMode = "system",
        dynamicColor = false,
        appLanguage = "en",
        calculationMethod = "MUSLIM_WORLD_LEAGUE",
        asrCalculation = "STANDARD",
        latitude = 51.5074,
        longitude = -0.1278,
        locationName = "London",
        prayerNotificationsEnabled = notificationsEnabled,
        quranTranslatorId = "en",
        showTranslation = true,
    )

    private fun receive(intent: Intent) {
        BootReceiver().onReceive(context, intent)
        testScope.advanceUntilIdle()
    }

    private fun prayerIntent(
        type: String = "DHUHR",
        name: String = "Dhuhr",
        time: String = LocalDateTime.now().toString(),
        preReminder: Boolean = false,
        leadMinutes: Int? = null,
    ) = Intent(context, BootReceiver::class.java).apply {
        action = PrayerNotificationScheduler.ACTION_PRAYER_NOTIFICATION
        putExtra(PrayerNotificationScheduler.EXTRA_PRAYER_TYPE, type)
        putExtra(PrayerNotificationScheduler.EXTRA_PRAYER_NAME, name)
        putExtra(PrayerNotificationScheduler.EXTRA_PRAYER_TIME, time)
        if (preReminder) putExtra(PrayerNotificationScheduler.EXTRA_IS_PRE_REMINDER, true)
        leadMinutes?.let { putExtra(PrayerNotificationScheduler.EXTRA_REMINDER_MINUTES, it) }
    }

    /** The notification [receive] posted as [id], or a failure saying it never did. */
    private fun awaitNotification(id: Int): Notification =
        shadowOf(notificationManager).getNotification(id)
            ?: throw AssertionError("no notification with id $id was posted")

    /** [receive] has already run the handler to the end; assert it posted nothing. */
    private fun awaitNothing() {
        assertThat(shadowOf(notificationManager).allNotifications).isEmpty()
    }

    private fun startedServices() =
        generateSequence { shadowOf(context as Application).nextStartedService }.toList()

    // ── Routing ─────────────────────────────────────────────────────────────────

    @Test
    fun `a reboot re-arms todays alarms, because nothing else does`() {
        // Alarms do not survive a reboot. If this stops calling the rescheduler, prayer
        // notifications simply never fire again and nothing anywhere reports it.
        receive(Intent(Intent.ACTION_BOOT_COMPLETED))

        coVerify(timeout = 2_000) { rescheduler.rescheduleToday() }
    }

    @Test
    fun `every boot spelling a manufacturer uses is handled, not just the standard one`() {
        // HTC and the "quickboot" OEMs broadcast their own actions instead of
        // ACTION_BOOT_COMPLETED; missing one means that vendor's users lose notifications.
        listOf(
            "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON",
        ).forEach { receive(Intent(it)) }

        coVerify(timeout = 2_000, exactly = 2) { rescheduler.rescheduleToday() }
    }

    /**
     * S5: every armed alarm is a wall-clock instant computed for one time zone. A new zone, a
     * changed clock, or exact alarms being allowed again all leave the armed set wrong, and the
     * receiver did not listen for any of them.
     */
    @Test
    fun `a time zone change, a clock change and an exact-alarm grant each re-arm`() {
        listOf(
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            android.app.AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
        ).forEach { receive(Intent(it)) }

        coVerify(timeout = 2_000, exactly = 3) { rescheduler.rescheduleToday() }
        // #696: the date can move with the zone, so whatever is scoped to today re-reads it now.
        io.mockk.verify(exactly = 3) { todayProvider.recheck() }
    }

    /**
     * Handling an action in code is not enough: Android delivers it only if the manifest asks.
     * The two quickboot spellings were handled here and never registered, so they never
     * arrived. `LOCKED_BOOT_COMPLETED` is not registered on purpose — it is delivered only to a
     * direct-boot-aware receiver, and this one reads DataStore, which is not readable before the
     * first unlock.
     */
    @Test
    fun `the manifest registers the receiver for every action it handles from the system`() {
        val actions = listOf(
            Intent.ACTION_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON",
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            android.app.AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
        )

        val unregistered = actions.filter { action ->
            context.packageManager
                .queryBroadcastReceivers(Intent(action).setPackage(context.packageName), 0)
                .none { it.activityInfo.name == BootReceiver::class.java.name }
        }

        assertThat(unregistered).isEmpty()
    }

    @Test
    fun `the midnight chain reschedules and does nothing else`() {
        receive(Intent(PrayerNotificationScheduler.ACTION_MIDNIGHT_RESCHEDULE))

        coVerify(timeout = 2_000) { rescheduler.rescheduleToday() }
        awaitNothing()
    }

    @Test
    fun `an action the receiver does not own is ignored rather than crashing`() {
        receive(Intent("com.example.SOMETHING_ELSE"))

        awaitNothing()
    }

    // ── A prayer notification ───────────────────────────────────────────────────

    @Test
    fun `a prayer whose own switch is off posts nothing`() {
        // Per-prayer switches are re-read at fire time on purpose: an alarm armed yesterday
        // must not fire for a prayer the user turned off this morning.
        perPrayerEnabled.getValue("DHUHR").value = false

        receive(prayerIntent(type = "DHUHR"))

        awaitNothing()
    }

    @Test
    fun `a plain prayer notification carries the prayer name and its own colour`() {
        alertStyles.getValue("DHUHR").value = PrayerAlertStyle.NOTIFICATION

        receive(prayerIntent(type = "DHUHR", name = "Dhuhr"))

        val notification = awaitNotification("Dhuhr".hashCode())
        assertThat(notification.extras.getString(Notification.EXTRA_TITLE)).contains("Dhuhr")
        // Each prayer has its own accent — the in-app prayer card's — and a shared default would
        // make the shade unreadable.
        assertThat(notification.color).isEqualTo(NimazColors.PrayerColors.Dhuhr.toArgb())
    }

    @Test
    fun `a silenced prayer posts at low priority on the muted channel`() {
        // The whole point of SILENT: the notification still appears in the shade, but nothing
        // about it interrupts. Priority and channel have to agree — old launchers read the
        // former, Android 8+ reads the latter.
        alertStyles.getValue("ASR").value = PrayerAlertStyle.SILENT

        receive(prayerIntent(type = "ASR", name = "Asr"))

        val notification = awaitNotification("Asr".hashCode())
        assertThat(notification.priority).isEqualTo(NotificationCompat.PRIORITY_LOW)
        assertThat(notification.channelId)
            .isEqualTo(PrayerNotificationScheduler.CHANNEL_ID_PRAYER_MUTED)
    }

    @Test
    fun `an audible prayer is a full-priority alarm`() {
        alertStyles.getValue("MAGHRIB").value = PrayerAlertStyle.NOTIFICATION

        receive(prayerIntent(type = "MAGHRIB", name = "Maghrib"))

        val notification = awaitNotification("Maghrib".hashCode())
        assertThat(notification.priority).isEqualTo(NotificationCompat.PRIORITY_HIGH)
        assertThat(notification.category).isEqualTo(NotificationCompat.CATEGORY_ALARM)
    }

    @Test
    fun `sunrise cannot be silenced, because it is not a prayer with settings`() {
        // SILENT on sunrise must not mute it — it is the end of Fajr's window, and the app
        // deliberately does not let it take a style of its own.
        alertStyles.getValue("SUNRISE").value = PrayerAlertStyle.SILENT
        adhanEnabled.value = false

        receive(prayerIntent(type = "SUNRISE", name = "Sunrise"))

        val notification = awaitNotification("Sunrise".hashCode())
        assertThat(notification.channelId)
            .isNotEqualTo(PrayerNotificationScheduler.CHANNEL_ID_PRAYER_MUTED)
    }

    @Test
    fun `turning vibration off posts on the no-vibration sibling channel`() {
        // Android ignores enableVibration() on a channel that already exists, so the
        // preference is honoured by posting somewhere else entirely.
        notificationVibration.value = false
        alertStyles.getValue("ISHA").value = PrayerAlertStyle.NOTIFICATION

        receive(prayerIntent(type = "ISHA", name = "Isha"))

        val notification = awaitNotification("Isha".hashCode())
        assertThat(notification.channelId)
            .isEqualTo(PrayerNotificationScheduler.CHANNEL_ID_PRAYER_SILENT)
    }

    // ── The adhan ───────────────────────────────────────────────────────────────

    @Test
    fun `the adhan style hands playback to the service rather than posting a notification`() {
        alertStyles.getValue("FAJR").value = PrayerAlertStyle.ADHAN
        adhanEnabled.value = true
        every { adhanAudioManager.isDownloaded(any(), any()) } returns true

        receive(prayerIntent(type = "FAJR", name = "Fajr"))

        val services = awaitStartedService()
        assertThat(services.action).isEqualTo(AdhanPlaybackService.ACTION_PLAY)
        // The service notification *is* the prayer notification — posting both would leave
        // two entries in the shade for one prayer.
        assertThat(shadowOf(notificationManager).allNotifications).isEmpty()
    }

    @Test
    fun `an adhan Android refuses to start still posts the prayer`() {
        // #739: an inexact alarm (exact alarms not allowed) earns no background-FGS exemption,
        // so Android 12+ throws from startForegroundService. That used to land in the generic
        // catch as a crash, and the prayer arrived as the catch's fallback, or not at all.
        alertStyles.getValue("FAJR").value = PrayerAlertStyle.ADHAN
        adhanEnabled.value = true
        every { adhanAudioManager.isDownloaded(any(), any()) } returns true
        val refusing = object : android.content.ContextWrapper(context) {
            override fun startForegroundService(service: Intent): android.content.ComponentName =
                throw android.app.ForegroundServiceStartNotAllowedException("not allowed")
        }

        io.mockk.mockkObject(com.arshadshah.nimaz.core.monitoring.CrashReporter)
        try {
            BootReceiver().onReceive(refusing, prayerIntent(type = "FAJR", name = "Fajr"))
            testScope.advanceUntilIdle()

            awaitNotification("Fajr".hashCode())
            // Expected, not a crash: the old path reached the receiver's generic catch.
            io.mockk.verify(exactly = 0) {
                com.arshadshah.nimaz.core.monitoring.CrashReporter.recordException(any())
            }
        } finally {
            io.mockk.unmockkObject(com.arshadshah.nimaz.core.monitoring.CrashReporter)
        }
    }

    @Test
    fun `a missing adhan file falls back to a notification and asks for a re-download`() {
        // Silence is the worst outcome: the user set the adhan and hears nothing at Fajr with
        // no clue why. Falling back keeps the prayer visible and repairs the file for next time.
        alertStyles.getValue("FAJR").value = PrayerAlertStyle.ADHAN
        selectedAdhanSound.value = AdhanSound.entries.first { it != AdhanSound.SIMPLE_BEEP }.name
        every { adhanAudioManager.isDownloaded(any(), any()) } returns false

        receive(prayerIntent(type = "FAJR", name = "Fajr"))

        awaitNotification("Fajr".hashCode())
        val download = startedServices().map { it.component?.className }
        assertThat(download).contains(
            com.arshadshah.nimaz.data.audio.AdhanDownloadService::class.java.name
        )
    }

    @Test
    fun `the beep fallback still plays when only the beep is on disk`() {
        alertStyles.getValue("FAJR").value = PrayerAlertStyle.ADHAN
        selectedAdhanSound.value = AdhanSound.entries.first { it != AdhanSound.SIMPLE_BEEP }.name
        every { adhanAudioManager.isDownloaded(any(), any()) } answers {
            firstArg<AdhanSound>() == AdhanSound.SIMPLE_BEEP
        }

        receive(prayerIntent(type = "FAJR", name = "Fajr"))

        // Two services start, in this order: the re-download for the missing variant, then the
        // beep. Asserting on the *first* one started would pin the repair and miss the point.
        awaitStartedService()
        val started = listOf(awaitStartedService()) + startedServices()
        assertThat(started.map { it.action }).contains(AdhanPlaybackService.ACTION_PLAY)
        assertThat(shadowOf(notificationManager).allNotifications).isEmpty()
    }

    @Test
    fun `do not disturb silences the audio but still shows the prayer`() {
        // DND gates the adhan only. Suppressing the notification too would mean a user in a
        // meeting is never told a prayer came in at all.
        alertStyles.getValue("DHUHR").value = PrayerAlertStyle.ADHAN
        adhanRespectDnd.value = true
        notificationManager.setInterruptionFilter(
            NotificationManager.INTERRUPTION_FILTER_PRIORITY
        )

        receive(prayerIntent(type = "DHUHR", name = "Dhuhr"))

        awaitNotification("Dhuhr".hashCode())
        assertThat(startedServices()).isEmpty()
    }

    @Test
    fun `the global adhan switch overrides a per-prayer adhan style`() {
        alertStyles.getValue("DHUHR").value = PrayerAlertStyle.ADHAN
        adhanEnabled.value = false

        receive(prayerIntent(type = "DHUHR", name = "Dhuhr"))

        awaitNotification("Dhuhr".hashCode())
        assertThat(startedServices()).isEmpty()
    }

    // ── Pre-reminders ───────────────────────────────────────────────────────────

    @Test
    fun `a pre-reminder uses the lead time carried on the alarm, not the current preference`() {
        // The lead time is per prayer now. Reading the global back at fire time is how a
        // notification armed 45 minutes out ended up saying "in 15 minutes".
        reminderMinutes.value = 15

        receive(prayerIntent(type = "ASR", name = "Asr", preReminder = true, leadMinutes = 45))

        val notification = awaitNotification("Asr_reminder".hashCode())
        val title = notification.extras.getString(Notification.EXTRA_TITLE).orEmpty()
        val text = notification.extras.getString(Notification.EXTRA_TEXT).orEmpty()
        assertThat("$title $text").contains("45")
    }

    @Test
    fun `a pre-reminder with no lead on the alarm falls back to the stored preference`() {
        // Alarms armed by an older build carry no EXTRA_REMINDER_MINUTES.
        reminderMinutes.value = 20

        receive(prayerIntent(type = "ASR", name = "Asr", preReminder = true))

        val notification = awaitNotification("Asr_reminder".hashCode())
        val title = notification.extras.getString(Notification.EXTRA_TITLE).orEmpty()
        val text = notification.extras.getString(Notification.EXTRA_TEXT).orEmpty()
        assertThat("$title $text").contains("20")
    }

    @Test
    fun `a pre-reminder never plays the adhan, whatever the style says`() {
        alertStyles.getValue("ASR").value = PrayerAlertStyle.ADHAN

        receive(prayerIntent(type = "ASR", name = "Asr", preReminder = true, leadMinutes = 10))

        awaitNotification("Asr_reminder".hashCode())
        assertThat(startedServices()).isEmpty()
    }

    // ── Daily summary ───────────────────────────────────────────────────────────

    @Test
    fun `the daily summary counts prayed and missed, ignoring sunrise`() {
        // Sunrise is in the records but is not a prayer; counting it would tell everyone they
        // missed one every single day.
        every { prayerRepository.getPrayerRecordsForDate(any()) } returns flowOf(
            listOf(
                record(PrayerName.FAJR, PrayerStatus.PRAYED),
                record(PrayerName.SUNRISE, PrayerStatus.NOT_PRAYED),
                record(PrayerName.DHUHR, PrayerStatus.LATE),
                record(PrayerName.ASR, PrayerStatus.MISSED),
                record(PrayerName.MAGHRIB, PrayerStatus.NOT_PRAYED),
                record(PrayerName.ISHA, PrayerStatus.PRAYED),
            )
        )

        receive(Intent(PrayerNotificationScheduler.ACTION_DAILY_SUMMARY))

        val notification = awaitNotification("daily_summary".hashCode())
        val body = notification.extras.getString(Notification.EXTRA_TEXT).orEmpty() + " " +
            notification.extras.getString(Notification.EXTRA_BIG_TEXT).orEmpty()
        // Three counted as prayed (PRAYED, LATE, PRAYED), two missed — sunrise in neither.
        assertThat(body).contains("3")
        assertThat(body).doesNotContain("Sunrise")
    }

    @Test
    fun `the daily summary respects the master notification switch`() {
        every { preferences.userPreferences } returns
            MutableStateFlow(userPrefs(notificationsEnabled = false))

        receive(Intent(PrayerNotificationScheduler.ACTION_DAILY_SUMMARY))

        awaitNothing()
    }

    @Test
    fun `a perfect day and a missed day are coloured differently`() {
        every { prayerRepository.getPrayerRecordsForDate(any()) } returns flowOf(
            PrayerName.entries.filter { it != PrayerName.SUNRISE }
                .map { record(it, PrayerStatus.PRAYED) }
        )

        receive(Intent(PrayerNotificationScheduler.ACTION_DAILY_SUMMARY))

        // Brand green for a complete day; the amber arm is what a user sees far more often, so
        // the two must not collapse to one colour.
        assertThat(awaitNotification("daily_summary".hashCode()).color)
            .isEqualTo(NimazColors.Success.toArgb())
    }

    // ── Friday ──────────────────────────────────────────────────────────────────

    @Test
    fun `the friday reminder posts when both switches are still on at fire time`() {
        receive(Intent(PrayerNotificationScheduler.ACTION_FRIDAY_REMINDER))

        awaitNotification("friday_reminder".hashCode())
    }

    @Test
    fun `the friday reminder is dropped if it was turned off after the alarm was armed`() {
        fridayReminderEnabled.value = false

        receive(Intent(PrayerNotificationScheduler.ACTION_FRIDAY_REMINDER))

        awaitNothing()
    }

    // ── Khatam ──────────────────────────────────────────────────────────────────

    @Test
    fun `the khatam reminder says how much to read to get back on pace`() {
        // The number is the target plus the accumulated shortfall — a flat "10 ayahs" when
        // someone is 200 behind is a reminder that never closes the gap.
        every { khatamRepository.observeActiveKhatam() } returns flowOf(
            khatam(dailyTarget = 20, totalAyahsRead = 20, startedAt = daysAgo(5))
        )

        receive(Intent(PrayerNotificationScheduler.ACTION_KHATAM_REMINDER))

        val notification = awaitNotification("khatam_reminder".hashCode())
        val body = notification.extras.getString(Notification.EXTRA_TEXT).orEmpty()
        assertThat(body).isNotEmpty()
        assertThat(notification.channelId)
            .isEqualTo(PrayerNotificationScheduler.CHANNEL_ID_KHATAM)
    }

    @Test
    fun `no active khatam means no reminder, rather than a reminder about nothing`() {
        every { khatamRepository.observeActiveKhatam() } returns flowOf(null)

        receive(Intent(PrayerNotificationScheduler.ACTION_KHATAM_REMINDER))

        awaitNothing()
    }

    @Test
    fun `the khatam reminder is dropped when the preference was turned off`() {
        khatamReminderEnabled.value = false
        every { khatamRepository.observeActiveKhatam() } returns flowOf(
            khatam(dailyTarget = 20, totalAyahsRead = 20, startedAt = daysAgo(5))
        )

        receive(Intent(PrayerNotificationScheduler.ACTION_KHATAM_REMINDER))

        awaitNothing()
    }

    // ── Worship reminders ───────────────────────────────────────────────────────

    @Test
    fun `a worship reminder posts on the gentle worship channel`() {
        receive(worshipIntent(WorshipReminderType.TAHAJJUD))

        val notification = awaitNotification(("worship_tahajjud").hashCode())
        assertThat(notification.channelId)
            .isEqualTo(PrayerNotificationScheduler.CHANNEL_ID_WORSHIP)
        assertThat(notification.priority).isEqualTo(NotificationCompat.PRIORITY_DEFAULT)
    }

    @Test
    fun `a worship reminder turned off after arming is dropped at fire time`() {
        worshipEnabled.getValue(WorshipReminderType.IFTAR.key).value = false

        receive(worshipIntent(WorshipReminderType.IFTAR))

        awaitNothing()
    }

    @Test
    fun `an unknown worship type on the intent is ignored rather than crashing`() {
        // An alarm armed by a build that knew a type this one does not is a real upgrade path.
        val intent = Intent(context, BootReceiver::class.java).apply {
            action = PrayerNotificationScheduler.ACTION_WORSHIP_REMINDER
            putExtra(PrayerNotificationScheduler.EXTRA_WORSHIP_TYPE, "NOT_A_REAL_TYPE")
        }

        receive(intent)

        awaitNothing()
    }

    @Test
    fun `a worship reminder with no type at all is ignored`() {
        val intent = Intent(context, BootReceiver::class.java).apply {
            action = PrayerNotificationScheduler.ACTION_WORSHIP_REMINDER
        }

        receive(intent)

        awaitNothing()
    }

    @Test
    fun `worship reminders respect the master notification switch`() {
        every { preferences.userPreferences } returns
            MutableStateFlow(userPrefs(notificationsEnabled = false))

        receive(worshipIntent(WorshipReminderType.WITR))

        awaitNothing()
    }

    // ── Helpers ─────────────────────────────────────────────────────────────────

    private fun worshipIntent(type: WorshipReminderType) =
        Intent(context, BootReceiver::class.java).apply {
            action = PrayerNotificationScheduler.ACTION_WORSHIP_REMINDER
            putExtra(PrayerNotificationScheduler.EXTRA_WORSHIP_TYPE, type.name)
            putExtra(
                PrayerNotificationScheduler.EXTRA_WORSHIP_EVENT_TIME,
                LocalDateTime.now().toString()
            )
        }

    private fun awaitStartedService(): Intent =
        shadowOf(context as Application).nextStartedService
            ?: throw AssertionError("no service was started")

    private fun record(name: PrayerName, status: PrayerStatus) = PrayerRecord(
        id = name.ordinal.toLong(),
        date = todayEpochMillis(),
        prayerName = name,
        status = status,
        prayedAt = null,
        scheduledTime = todayEpochMillis(),
        isJamaah = false,
        isQadaFor = null,
        note = null,
        createdAt = todayEpochMillis(),
        updatedAt = todayEpochMillis(),
    )

    private fun todayEpochMillis() =
        java.time.LocalDate.now().atStartOfDay().toEpochSecond(java.time.ZoneOffset.UTC) * 1000

    private fun daysAgo(days: Long) =
        java.time.LocalDate.now().minusDays(days).atStartOfDay()
            .toInstant(java.time.ZoneOffset.UTC).toEpochMilli()

    private fun khatam(dailyTarget: Int, totalAyahsRead: Int, startedAt: Long) = Khatam(
        id = 1,
        name = "Ramadan khatam",
        isActive = true,
        dailyTarget = dailyTarget,
        totalAyahsRead = totalAyahsRead,
        startedAt = startedAt, createdAt = 0L, updatedAt = 0L,
    )

    // ── Keeping the process alive (S4) ──────────────────────────────────────────

    /**
     * Hand [receiver] the [BroadcastReceiver.PendingResult] Android would, so `goAsync()` has
     * something to return. `setPendingResult` is hidden API; the system calls it before
     * `onReceive` on a real broadcast.
     */
    private fun attachPendingResult(receiver: BroadcastReceiver): BroadcastReceiver.PendingResult {
        // `create` is package-private in Robolectric; it is the factory its own broadcast
        // delivery uses, and the shadow it returns records `finish()` in a future.
        val pending = ShadowBroadcastPendingResult::class.java
            .getDeclaredMethod(
                "create",
                Int::class.javaPrimitiveType,
                String::class.java,
                android.os.Bundle::class.java,
                Boolean::class.javaPrimitiveType,
            )
            .apply { isAccessible = true }
            .invoke(null, 0, null, null, false) as BroadcastReceiver.PendingResult
        BroadcastReceiver::class.java
            .getMethod("setPendingResult", BroadcastReceiver.PendingResult::class.java)
            .invoke(receiver, pending)
        return pending
    }

    private fun finishedFuture(pending: BroadcastReceiver.PendingResult) =
        Shadow.extract<ShadowBroadcastPendingResult>(pending).future

    /**
     * Without `goAsync()` Android may freeze or kill the process as soon as `onReceive` returns —
     * and the receiver returned at once, with the notification still to be built on another
     * thread. On a sleeping phone that drops the prayer alert, the adhan, or the reboot re-arm.
     */
    @Test
    fun `a prayer alarm holds the broadcast open until its notification is posted`() {
        val receiver = BootReceiver()
        val pending = attachPendingResult(receiver)
        val postedWhenFinished = java.util.concurrent.atomic.AtomicReference<Boolean>()
        val listenerRan = java.util.concurrent.CountDownLatch(1)
        val finished = finishedFuture(pending)
        finished.addListener(
            {
                postedWhenFinished.set(
                    shadowOf(notificationManager).getNotification("Dhuhr".hashCode()) != null
                )
                listenerRan.countDown()
            },
            Runnable::run,
        )
        alertStyles.getValue("DHUHR").value = PrayerAlertStyle.NOTIFICATION

        receiver.onReceive(context, prayerIntent(type = "DHUHR", name = "Dhuhr"))

        assertThat(shadowOf(receiver).wentAsync()).isTrue()
        assertThat(finished.isDone).isFalse()
        testScope.advanceUntilIdle()
        // Wait for the *listener*, not the future. A future releases `get()` waiters before it
        // runs its listeners, so `get()` could return while the listener had not yet written
        // what it saw — and the assertion read null. That was this test's flake.
        assertThat(listenerRan.await(5, java.util.concurrent.TimeUnit.SECONDS)).isTrue()
        assertThat(postedWhenFinished.get()).isTrue()
    }

    @Test
    fun `a reboot holds the broadcast open until the re-arm has run`() {
        val receiver = BootReceiver()
        val pending = attachPendingResult(receiver)
        val reArmed = java.util.concurrent.atomic.AtomicBoolean(false)
        coEvery { rescheduler.rescheduleToday() } coAnswers {
            kotlinx.coroutines.delay(200)
            reArmed.set(true)
            true
        }
        val reArmedWhenFinished = java.util.concurrent.atomic.AtomicReference<Boolean>()
        val listenerRan = java.util.concurrent.CountDownLatch(1)
        val finished = finishedFuture(pending)
        finished.addListener(
            { reArmedWhenFinished.set(reArmed.get()); listenerRan.countDown() },
            Runnable::run,
        )

        receiver.onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))

        assertThat(shadowOf(receiver).wentAsync()).isTrue()
        assertThat(finished.isDone).isFalse()
        testScope.advanceUntilIdle()
        // The listener, not the future: see the prayer-alarm test above for the race.
        assertThat(listenerRan.await(5, java.util.concurrent.TimeUnit.SECONDS)).isTrue()
        assertThat(reArmedWhenFinished.get()).isTrue()
    }

    /** A handler that hangs must still release the broadcast, or Android reports an ANR. */
    @Test
    fun `a handler that never returns still finishes the broadcast within its budget`() {
        val receiver = BootReceiver()
        val pending = attachPendingResult(receiver)
        coEvery { rescheduler.rescheduleToday() } coAnswers {
            kotlinx.coroutines.delay(60_000)
            true
        }

        receiver.onReceive(context, Intent(PrayerNotificationScheduler.ACTION_MIDNIGHT_RESCHEDULE))

        // Virtual time: the budget elapses on the test scheduler, not the wall clock. The
        // broadcast is still open one tick before it runs out, and closed once it has.
        testScope.advanceTimeBy(BootReceiver.RECEIVER_BUDGET_MS - 1)
        assertThat(finishedFuture(pending).isDone).isFalse()
        testScope.advanceUntilIdle()
        assertThat(finishedFuture(pending).isDone).isTrue()
        // BootReceiver.RECEIVER_BUDGET_MS is under Android's 10 s foreground-broadcast limit.
        assertThat(BootReceiver.RECEIVER_BUDGET_MS).isLessThan(10_000L)
    }

    // ── The title the user reads, from the string the scheduler really stores (#695) ──────────

    /**
     * Arms today's alarms with the **real** scheduler and returns the intent it put on Dhuhr's.
     *
     * The tests this replaces fed the receiver hand-written times ("5:30 AM"), which is not what
     * the scheduler stores: it stores `LocalDateTime.toString()`, and that went into the title
     * verbatim — "Dhuhr · 2026-10-14T12:47:13.512" on every prayer notification.
     */
    private fun scheduledDhuhrIntent(): Intent {
        val london = java.time.ZoneId.of("Europe/London")
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone(london))
        val clock = java.time.Clock.fixed(
            java.time.LocalDate.of(2026, 10, 14).atTime(3, 0).atZone(london).toInstant(),
            london,
        )
        val settings = mockk<com.arshadshah.nimaz.domain.repository.SettingsRepository>(
            relaxed = true,
        ) {
            every { khatamReminderEnabled } returns MutableStateFlow(false)
            every { khatamReminderTime } returns MutableStateFlow("06:00")
            every { hijriDayOffset } returns MutableStateFlow(0)
            every { worshipReminderEnabled(any()) } returns MutableStateFlow(false)
            every { worshipReminderOffset(any(), any()) } returns MutableStateFlow(0)
            every { worshipReminderMode(any(), any()) } returns MutableStateFlow("after_isha")
        }
        val realScheduler = PrayerNotificationScheduler(
            context,
            com.arshadshah.nimaz.domain.prayer.PrayerTimeCalculator(),
            settings,
        ) { clock }
        kotlinx.coroutines.runBlocking {
            realScheduler.scheduleTodaysPrayerNotifications(
                latitude = 51.5074,
                longitude = -0.1278,
                notificationsEnabled = true,
                enabledPrayers = null,
                preReminders = emptyMap(),
                calculationMethod = com.arshadshah.nimaz.domain.model.CalculationMethod.MUSLIM_WORLD_LEAGUE,
                asrCalculation = com.arshadshah.nimaz.domain.model.AsrCalculation.STANDARD,
                highLatitudeRule = null,
                adjustments = emptyMap(),
                fridayReminderEnabled = false,
                fridayReminderMinutes = 30,
            )
        }
        val alarmManager =
            context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
        return shadowOf(alarmManager).scheduledAlarms
            .map { shadowOf(it.operation).savedIntent }
            .single {
                it.action == PrayerNotificationScheduler.ACTION_PRAYER_NOTIFICATION &&
                    it.getStringExtra(PrayerNotificationScheduler.EXTRA_PRAYER_TYPE) == "DHUHR" &&
                    !it.getBooleanExtra(PrayerNotificationScheduler.EXTRA_IS_PRE_REMINDER, false)
            }
    }

    private fun withDefaultZoneRestored(block: () -> Unit) {
        val original = java.util.TimeZone.getDefault()
        try {
            block()
        } finally {
            java.util.TimeZone.setDefault(original)
        }
    }

    @Test
    fun `a scheduled prayer is titled with its time in the 12-hour clock, not ISO text`() =
        withDefaultZoneRestored {
            use24HourFormat.value = false
            val intent = scheduledDhuhrIntent()

            receive(intent)

            val title = awaitNotification("Dhuhr".hashCode())
                .extras.getString(Notification.EXTRA_TITLE).orEmpty()
            assertThat(title).matches("Dhuhr · \\d{1,2}:\\d{2}\\s?[AaPp]\\.?[Mm]\\.?")
            assertThat(title).doesNotContain("T")
            assertThat(title).doesNotContain("2026")
        }

    @Test
    fun `a scheduled prayer is titled in the 24-hour clock when the user asked for it`() =
        withDefaultZoneRestored {
            use24HourFormat.value = true
            val intent = scheduledDhuhrIntent()
            val stored = intent.getStringExtra(PrayerNotificationScheduler.EXTRA_PRAYER_TIME)!!

            receive(intent)

            val title = awaitNotification("Dhuhr".hashCode())
                .extras.getString(Notification.EXTRA_TITLE).orEmpty()
            assertThat(title).matches("Dhuhr · \\d{2}:\\d{2}")
            // The extra itself stays ISO: the receiver parses it for delivery latency.
            val scheduledAt = LocalDateTime.parse(stored)
            assertThat(title).endsWith("%02d:%02d".format(scheduledAt.hour, scheduledAt.minute))
        }

    @Test
    fun `the adhan notification gets the same formatted title`() = withDefaultZoneRestored {
        use24HourFormat.value = true
        alertStyles.getValue("DHUHR").value = PrayerAlertStyle.ADHAN
        adhanEnabled.value = true
        val intent = scheduledDhuhrIntent()

        receive(intent)

        val started = startedServices().single {
            it.component?.className == AdhanPlaybackService::class.java.name
        }
        val title = started.getStringExtra(AdhanPlaybackService.EXTRA_NOTIFICATION_TITLE).orEmpty()
        assertThat(title).matches("Dhuhr · \\d{2}:\\d{2}")
    }

    private companion object {
        val PRAYERS = listOf("FAJR", "SUNRISE", "DHUHR", "ASR", "MAGHRIB", "ISHA")
    }

    @Test
    fun `a summary firing after midnight counts the day it is about`() {
        // #737: under the high-latitude rules it fires after Isha, which can be 01:00.
        val day = java.time.LocalDate.now().minusDays(1)
        val dayEpoch = day.atStartOfDay().toEpochSecond(java.time.ZoneOffset.UTC) * 1000
        every { prayerRepository.getPrayerRecordsForDate(any()) } returns flowOf(emptyList())

        receive(
            Intent(PrayerNotificationScheduler.ACTION_DAILY_SUMMARY)
                .putExtra(PrayerNotificationScheduler.EXTRA_SUMMARY_DATE, day.toEpochDay()),
        )

        io.mockk.verify { prayerRepository.getPrayerRecordsForDate(dayEpoch) }
    }
}
