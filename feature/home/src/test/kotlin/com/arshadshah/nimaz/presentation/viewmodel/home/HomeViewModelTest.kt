package com.arshadshah.nimaz.presentation.viewmodel.home

import com.arshadshah.nimaz.domain.repository.FakePermissionChecker
import com.arshadshah.nimaz.domain.repository.FakePowerSettings
import com.arshadshah.nimaz.core.text.FakeStringProvider
import com.arshadshah.nimaz.domain.repository.RecordingWidgetRefresher
import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.domain.time.FakeTodayProvider
import com.arshadshah.nimaz.domain.worship.NextWorshipResolver
import com.arshadshah.nimaz.domain.repository.SettingsRepository
import com.arshadshah.nimaz.domain.model.PrayerName
import com.arshadshah.nimaz.domain.model.PrayerStatus
import com.arshadshah.nimaz.domain.model.PrayerTime
import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.domain.repository.AnnouncementRepository
import com.arshadshah.nimaz.domain.repository.DuaRepository
import com.arshadshah.nimaz.domain.repository.FastingRepository
import com.arshadshah.nimaz.domain.repository.HadithRepository
import com.arshadshah.nimaz.domain.repository.PrayerRepository
import com.arshadshah.nimaz.domain.usecase.prayerCalculationSettings
import com.google.common.truth.Truth.assertThat
import io.mockk.clearMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.flow.flow
import app.cash.turbine.test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicReference
import com.arshadshah.nimaz.domain.usecase.buildAnnouncementUseCases
import com.arshadshah.nimaz.domain.usecase.buildDuaUseCases
import com.arshadshah.nimaz.domain.usecase.buildFastingUseCases
import com.arshadshah.nimaz.domain.usecase.buildHadithUseCases
import com.arshadshah.nimaz.domain.usecase.buildObserveEventCardsUseCase
import com.arshadshah.nimaz.domain.usecase.buildPrayerUseCases

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class HomeViewModelTest {

    // Unconfined so coroutines launched from init{} run eagerly during
    // construction — exactly like the production crash where Room's Flow emits
    // an initial value synchronously on an unconfined dispatch.
    private val testDispatcher = UnconfinedTestDispatcher()

    private lateinit var context: Context
    private lateinit var prayerRepository: PrayerRepository
    private lateinit var fastingRepository: FastingRepository
    private lateinit var hadithRepository: HadithRepository
    private lateinit var duaRepository: DuaRepository
    private lateinit var settingsRepository: SettingsRepository
    private val hijriOffset = kotlinx.coroutines.flow.MutableStateFlow(0)
    private val hijriSettings = object : com.arshadshah.nimaz.domain.repository.settings.HijriSettings {
        override val hijriDayOffset: kotlinx.coroutines.flow.Flow<Int> = hijriOffset
    }
    private lateinit var announcementRepository: AnnouncementRepository
    private lateinit var nextWorshipResolver: NextWorshipResolver

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)

        context = ApplicationProvider.getApplicationContext()
        prayerRepository = mockk(relaxed = true)
        fastingRepository = mockk(relaxed = true)
        hadithRepository = mockk(relaxed = true)
        duaRepository = mockk(relaxed = true)
        settingsRepository = mockk(relaxed = true)
        announcementRepository = mockk(relaxed = true)
        nextWorshipResolver = mockk(relaxed = true)
        every { announcementRepository.observeCurrentAnnouncement() } returns flowOf(null)

        // The today's-records Flow emits synchronously, mirroring Room emitting an
        // initial value during ViewModel init before the rest of the constructor
        // has finished running.
        every { prayerRepository.getTodayPrayerRecords() } returns flowOf(emptyMap())
        // The calculation settings must emit: the ViewModel mirrors them and skips the
        // recompute until they arrive, which is what a relaxed mock's empty flow would cause.
        every { prayerRepository.observeCalculationSettings() } returns
                flowOf(prayerCalculationSettings())
        every { prayerRepository.getDaySchedule(any(), any()) } returns emptyList()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val todayProvider = FakeTodayProvider(java.time.LocalDate.now())

    private fun createViewModel(): HomeViewModel {
        val announcementUseCases = buildAnnouncementUseCases(announcementRepository)
        return HomeViewModel(
            strings = FakeStringProvider(),
            permissions = FakePermissionChecker(),
            powerSettings = FakePowerSettings(),
            widgets = RecordingWidgetRefresher(),
            telemetry = RecordingTelemetry(),
            prayerUseCases = buildPrayerUseCases(prayerRepository),
            fastingUseCases = buildFastingUseCases(fastingRepository),
            hadithUseCases = buildHadithUseCases(hadithRepository),
            duaUseCases = buildDuaUseCases(duaRepository),
            locationSettings = settingsRepository,
            hijriSettings = hijriSettings,
            announcementUseCases = announcementUseCases,
            observeEventCards = buildObserveEventCardsUseCase(announcementUseCases),
            nextWorshipResolver = nextWorshipResolver,
            todayProvider = todayProvider,
        )
    }

    /**
     * Constructs the ViewModel while capturing any exception that escapes a
     * `launch {}` coroutine. In production such an exception is routed to the
     * thread's uncaught-exception handler, which crashes the app on the main
     * thread — it does NOT surface as a thrown constructor, so we must intercept
     * it the same way the platform does.
     */
    private fun captureUncaughtDuringConstruction(): Throwable? {
        val captured = AtomicReference<Throwable?>(null)
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, throwable ->
            captured.compareAndSet(null, throwable)
        }
        try {
            createViewModel()
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(previous)
        }
        return captured.get()
    }

    @Test
    fun `init does not crash when prayer records flow emits during construction`() {
        // Regression test for a NullPointerException: loadPrayerRecords() was
        // launched from init{} and collected getTodayPrayerRecords(), calling
        // _prayerRecords.update { } before the _prayerRecords MutableStateFlow had
        // been initialized — its property was declared *after* the init block, so
        // a synchronous emission dereferenced a null field.
        val uncaught = captureUncaughtDuringConstruction()

        assertThat(uncaught).isNull()
    }

    @Test
    fun `prayer records emitted during init do not raise NullPointerException`() {
        val records = mapOf(
            PrayerName.FAJR to PrayerStatus.PRAYED,
            PrayerName.DHUHR to PrayerStatus.NOT_PRAYED
        )
        every { prayerRepository.getTodayPrayerRecords() } returns flowOf(records)

        val uncaught = captureUncaughtDuringConstruction()

        assertThat(uncaught).isNull()
    }

    /** Six prayer instants spread either side of "now", so a next prayer exists. */
    private fun samplePrayerTimes(): List<PrayerTime> {
        val base = Clock.System.now()
        return listOf(
            PrayerTime(PrayerType.FAJR, base - 5.hours),
            PrayerTime(PrayerType.SUNRISE, base - 4.hours),
            PrayerTime(PrayerType.DHUHR, base - 1.hours),
            PrayerTime(PrayerType.ASR, base + 2.hours),
            PrayerTime(PrayerType.MAGHRIB, base + 5.hours),
            PrayerTime(PrayerType.ISHA, base + 6.hours),
        )
    }

    /**
     * Runs [body] against the shared test scheduler.
     *
     * Deliberately **not** `runTest`: `HomeViewModel` keeps two endless
     * `while (isActive) { delay(...) }` loops alive in `viewModelScope`, and
     * `runTest` drains its scheduler to idle when the body returns — which with an
     * endless delay loop means advancing virtual time forever, hanging the suite.
     * Here time is advanced only in bounded steps, and the collector scope is
     * cancelled explicitly.
     */
    private fun withScheduler(body: (TestCoroutineScheduler, CoroutineScope) -> Unit) {
        val scope = CoroutineScope(testDispatcher)
        try {
            body(testDispatcher.scheduler, scope)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `refreshing over loaded data never re-emits the loading state`() =
        withScheduler { scheduler, scope ->
            // Regression test for the home screen flashing a full-screen spinner
            // once a second. calculatePrayerTimes() set isLoading = true on every
            // call, including the per-second countdown refresh. That was invisible
            // while the whole body ran without suspending, but PR #319 added the
            // worship-card resolution — real DataStore I/O — in the middle of it,
            // which let the transient `true` reach the UI on every tick.
            every {
                prayerRepository.getDaySchedule(any(), any())
            } returns samplePrayerTimes()
            // Make the worship resolution genuinely suspend, exactly as the real
            // DataStore-backed resolver does. Without this the bug is unobservable.
            coEvery { nextWorshipResolver.nearest(any()) } coAnswers {
                delay(50)
                null
            }

            val viewModel = createViewModel()
            val seen = mutableListOf<Boolean>()
            scope.launch { viewModel.state.collect { seen += it.isLoading } }

            // First load: a spinner here is legitimate — there is nothing to show.
            viewModel.onEvent(HomeEvent.RefreshPrayerTimes)
            scheduler.advanceTimeBy(1_000)
            assertThat(viewModel.state.value.prayerTimes).isNotEmpty()

            // Everything from here on is a refresh over data already on screen.
            seen.clear()
            repeat(5) {
                viewModel.onEvent(HomeEvent.RefreshPrayerTimes)
                scheduler.advanceTimeBy(1_000)
            }

            assertThat(seen).doesNotContain(true)
        }

    @Test
    fun `countdown ticks do not re-resolve the worship card every second`() =
        withScheduler { scheduler, _ ->
            // The worship card's countdown renders in whole minutes, but resolving
            // it costs ~30 sequential DataStore reads. Ticking the countdown must
            // not drag that resolution along with it once a second.
            every {
                prayerRepository.getDaySchedule(any(), any())
            } returns samplePrayerTimes()
            coEvery { nextWorshipResolver.nearest(any()) } returns null

            val viewModel = createViewModel()
            viewModel.onEvent(HomeEvent.RefreshPrayerTimes)
            scheduler.advanceTimeBy(1_000)
            clearMocks(nextWorshipResolver, answers = false)

            // Thirty seconds of countdown ticks, well inside the 60s worship loop.
            scheduler.advanceTimeBy(30_000)

            coVerify(exactly = 0) { nextWorshipResolver.nearest(any()) }
        }

    @Test
    fun `a record arriving after the card is built updates Home without a tap`() =
        withScheduler { scheduler, _ ->
            // Home showed every prayer as unrecorded until you tapped one. `loadPrayerRecords()`
            // collected the records flow into `_prayerRecords`, but `_prayerRecords` is not part
            // of the exposed state: `publishPrayerDisplays()` snapshots it into
            // `PrayerTimeDisplay.prayerStatus`, and its only caller was `calculatePrayerTimes()`.
            // That runs when the day's schedule is computed — normally *before* Room has emitted
            // — so the card was built from an empty map and nothing republished when the records
            // landed. Tapping looked like a fix only because the tap handlers patch `_state`
            // directly.
            //
            // The ordering below is the real one, which is why the records flow has to be hot: a
            // `flowOf(records)` emits during construction and would pass against the broken code.
            every {
                prayerRepository.getDaySchedule(any(), any())
            } returns samplePrayerTimes()
            coEvery { nextWorshipResolver.nearest(any()) } returns null
            val records = MutableStateFlow<Map<PrayerName, PrayerStatus>>(emptyMap())
            every { prayerRepository.getTodayPrayerRecords() } returns records

            val viewModel = createViewModel()
            viewModel.onEvent(HomeEvent.RefreshPrayerTimes)
            scheduler.advanceTimeBy(1_000)

            assertThat(viewModel.state.value.prayerTimes).isNotEmpty()
            assertThat(viewModel.state.value.prayerTimes.map { it.prayerStatus })
                .doesNotContain(PrayerStatus.PRAYED)

            // Recorded somewhere else entirely: the tracker screen, a widget, or the
            // notification action. Home must follow it with no interaction of its own.
            records.value = mapOf(PrayerName.FAJR to PrayerStatus.PRAYED)
            scheduler.advanceTimeBy(1_000)

            val fajr = viewModel.state.value.prayerTimes.first { it.type == PrayerType.FAJR }
            assertThat(fajr.prayerStatus).isEqualTo(PrayerStatus.PRAYED)
        }

    @Test
    fun `a failing announcement store hides the banner instead of crashing Home`() =
        // withScheduler, not runTest: see its KDoc — the ViewModel's tickers never go idle.
        withScheduler { scheduler, scope ->
            every { announcementRepository.observeCurrentAnnouncement() } returns
                flow { throw IllegalStateException("announcements gone") }
            val viewModel = createViewModel()
            val seen = mutableListOf<AnnouncementUiState>()
            val captured = AtomicReference<Throwable?>(null)
            val previous = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { _, t -> captured.compareAndSet(null, t) }
            try {
                scope.launch { viewModel.announcement.collect { seen += it } }
                scheduler.advanceTimeBy(100)
                scheduler.runCurrent()
            } finally {
                Thread.setDefaultUncaughtExceptionHandler(previous)
            }

            assertThat(captured.get()).isNull()
            assertThat(seen.toSet()).containsExactly(AnnouncementUiState())
        }

}
