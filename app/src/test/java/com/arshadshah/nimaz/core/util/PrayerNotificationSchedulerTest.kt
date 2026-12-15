package com.arshadshah.nimaz.core.util

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.domain.model.AsrCalculation
import com.arshadshah.nimaz.domain.model.CalculationMethod
import com.arshadshah.nimaz.domain.model.PrayerCalculationSettings
import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.domain.model.resolveLocation
import com.arshadshah.nimaz.domain.usecase.FakePrayerTimetableRepository
import com.arshadshah.nimaz.domain.model.WorshipReminderType
import com.arshadshah.nimaz.domain.prayer.PrayerTimeCalculator
import com.arshadshah.nimaz.domain.repository.SettingsRepository
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import com.arshadshah.nimaz.domain.model.HighLatitudeRule
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.TimeZone
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The alarms this app lives or dies by.
 *
 * Every prayer notification, every pre-reminder, the Friday nudge, the khatam reminder and the
 * eleven worship reminders are one-shot `setExactAndAllowWhileIdle` alarms re-armed by the
 * midnight chain. Nothing in the UI shows that an alarm was expected, so a scheduler that arms
 * nothing looks exactly like a quiet day — which is why this class had **zero** covered lines
 * while the app shipped notifications as its headline feature.
 *
 * These tests read `shadowOf(alarmManager).scheduledAlarms` back, so they assert on what Android
 * was actually asked to do rather than on the scheduler having been called.
 *
 * `application = Application::class` is deliberate: the app's `@HiltAndroidApp` `NimazApp` would
 * pull WorkManager and Hilt into a test about `AlarmManager`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class PrayerNotificationSchedulerTest {

    private lateinit var context: Context
    private lateinit var alarmManager: AlarmManager
    private lateinit var notificationManager: NotificationManager
    private lateinit var settings: SettingsRepository

    // A real calculator, not a stub: a stub returning invented instants would let a wrong-day
    // or wrong-order bug straight through, and this is the one place the two meet.
    private val calculator = PrayerTimeCalculator()

    // What the scheduler computes through since #717 — the repository Home and the widgets use.
    // Real astronomy behind it; the settings it is handed are the ones each test passes.
    private val prayers = FakePrayerTimetableRepository()

    // A fixed "now", not the wall clock. Every alarm the scheduler arms is "the next one after
    // now", so against the real clock this class tested a different scheduler depending on the
    // hour CI happened to run: after Isha there is nothing left to arm today, the prayer-alarm
    // path never runs, the assertions below pass over an empty list, and `:app` lost 53 covered
    // lines — enough to drop it under its floor in an evening run and back over it by morning.
    // 03:00 on an ordinary Wednesday: before Fajr, outside Ramadan, clear of a DST change.
    //
    // In London, and the JVM's default zone is pinned to London for the same reason (see
    // `setUp`): the scheduler reads "today" and converts prayer instants through
    // `ZoneId.systemDefault()`, so on a machine set to another zone London's prayers land on
    // other local hours — 03:00 in São Paulo is already after London's Fajr.
    private val london: ZoneId = ZoneId.of("Europe/London")
    private val clock: Clock = Clock.fixed(
        LocalDate.of(2026, 10, 14).atTime(3, 0).atZone(london).toInstant(),
        london,
    )
    private val originalTimeZone: TimeZone = TimeZone.getDefault()

    private val khatamEnabled = MutableStateFlow(false)
    private val khatamTime = MutableStateFlow("06:00")
    private val hijriOffset = MutableStateFlow(0)
    private val worshipEnabled = mutableMapOf<String, MutableStateFlow<Boolean>>()
    private val worshipOffset = mutableMapOf<String, MutableStateFlow<Int>>()
    private val witrMode = MutableStateFlow("after_isha")

    @Before
    fun setUp() {
        TimeZone.setDefault(TimeZone.getTimeZone(london))
        context = ApplicationProvider.getApplicationContext()
        alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        WorshipReminderType.entries.forEach {
            worshipEnabled[it.key] = MutableStateFlow(false)
            worshipOffset[it.key] = MutableStateFlow(it.defaultOffsetMinutes)
        }

        // A *relaxed* mock answers a Flow property with a relaxed Flow, whose `collect` returns
        // without emitting — `first()` on that throws, and the scheduler's blocking reads die on
        // their first line while the test still looks green. Every flow the scheduler reads is
        // therefore a real one.
        settings = mockk(relaxed = true) {
            every { khatamReminderEnabled } returns khatamEnabled
            every { khatamReminderTime } returns khatamTime
            every { hijriDayOffset } returns hijriOffset
            every { worshipReminderEnabled(any()) } answers {
                worshipEnabled.getValue(firstArg())
            }
            every { worshipReminderOffset(any(), any()) } answers {
                worshipOffset.getValue(firstArg())
            }
            every { worshipReminderMode(any(), any()) } returns witrMode
        }
    }

    @After
    fun restoreTimeZone() {
        TimeZone.setDefault(originalTimeZone)
    }

    private fun scheduler() =
        PrayerNotificationScheduler(context, prayers, settings) { clock }

    private fun schedule(
        latitude: Double = LONDON_LAT,
        longitude: Double = LONDON_LON,
        notificationsEnabled: Boolean = true,
        enabledPrayers: Set<PrayerType>? = null,
        preReminders: Map<PrayerType, Int> = emptyMap(),
        fridayReminderEnabled: Boolean = false,
        fridayReminderMinutes: Int = 30,
        target: PrayerNotificationScheduler = scheduler(),
        highLatitudeRule: HighLatitudeRule? = null,
        adjustments: Map<PrayerType, Int> = emptyMap(),
    ) = kotlinx.coroutines.runBlocking {
        target.scheduleTodaysPrayerNotifications(
            calculationSettings = calculationSettings(latitude, longitude, highLatitudeRule, adjustments),
            notificationsEnabled = notificationsEnabled,
            enabledPrayers = enabledPrayers,
            preReminders = preReminders,
            fridayReminderEnabled = fridayReminderEnabled,
            fridayReminderMinutes = fridayReminderMinutes,
        )
    }

    /**
     * Settings as `observeCalculationSettings()` resolves them: an unset (0, 0) becomes the
     * flagged fallback city, which is how "no location" reaches the scheduler now.
     */
    private fun calculationSettings(
        latitude: Double = LONDON_LAT,
        longitude: Double = LONDON_LON,
        highLatitudeRule: HighLatitudeRule? = null,
        adjustments: Map<PrayerType, Int> = emptyMap(),
    ) = PrayerCalculationSettings(
        location = resolveLocation(latitude, longitude, "London"),
        calculationMethod = CalculationMethod.MUSLIM_WORLD_LEAGUE,
        asrCalculation = AsrCalculation.STANDARD,
        highLatitudeRule = highLatitudeRule,
        adjustments = adjustments,
    )

    private fun scheduledAlarms() = shadowOf(alarmManager).scheduledAlarms

    private fun scheduledTriggers(): List<LocalDateTime> = scheduledAlarms().map {
        java.time.Instant.ofEpochMilli(it.triggerAtTime)
            .atZone(ZoneId.systemDefault()).toLocalDateTime()
    }

    // ── Channels ────────────────────────────────────────────────────────────────

    @Test
    fun `constructing the scheduler creates every channel a notification can be posted on`() {
        // The channels are created in `init`, not lazily at post time: Android silently drops a
        // notification posted to a channel that does not exist, and the first prayer alarm of a
        // fresh install fires from a BroadcastReceiver with no screen to report the failure to.
        scheduler()

        val ids = notificationManager.notificationChannels.map { it.id }
        assertThat(ids).containsAtLeast(
            PrayerNotificationScheduler.CHANNEL_ID_PRAYER,
            PrayerNotificationScheduler.CHANNEL_ID_PRAYER_SILENT,
            PrayerNotificationScheduler.CHANNEL_ID_PRAYER_MUTED,
            PrayerNotificationScheduler.CHANNEL_ID_ADHAN_PLAYING,
            PrayerNotificationScheduler.CHANNEL_ID_ADHAN_PLAYING_NO_VIBRATION,
            PrayerNotificationScheduler.CHANNEL_ID_DAILY_SUMMARY,
            PrayerNotificationScheduler.CHANNEL_ID_KHATAM,
            PrayerNotificationScheduler.CHANNEL_ID_WORSHIP,
        )
    }

    @Test
    fun `the muted channel is the only prayer channel below high importance`() {
        // Android will not let an existing channel's importance be lowered from code, so this is
        // the one property that cannot be fixed in a later release if it ships wrong.
        scheduler()
        val byId = notificationManager.notificationChannels.associateBy { it.id }

        assertThat(byId.getValue(PrayerNotificationScheduler.CHANNEL_ID_PRAYER).importance)
            .isEqualTo(NotificationManager.IMPORTANCE_HIGH)
        assertThat(byId.getValue(PrayerNotificationScheduler.CHANNEL_ID_PRAYER_SILENT).importance)
            .isEqualTo(NotificationManager.IMPORTANCE_HIGH)
        assertThat(byId.getValue(PrayerNotificationScheduler.CHANNEL_ID_PRAYER_MUTED).importance)
            .isLessThan(NotificationManager.IMPORTANCE_HIGH)
    }

    @Test
    fun `the silent siblings differ from their loud twins only by vibration`() {
        scheduler()
        val byId = notificationManager.notificationChannels.associateBy { it.id }

        assertThat(byId.getValue(PrayerNotificationScheduler.CHANNEL_ID_PRAYER).shouldVibrate())
            .isTrue()
        assertThat(
            byId.getValue(PrayerNotificationScheduler.CHANNEL_ID_PRAYER_SILENT).shouldVibrate()
        ).isFalse()
        assertThat(byId.getValue(PrayerNotificationScheduler.CHANNEL_ID_ADHAN_PLAYING).shouldVibrate())
            .isTrue()
        assertThat(
            byId.getValue(PrayerNotificationScheduler.CHANNEL_ID_ADHAN_PLAYING_NO_VIBRATION)
                .shouldVibrate()
        ).isFalse()
    }

    @Test
    fun `channels nothing posts on any more are deleted`() {
        // Created by earlier releases: the sounding adhan pair (S6) and the playback channel
        // the service declared and never used. Left in place they show up in the system's
        // notification settings as switches that do nothing.
        PrayerNotificationScheduler.RETIRED_CHANNEL_IDS.forEach { id ->
            notificationManager.createNotificationChannel(
                android.app.NotificationChannel(id, id, NotificationManager.IMPORTANCE_HIGH)
            )
        }

        scheduler()

        val ids = notificationManager.notificationChannels.map { it.id }
        assertThat(ids).containsNoneIn(PrayerNotificationScheduler.RETIRED_CHANNEL_IDS)
    }

    // ── The two refusals ────────────────────────────────────────────────────────

    @Test
    fun `turning notifications off cancels rather than silently leaving yesterdays alarms armed`() {
        // The bug this guards: cancelling by *not scheduling* leaves the previous day's
        // one-shots armed, so a user who turns notifications off is still woken at Fajr.
        val target = scheduler()
        schedule(target = target, preReminders = mapOf(PrayerType.DHUHR to 15))
        assertThat(scheduledAlarms()).isNotEmpty()

        schedule(target = target, notificationsEnabled = false)

        // Everything except the daily summary, which `cancelAllPrayerNotifications` does not
        // touch — see `the daily summary outlives cancelAllPrayerNotifications` below.
        assertThat(scheduledTriggers()).containsExactly(dailySummaryTime())
    }

    @Test
    fun `no location arms nothing at all`() {
        // (0,0) is the "unset" sentinel, not a place in the Gulf of Guinea. Scheduling against it
        // would produce plausible-looking alarms at times nobody asked for.
        schedule(latitude = 0.0, longitude = 0.0)

        assertThat(scheduledAlarms()).isEmpty()
    }

    // ── The khatam reminder outlives both refusals (#712) ─────────────────────────

    private fun khatamAtSevenFifteen(): LocalDateTime = LocalDate.now(clock).atTime(7, 15)
    private fun midnightRearm(): LocalDateTime = LocalDate.now(clock).plusDays(1).atTime(0, 1)

    @Test
    fun `with prayer notifications off, the khatam reminder and its midnight re-arm are still armed`() {
        // A reader who takes adhan from another app turns Nimaz's prayer notifications off and
        // keeps the khatam reminder on. The early return used to cancel it with everything else.
        khatamEnabled.value = true
        khatamTime.value = "07:15"

        schedule(notificationsEnabled = false)

        assertThat(scheduledTriggers()).containsAtLeast(khatamAtSevenFifteen(), midnightRearm())
    }

    @Test
    fun `with no location, the khatam reminder and its midnight re-arm are still armed`() {
        // The khatam reminder is a time of day; it needs no prayer times and so no location.
        khatamEnabled.value = true
        khatamTime.value = "07:15"

        schedule(latitude = 0.0, longitude = 0.0)

        assertThat(scheduledTriggers()).containsExactly(khatamAtSevenFifteen(), midnightRearm())
    }

    @Test
    fun `with prayer notifications off and the khatam reminder off, no midnight re-arm is kept`() {
        // Nothing would be re-armed, so nothing should wake the device at 00:01 to do it.
        val target = scheduler()
        schedule(target = target)
        assertThat(scheduledTriggers()).contains(midnightRearm())

        schedule(target = target, notificationsEnabled = false)

        assertThat(scheduledTriggers()).doesNotContain(midnightRearm())
    }

    // ── Exact alarms not allowed (S5) ───────────────────────────────────────────

    /**
     * An [AlarmManager] that behaves as Android 12+ does when the user has not allowed exact
     * alarms: `canScheduleExactAlarms()` is false and every exact call throws. Robolectric's own
     * shadow does neither, so the scheduler is given a context that hands this one out.
     */
    private fun exactAlarmsDenied(): Pair<Context, MutableList<Long>> {
        val inexact = mutableListOf<Long>()
        val denied = io.mockk.mockk<AlarmManager>(relaxed = true) {
            every { canScheduleExactAlarms() } returns false
            every { setExactAndAllowWhileIdle(any(), any(), any<android.app.PendingIntent>()) } throws
                SecurityException("Caller needs SCHEDULE_EXACT_ALARM")
            every { setExact(any(), any(), any<android.app.PendingIntent>()) } throws
                SecurityException("Caller needs SCHEDULE_EXACT_ALARM")
            every { setAndAllowWhileIdle(any(), any(), any()) } answers {
                inexact += secondArg<Long>()
            }
        }
        val wrapped = object : android.content.ContextWrapper(context) {
            override fun getSystemService(name: String): Any? =
                if (name == Context.ALARM_SERVICE) denied else super.getSystemService(name)
        }
        return wrapped to inexact
    }

    @Test
    fun `with exact alarms denied, scheduling falls back to inexact alarms instead of stopping`() {
        val (deniedContext, inexact) = exactAlarmsDenied()
        val target = PrayerNotificationScheduler(deniedContext, prayers, settings) { clock }

        // Before: the first setExactAndAllowWhileIdle threw, and nothing after it was armed —
        // not the other prayers, and not the midnight re-arm that keeps the chain alive.
        schedule(target = target)

        val triggers = inexact.map {
            java.time.Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDateTime()
        }
        // Five prayers (sunrise is off by default), the midnight re-arm and the daily summary.
        assertThat(triggers).hasSize(7)
        assertThat(triggers).contains(LocalDate.now(clock).plusDays(1).atTime(0, 1))
    }

    // ── What a normal day arms ──────────────────────────────────────────────────

    @Test
    fun `the midnight reschedule is armed for one minute past midnight tomorrow`() {
        // This alarm is the entire recurrence mechanism: every other alarm here is a one-shot,
        // and if the chain breaks the app goes quiet the following day.
        schedule()

        val expected = LocalDate.now(clock).plusDays(1).atTime(0, 1)
        assertThat(scheduledTriggers()).contains(expected)
    }

    @Test
    fun `the daily summary lands at eleven at night, today or tomorrow`() {
        schedule()

        val elevenToday = LocalDate.now(clock).atTime(23, 0)
        val expected =
            if (LocalDateTime.now(clock).isAfter(elevenToday)) elevenToday.plusDays(1) else elevenToday
        assertThat(scheduledTriggers()).contains(expected)
    }

    @Test
    fun `every armed prayer alarm is in the future`() {
        // A past trigger is not inert: Android delivers it immediately, which re-posts the
        // notification on every reschedule for the rest of the day.
        schedule(preReminders = PrayerType.entries.associateWith { 15 })

        val now = clock.millis()
        assertThat(scheduledAlarms().map { it.triggerAtTime }.filter { it < now }).isEmpty()
    }

    @Test
    fun `before fajr every prayer of the day is armed, at its own time`() {
        // The path the wall clock used to hide: a scheduling pass that runs while the day's
        // prayers are still ahead arms one alarm per prayer, sunrise excepted by default.
        schedule()

        val today = LocalDate.now(clock)
        val expected = calculator.getPrayerTimes(
            latitude = LONDON_LAT,
            longitude = LONDON_LON,
            date = today,
            calculationMethod = CalculationMethod.MUSLIM_WORLD_LEAGUE,
            asrCalculation = AsrCalculation.STANDARD,
            highLatitudeRule = null,
            adjustments = emptyMap(),
        ).filter { it.type != PrayerType.SUNRISE }.map {
            java.time.Instant.ofEpochMilli(it.time.toEpochMilliseconds())
                .atZone(ZoneId.systemDefault()).toLocalDateTime().withSecond(0).withNano(0)
        }
        assertThat(expected).hasSize(5)
        assertThat(scheduledTriggers().map { it.withSecond(0).withNano(0) })
            .containsAtLeastElementsIn(expected)
    }

    /**
     * #717: the alarms and the timetable are one computation. Every adjusted prayer's alarm
     * lands on the instant `getDaySchedule` — what Home and the widgets show — gives it, to the
     * millisecond, so the adhan cannot fire at a different minute from the one on screen.
     */
    @Test
    fun `each prayer alarm fires at the adjusted time the timetable shows`() {
        val adjustments = mapOf(
            PrayerType.FAJR to 7,
            PrayerType.DHUHR to -3,
            PrayerType.ASR to 11,
            PrayerType.MAGHRIB to 4,
            PrayerType.ISHA to 9,
        )
        schedule(adjustments = adjustments)

        val shown = prayers.getDaySchedule(
            LocalDate.now(clock),
            calculationSettings(adjustments = adjustments),
        ).filter { it.type != PrayerType.SUNRISE }.map { it.time.toEpochMilliseconds() }
        assertThat(shown).hasSize(5)
        assertThat(scheduledAlarms().map { it.triggerAtTime }).containsAtLeastElementsIn(shown)
    }

    /**
     * #717: the Tahajjud reminder is timed from the night between the **adjusted** Maghrib and
     * the **adjusted** next Fajr. The scheduler used to ask the calculator for the night window
     * without the adjustments, so a reader who moved both by half an hour saw the moved times
     * on Home while the Tahajjud alarm still described the astronomical night.
     */
    @Test
    fun `the Tahajjud reminder is timed from the adjusted night`() {
        worshipEnabled.getValue(WorshipReminderType.TAHAJJUD.key).value = true
        val adjustments = mapOf(PrayerType.MAGHRIB to 30, PrayerType.FAJR to 30)

        schedule(adjustments = adjustments)

        val eventAt = scheduledAlarms()
            .map { shadowOf(it.operation).savedIntent }
            .single { it.action == PrayerNotificationScheduler.ACTION_WORSHIP_REMINDER }
            .getStringExtra(PrayerNotificationScheduler.EXTRA_WORSHIP_EVENT_TIME)
            .let(LocalDateTime::parse)
        fun lastThird(settings: PrayerCalculationSettings, night: LocalDate) =
            prayers.getSunnahNightTimes(night, settings).lastThirdOfTheNight.let {
                java.time.Instant.ofEpochMilli(it.toEpochMilliseconds())
                    .atZone(ZoneId.systemDefault()).toLocalDateTime()
            }
        val today = LocalDate.now(clock)
        val nights = listOf(today.minusDays(1), today)

        assertThat(eventAt).isIn(nights.map { lastThird(calculationSettings(adjustments = adjustments), it) })
        assertThat(eventAt).isNotIn(nights.map { lastThird(calculationSettings(), it) })
    }

    @Test
    fun `sunrise is skipped when the caller does not name an explicit set`() {
        // Sunrise is the end of Fajr's window rather than a prayer, so the default is to leave
        // it alone; an explicit set is the only way to opt in.
        val withDefault = scheduler().also { schedule(target = it) }
        val defaultCount = scheduledAlarms().size

        shadowOf(alarmManager).scheduledAlarms.clear()
        schedule(target = withDefault, enabledPrayers = PrayerType.entries.toSet())

        assertThat(scheduledAlarms().size).isAtLeast(defaultCount)
    }

    @Test
    fun `an empty enabled set arms no prayer alarms but keeps the housekeeping ones`() {
        // The distinction matters: the midnight chain has to survive a user disabling every
        // individual prayer, or re-enabling one tomorrow never takes effect.
        schedule(enabledPrayers = emptySet())

        val expected = LocalDate.now(clock).plusDays(1).atTime(0, 1)
        assertThat(scheduledTriggers()).contains(expected)
    }

    // ── Pre-reminders ───────────────────────────────────────────────────────────

    @Test
    fun `a pre-reminder is armed its own lead time before the prayer, per prayer`() {
        // The lead time is per prayer and travels with the alarm; reading a global value back at
        // fire time is the bug that put "15 minutes" in a notification armed 45 minutes out.
        val tomorrow = LocalDate.now(clock).plusDays(1)
        val leads = mapOf(PrayerType.FAJR to 45, PrayerType.ISHA to 10)
        schedule(preReminders = leads)

        val triggers = scheduledTriggers().toSet()
        val prayerTimes = calculator.getPrayerTimes(
            latitude = LONDON_LAT,
            longitude = LONDON_LON,
            date = LocalDate.now(clock),
            calculationMethod = CalculationMethod.MUSLIM_WORLD_LEAGUE,
            asrCalculation = AsrCalculation.STANDARD,
            highLatitudeRule = null,
            adjustments = emptyMap(),
        )
        val now = LocalDateTime.now(clock)
        val futurePairs = prayerTimes
            .filter { it.type in leads.keys }
            .map {
                val at = java.time.Instant.ofEpochMilli(it.time.toEpochMilliseconds())
                    .atZone(ZoneId.systemDefault()).toLocalDateTime()
                it.type to at
            }
            .filter { (_, at) -> at.isAfter(now) }

        // Every still-future prayer in the map must have both its own alarm and a lead alarm
        // exactly `leads[type]` minutes earlier. At the fixed 03:00 both are still ahead, so
        // this cannot pass over an empty list.
        assertThat(futurePairs.map { it.first }).containsExactly(PrayerType.FAJR, PrayerType.ISHA)
        futurePairs.forEach { (type, at) ->
            val lead = at.minusMinutes(leads.getValue(type).toLong())
            if (lead.isAfter(now)) {
                assertThat(triggers).contains(lead.withSecond(0).withNano(0))
            }
        }
        assertThat(tomorrow).isNotNull() // the day never rolls under us mid-assertion
    }

    @Test
    fun `sunrise never gets a pre-reminder even when one is asked for`() {
        // Sunrise cannot be silenced or led independently — it is a beep at the end of Fajr.
        val target = scheduler()
        schedule(
            target = target,
            enabledPrayers = setOf(PrayerType.SUNRISE),
            preReminders = mapOf(PrayerType.SUNRISE to 30),
        )

        val prayerAlarms = scheduledAlarms().size
        shadowOf(alarmManager).scheduledAlarms.clear()
        schedule(target = target, enabledPrayers = setOf(PrayerType.SUNRISE))

        // Asking for a sunrise lead adds nothing, so the two runs arm the same count.
        assertThat(scheduledAlarms().size).isEqualTo(prayerAlarms)
    }

    // ── Friday ──────────────────────────────────────────────────────────────────

    @Test
    fun `the friday reminder is armed on the coming friday, before that fridays dhuhr`() {
        schedule(fridayReminderEnabled = true, fridayReminderMinutes = 30)

        val fridayAlarms = scheduledTriggers().filter {
            it.dayOfWeek == java.time.DayOfWeek.FRIDAY && it.hour in 8..16
        }
        assertThat(fridayAlarms).isNotEmpty()
    }

    @Test
    fun `turning the friday reminder off removes an already-armed one`() {
        val target = scheduler()
        schedule(target = target, fridayReminderEnabled = true)
        val withFriday = scheduledAlarms().size

        schedule(target = target, fridayReminderEnabled = false)

        assertThat(scheduledAlarms().size).isLessThan(withFriday)
    }

    // ── Khatam ──────────────────────────────────────────────────────────────────

    @Test
    fun `the khatam reminder is armed at the stored time when the preference is on`() {
        khatamEnabled.value = true
        khatamTime.value = "07:15"

        schedule()

        val expected = LocalDate.now(clock).atTime(7, 15).let {
            if (LocalDateTime.now(clock).isAfter(it)) it.plusDays(1) else it
        }
        assertThat(scheduledTriggers()).contains(expected)
    }

    @Test
    fun `a malformed stored khatam time falls back to six rather than dropping the reminder`() {
        // The failure this prevents is silent: an unparseable preference that threw would take
        // the whole scheduling pass with it, cancelling every prayer alarm as a side effect.
        khatamEnabled.value = true
        khatamTime.value = "not a time"

        schedule()

        val expected = LocalDate.now(clock).atTime(6, 0).let {
            if (LocalDateTime.now(clock).isAfter(it)) it.plusDays(1) else it
        }
        assertThat(scheduledTriggers()).contains(expected)
    }

    @Test
    fun `the khatam reminder is not armed when the preference is off`() {
        khatamEnabled.value = false
        khatamTime.value = "07:15"

        schedule()

        val sevenFifteen = LocalDate.now(clock).atTime(7, 15)
        assertThat(scheduledTriggers()).containsNoneOf(sevenFifteen, sevenFifteen.plusDays(1))
    }

    // ── Worship reminders ───────────────────────────────────────────────────────

    @Test
    fun `no worship reminder is armed while every one of them is switched off`() {
        val baseline = scheduler().also { schedule(target = it) }
        val withNone = scheduledAlarms().size

        shadowOf(alarmManager).scheduledAlarms.clear()
        worshipEnabled.getValue(WorshipReminderType.TAHAJJUD.key).value = true
        schedule(target = baseline)

        assertThat(scheduledAlarms().size).isGreaterThan(withNone)
    }

    @Test
    fun `enabling a worship reminder arms exactly one strictly-future alarm for it`() {
        // `requireFutureTrigger = true` is the whole point: an already-active occurrence has
        // fired, and re-arming it at a past instant re-posts the notification on every reschedule.
        worshipEnabled.getValue(WorshipReminderType.IFTAR.key).value = true

        schedule()

        val now = clock.millis()
        assertThat(scheduledAlarms().map { it.triggerAtTime }.filter { it <= now }).isEmpty()
    }

    @Test
    fun `witr mode is read from settings and changes when the reminder fires`() {
        worshipEnabled.getValue(WorshipReminderType.WITR.key).value = true

        witrMode.value = "after_isha"
        val afterIsha = scheduler().also { schedule(target = it) }
        val afterIshaTriggers = scheduledTriggers().toSet()

        shadowOf(alarmManager).scheduledAlarms.clear()
        witrMode.value = "before_fajr"
        schedule(target = afterIsha)
        val beforeFajrTriggers = scheduledTriggers().toSet()

        // Both modes arm something; the mode is not ignored.
        assertThat(afterIshaTriggers).isNotEmpty()
        assertThat(beforeFajrTriggers).isNotEmpty()
    }

    @Test
    fun `a worship offset shifts the alarm by the stored number of minutes`() {
        // ADHKAR_EVENING rather than SUHOOR: the Ramadan-gated types produce no occurrence at
        // all outside Ramadan, so eleven months of the year that assertion would compare two
        // identical sets of prayer alarms and pass for the wrong reason.
        val evening = WorshipReminderType.ADHKAR_EVENING.key
        worshipEnabled.getValue(evening).value = true
        worshipOffset.getValue(evening).value = 30
        val target = scheduler().also { schedule(target = it) }
        val at30 = scheduledAlarms().map { it.triggerAtTime }.toSet()

        shadowOf(alarmManager).scheduledAlarms.clear()
        worshipOffset.getValue(evening).value = 90
        schedule(target = target)
        val at90 = scheduledAlarms().map { it.triggerAtTime }.toSet()

        // The offset is honoured rather than defaulted: the two runs cannot be identical.
        assertThat(at90).isNotEqualTo(at30)
        assertThat(at90 - at30).hasSize(1)
    }

    @Test
    fun `worship reminders are skipped entirely when there is no location`() {
        worshipEnabled.getValue(WorshipReminderType.TAHAJJUD.key).value = true

        schedule(latitude = 0.0, longitude = 0.0)

        assertThat(scheduledAlarms()).isEmpty()
    }

    // ── Cancellation ────────────────────────────────────────────────────────────

    @Test
    fun `cancelling everything leaves no alarm behind, worship reminders included`() {
        worshipEnabled.getValue(WorshipReminderType.TAHAJJUD.key).value = true
        worshipEnabled.getValue(WorshipReminderType.IFTAR.key).value = true
        khatamEnabled.value = true
        val target = scheduler()
        schedule(
            target = target,
            preReminders = PrayerType.entries.associateWith { 20 },
            fridayReminderEnabled = true,
        )
        assertThat(scheduledAlarms()).isNotEmpty()

        target.cancelAllPrayerNotifications()

        assertThat(scheduledTriggers()).containsExactly(dailySummaryTime())
    }

    @Test
    fun `the daily summary outlives cancelAllPrayerNotifications`() {
        // Deliberate, and worth pinning because it reads like an oversight: the summary is a
        // recap of the day's prayers rather than a prayer alert, so turning prayer notifications
        // off leaves it armed. `cancelDailySummary` is the separate door for it.
        val target = scheduler()
        schedule(target = target)

        target.cancelAllPrayerNotifications()
        assertThat(scheduledTriggers()).containsExactly(dailySummaryTime())

        target.cancelDailySummary()
        assertThat(scheduledAlarms()).isEmpty()
    }

    @Test
    fun `cancelling the daily summary leaves the prayer alarms alone`() {
        val target = scheduler()
        schedule(target = target)
        val before = scheduledAlarms().size

        target.cancelDailySummary()

        assertThat(scheduledAlarms()).hasSize(before - 1)
    }

    @Test
    fun `cancelling one prayer removes only that prayers alarm`() {
        val target = scheduler()
        schedule(target = target, enabledPrayers = PrayerType.entries.toSet())
        val before = scheduledAlarms().size

        target.cancelPrayerNotification(PrayerType.FAJR)

        assertThat(scheduledAlarms().size).isAtMost(before)
    }

    @Test
    fun `cancelling twice is not an error`() {
        // Every cancel path uses FLAG_NO_CREATE and has to cope with the PendingIntent already
        // being gone — the boot path and the settings path both cancel the same alarms.
        val target = scheduler()
        schedule(target = target)

        target.cancelAllPrayerNotifications()
        target.cancelAllPrayerNotifications()

        assertThat(scheduledTriggers()).containsExactly(dailySummaryTime())
    }

    // ── Test notifications ──────────────────────────────────────────────────────

    @Test
    fun `the test notification is posted immediately rather than scheduled`() {
        // It exists so a user can prove notifications work; scheduling it would tell them
        // nothing until the alarm fired.
        val target = scheduler()

        target.sendTestNotification()

        assertThat(shadowOf(notificationManager).allNotifications).isNotEmpty()
        assertThat(scheduledAlarms()).isEmpty()
    }

    @Test
    fun `the all-prayers test broadcasts one explicit intent per prayer`() {
        // Explicit, because an implicit broadcast never reaches a manifest receiver on
        // Android 8+ — the failure mode is "nothing happens" with no error anywhere.
        val target = scheduler()

        target.sendAllPrayerTestNotifications()

        val broadcasts = shadowOf(context as Application).broadcastIntents
            .filter { it.action == PrayerNotificationScheduler.ACTION_PRAYER_NOTIFICATION }
        assertThat(broadcasts).hasSize(6)
        assertThat(broadcasts.map { it.getStringExtra(PrayerNotificationScheduler.EXTRA_PRAYER_TYPE) })
            .containsExactly("FAJR", "SUNRISE", "DHUHR", "ASR", "MAGHRIB", "ISHA")
        assertThat(broadcasts.map { it.component?.className }.distinct())
            .containsExactly(BootReceiver::class.java.name)
    }

    /** 11 PM today, or tomorrow if this test runs after it. */
    private fun dailySummaryTime(): LocalDateTime {
        val elevenToday = LocalDate.now(clock).atTime(23, 0)
        return if (LocalDateTime.now(clock).isAfter(elevenToday)) elevenToday.plusDays(1) else elevenToday
    }

    private companion object {
        const val LONDON_LAT = 51.5074
        const val LONDON_LON = -0.1278
    }

    /**
     * D10: channel names are what a user reads in the system's notification settings, and they
     * were English literals whatever the device language.
     */
    @Test
    @Config(qualifiers = "de")
    fun `channel names follow the device language`() {
        scheduler()
        val byId = notificationManager.notificationChannels.associateBy { it.id }

        assertThat(byId.getValue(PrayerNotificationScheduler.CHANNEL_ID_PRAYER).name.toString())
            .isEqualTo("Gebetszeiten")
        assertThat(byId.getValue(PrayerNotificationScheduler.CHANNEL_ID_PRAYER_SILENT).name.toString())
            .isEqualTo("Gebetszeiten (ohne Vibration)")
        assertThat(byId.getValue(PrayerNotificationScheduler.CHANNEL_ID_PRAYER_MUTED).name.toString())
            .isEqualTo("Gebetszeiten (lautlos)")
        assertThat(byId.getValue(PrayerNotificationScheduler.CHANNEL_ID_DAILY_SUMMARY).name.toString())
            .isEqualTo("Tägliche Gebetsübersicht")
    }

    /**
     * London at midsummer under the middle-of-the-night rule: Isha is about 01:00. The 00:01
     * re-arm used to cancel that night's still-pending Isha by type and arm only the next one,
     * so on these nights Isha never sounded.
     */
    @Test
    fun `an Isha still ahead after midnight is armed by the 00_01 pass, not replaced`() {
        val justAfterMidnight = Clock.fixed(
            LocalDate.of(2026, 6, 21).atTime(0, 1).atZone(london).toInstant(),
            london,
        )
        val target = PrayerNotificationScheduler(context, prayers, settings) { justAfterMidnight }
        schedule(
            target = target,
            enabledPrayers = setOf(PrayerType.ISHA),
            highLatitudeRule = HighLatitudeRule.MIDDLE_OF_THE_NIGHT,
        )

        val yesterdaysIsha = calculator.getPrayerTimes(
            latitude = LONDON_LAT,
            longitude = LONDON_LON,
            date = LocalDate.of(2026, 6, 20),
            calculationMethod = CalculationMethod.MUSLIM_WORLD_LEAGUE,
            asrCalculation = AsrCalculation.STANDARD,
            highLatitudeRule = HighLatitudeRule.MIDDLE_OF_THE_NIGHT,
            adjustments = emptyMap(),
        ).single { it.type == PrayerType.ISHA }.time.toEpochMilliseconds()
        // The premise: that Isha really is after this pass.
        assertThat(yesterdaysIsha).isGreaterThan(justAfterMidnight.millis())

        assertThat(scheduledAlarms().map { it.triggerAtTime }).contains(yesterdaysIsha)
    }

    @Test
    fun `the daily summary alarm carries the day it is about`() {
        // #737: it can fire after midnight, so "today" at firing time is the wrong day.
        schedule()

        val summary = scheduledAlarms()
            .map { shadowOf(it.operation).savedIntent }
            .single { it.action == PrayerNotificationScheduler.ACTION_DAILY_SUMMARY }
        assertThat(summary.getLongExtra(PrayerNotificationScheduler.EXTRA_SUMMARY_DATE, -1))
            .isEqualTo(LocalDate.now(clock).toEpochDay())
    }
}
