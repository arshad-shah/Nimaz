package com.arshadshah.nimaz.presentation.screens.home

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.common.formatFullDate
import com.arshadshah.nimaz.core.navigation.ScreenTags
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.Announcement
import com.arshadshah.nimaz.domain.model.AnnouncementType
import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.domain.model.WorshipReminderType
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.atoms.NimazSectionHeader
import com.arshadshah.nimaz.presentation.components.atoms.TickResolution
import com.arshadshah.nimaz.presentation.components.atoms.rememberNow
import com.arshadshah.nimaz.presentation.components.atoms.rememberToday
import com.arshadshah.nimaz.presentation.components.molecules.NimazBannerVariant
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorDefaults
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorState
import com.arshadshah.nimaz.presentation.components.molecules.NimazLoadingState
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox
import com.arshadshah.nimaz.presentation.components.organisms.EventCardUi
import com.arshadshah.nimaz.presentation.components.organisms.EventsCarousel
import com.arshadshah.nimaz.presentation.components.organisms.HomeAlsoTodaySection
import com.arshadshah.nimaz.presentation.components.organisms.HomeBannerItem
import com.arshadshah.nimaz.presentation.components.organisms.HomeBannerSlot
import com.arshadshah.nimaz.presentation.components.organisms.HomeDynamicTopBar
import com.arshadshah.nimaz.presentation.components.organisms.HomeHeader
import com.arshadshah.nimaz.presentation.components.organisms.HomeHero
import com.arshadshah.nimaz.presentation.components.organisms.HomeOccasionsSection
import com.arshadshah.nimaz.presentation.components.organisms.HomePrayerCard
import com.arshadshah.nimaz.presentation.components.organisms.TodayInfoCards
import com.arshadshah.nimaz.presentation.components.organisms.TodaysProgressCard
import com.arshadshah.nimaz.presentation.components.organisms.occasionEventCards
import com.arshadshah.nimaz.presentation.foundation.SystemSettingsIntents
import com.arshadshah.nimaz.presentation.foundation.launchFirstAvailable
import com.arshadshah.nimaz.presentation.foundation.tokens.EventOccasion
import com.arshadshah.nimaz.presentation.model.PrayerTimeDisplay
import com.arshadshah.nimaz.presentation.model.withClockState
import com.arshadshah.nimaz.presentation.theme.currentWindowSizeClass
import com.arshadshah.nimaz.presentation.theme.isCompact
import com.arshadshah.nimaz.presentation.update.LocalAppUpdateController
import com.arshadshah.nimaz.presentation.update.UpdateState
import com.arshadshah.nimaz.presentation.viewmodel.home.HomeEvent
import com.arshadshah.nimaz.presentation.viewmodel.home.HomeUiState
import com.arshadshah.nimaz.presentation.viewmodel.home.HomeViewModel
import kotlin.time.Instant

/**
 * The clock-derived slice of Home. The ViewModel publishes prayer *instants*; this turns them into
 * "which one is next / current / passed" and the instant to count down to, re-deriving on the
 * shared ticker.
 *
 * Minute resolution on purpose: these flags only change on minute boundaries, so reading seconds
 * here would recompose the whole screen 60× more often for no visible difference. The countdowns
 * themselves escalate to seconds inside the leaf components that show them.
 */
private data class HomeClock(
    val prayers: List<PrayerTimeDisplay>,
    val nextPrayer: PrayerType?,
    val nextPrayerAt: Instant?,
)

@Composable
private fun rememberHomeClock(state: HomeUiState): HomeClock {
    val now by rememberNow(TickResolution.MINUTES)
    return remember(state.prayerTimes, state.tomorrowFajrAt, now) {
        val prayers = state.prayerTimes.withClockState(now)
        val next = prayers.firstOrNull { it.isNext }
        HomeClock(
            prayers = prayers,
            // After Isha there is no "next" today, so wrap to tomorrow's Fajr.
            nextPrayer = next?.type ?: PrayerType.FAJR,
            nextPrayerAt = next?.timeAt ?: state.tomorrowFajrAt,
        )
    }
}

@Composable
fun HomeScreen(
    onNavigateToAlKahf: () -> Unit,
    onNavigateToDua: (duaId: String) -> Unit,
    onNavigateToPrayerTracker: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToPrayerSettings: () -> Unit,
    onOpenHadith: (hadithId: String) -> Unit = {},
    onOpenAnnouncementRoute: (String) -> Unit = {},
    /** Tapping the "Next Worship" card; the graph maps the type to a destination. */
    onOpenWorship: (WorshipReminderType) -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val onEvent = viewModel::onEvent

    // The dua of the moment is picked by the hour (morning, evening, before sleep). derivedStateOf
    // keeps this to one dispatch an hour; the shared ticker pauses in the background, so coming
    // back to the app re-checks too.
    val nowState = rememberNow(TickResolution.MINUTES)
    val hourOfDay by remember {
        derivedStateOf {
            java.time.Instant.ofEpochMilli(nowState.value.toEpochMilliseconds())
                .atZone(java.time.ZoneId.systemDefault()).hour
        }
    }
    LaunchedEffect(hourOfDay) { onEvent(HomeEvent.RefreshDailyDua(hourOfDay)) }

    val error = state.error
    // Draw edge-to-edge: the compact hero's living sky extends behind the status bar and the
    // dynamic top bar is an overlay that manages its own status-bar padding. The tablet path adds
    // statusBarsPadding itself.
    NimazScreenScaffold(contentWindowInsets = WindowInsets(0, 0, 0, 0)) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            when {
                state.isLoading -> NimazLoadingState()

                // Full-screen here, and only here, because this is the one loader whose output
                // the whole dashboard is arranged around: without today's prayer times there is
                // no next prayer, no countdown and no tracker row to draw.
                error != null -> NimazErrorState(
                    title = stringResource(error.message),
                    message = stringResource(R.string.home_prayer_times_failed_body),
                    kind = error.kind,
                    details = error.details,
                    primaryAction = NimazErrorDefaults.retry(
                        onRetry = { onEvent(HomeEvent.RefreshPrayerTimes) },
                        label = stringResource(R.string.try_again),
                    ),
                )

                else -> HomeDashboard(
                    state = state,
                    onEvent = onEvent,
                    onNavigateToAlKahf = onNavigateToAlKahf,
                    onNavigateToDua = onNavigateToDua,
                    onNavigateToPrayerTracker = onNavigateToPrayerTracker,
                    onNavigateToSettings = onNavigateToSettings,
                    onNavigateToPrayerSettings = onNavigateToPrayerSettings,
                    onOpenHadith = onOpenHadith,
                    onOpenAnnouncementRoute = onOpenAnnouncementRoute,
                    onOpenWorship = onOpenWorship,
                )
            }
        }
    }
}

/**
 * The loaded dashboard. Everything both layouts share — the clock-derived prayers, the date, the
 * banner queue, the prayer card — is built once here; the two layouts only arrange it.
 */
@Composable
private fun HomeDashboard(
    state: HomeUiState,
    onEvent: (HomeEvent) -> Unit,
    onNavigateToAlKahf: () -> Unit,
    onNavigateToDua: (duaId: String) -> Unit,
    onNavigateToPrayerTracker: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToPrayerSettings: () -> Unit,
    onOpenHadith: (hadithId: String) -> Unit,
    onOpenAnnouncementRoute: (String) -> Unit,
    onOpenWorship: (WorshipReminderType) -> Unit,
) {
    val clock = rememberHomeClock(state)
    // Keyed on the shared ticker's date, not read once: left open overnight the header kept
    // naming the day the screen was opened (P9).
    val today by rememberToday()
    val gregorianDate = remember(today) { today.formatFullDate() }
    val banners = homeBannerItems(state, onEvent, onOpenAnnouncementRoute)
    val openDailyHadith: (() -> Unit)? = state.dailyHadithId?.let { id -> { onOpenHadith(id) } }
    val onDismissCelebration: (String) -> Unit = { id -> onEvent(HomeEvent.DismissCelebration(id)) }
    val prayerCard: @Composable (Modifier) -> Unit = { modifier ->
        HomePrayerCard(
            prayers = clock.prayers,
            onSettingsClick = onNavigateToPrayerSettings,
            onTrackerClick = onNavigateToPrayerTracker,
            onSetPrayerStatus = { type, status -> onEvent(HomeEvent.SetPrayerStatus(type, status)) },
            modifier = modifier,
        )
    }

    if (currentWindowSizeClass().isCompact) {
        val listState = rememberLazyListState()
        // Continuous 0..1 progress driving the top-bar morph: complete by the time ~60% of the
        // hero has scrolled, so the compact bar is in place before the hero leaves the viewport.
        val topBarProgress by remember {
            derivedStateOf {
                val first = listState.layoutInfo.visibleItemsInfo.firstOrNull()
                when {
                    first == null -> 0f
                    first.index > 0 -> 1f
                    first.size <= 0 -> 0f
                    else -> ((-first.offset.toFloat()) / first.size / 0.6f).coerceIn(0f, 1f)
                }
            }
        }
        // The list draws under the bar; the bar overlays the sky and morphs from a location pill
        // into a prayer summary.
        Box(modifier = Modifier.fillMaxSize()) {
            NimazScrollbarBox(state = listState, modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    // Tagged so behavior tests can scroll to entries below the fold.
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(ScreenTags.HomeList),
                ) {
                    item(key = "hero") {
                        HomeHero(
                            hijriDate = state.hijriDate,
                            gregorianDate = gregorianDate,
                            nextPrayer = clock.nextPrayer,
                            nextPrayerAt = clock.nextPrayerAt,
                            sunriseFraction = state.sunriseFraction,
                            sunsetFraction = state.sunsetFraction,
                        )
                    }
                    if (banners.isNotEmpty()) {
                        item(key = "banner_slot") {
                            HomeBannerSlot(
                                items = banners,
                                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp),
                            )
                        }
                    }
                    // Today's Islamic occasion — above the prayer card on purpose: it appears on a
                    // handful of days a year, and on one of those days it is the more important
                    // thing on the screen.
                    if (state.celebrationCards.isNotEmpty()) {
                        item(key = "occasions") {
                            HomeOccasionsSection(
                                cards = state.celebrationCards,
                                onOpenRoute = onOpenAnnouncementRoute,
                                onDismiss = onDismissCelebration,
                                modifier = Modifier.padding(top = 12.dp),
                            )
                        }
                    }
                    item(key = "prayer_section") {
                        prayerCard(Modifier.padding(horizontal = 20.dp, vertical = 16.dp))
                    }
                    item(key = "also_today") {
                        HomeAlsoTodaySection(
                            isFriday = state.isFriday,
                            dailyHadith = state.dailyHadith,
                            dailyDua = state.dailyDua,
                            worshipCard = state.worshipCard,
                            onNavigateToAlKahf = onNavigateToAlKahf,
                            onOpenHadith = openDailyHadith ?: {},
                            onNavigateToDua = onNavigateToDua,
                            onOpenWorship = onOpenWorship,
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 34.dp),
                        )
                    }
                }
            }
            HomeDynamicTopBar(
                transitionProgress = topBarProgress,
                locationName = state.locationName,
                nextPrayer = clock.nextPrayer,
                nextPrayerAt = clock.nextPrayerAt,
                onSettingsClick = onNavigateToSettings,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            HomeHeader(
                locationName = state.locationName,
                hijriDate = state.hijriDate,
                gregorianDate = gregorianDate,
                nextPrayer = clock.nextPrayer,
                nextPrayerAt = clock.nextPrayerAt,
                onSettingsClick = onNavigateToSettings,
            )
            HomeBannerSlot(
                items = banners,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp),
            )
            // The tablet has no "Also today" list for the worship reminder and Jumu'ah, so they
            // lead its events carousel, ahead of today's occasions.
            val eventCards = buildList {
                state.worshipCard?.let { w ->
                    add(EventCardUi(occasion = EventOccasion.GENERIC, eyebrow = w.name, body = w.body, worship = w))
                }
                // JumuahCard sources its own strings; it needs only the instant.
                if (state.isFriday) {
                    add(EventCardUi(occasion = EventOccasion.JUMUAH, eyebrow = "", body = "", jumuahAt = state.jumuahAt))
                }
                addAll(occasionEventCards(state.celebrationCards, onOpenAnnouncementRoute, onDismissCelebration))
            }
            EventsCarousel(
                events = eventCards,
                modifier = Modifier.padding(top = 8.dp),
                onWorshipClick = onOpenWorship,
            )

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Left column: the phone's prayer card, header and status picker included (U5).
                val prayerScroll = rememberScrollState()
                NimazScrollbarBox(
                    state = prayerScroll,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                ) {
                    Column(modifier = Modifier.fillMaxSize().verticalScroll(prayerScroll)) {
                        prayerCard(Modifier.padding(horizontal = 4.dp, vertical = 8.dp))
                    }
                }

                // Right column: progress + today info.
                val todayScroll = rememberScrollState()
                NimazScrollbarBox(
                    state = todayScroll,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(todayScroll),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        TodaysProgressCard(
                            prayerTimes = clock.prayers,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        NimazSectionHeader(
                            title = stringResource(R.string.today),
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        TodayInfoCards(
                            fastingToday = state.fastingToday,
                            dailyHadith = state.dailyHadith,
                            dailyHadithReference = state.dailyHadithReference,
                            dailyHadithGrade = state.dailyHadithGrade,
                            dailyDua = state.dailyDua,
                            onHadithClick = openDailyHadith,
                            onDuaClick = state.dailyDua?.let { dua -> { onNavigateToDua(dua.duaId) } },
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        // Friday's Al-Kahf row (U5). The hadith, dua and worship reminder are
                        // already above, so the row stands alone.
                        HomeAlsoTodaySection(
                            isFriday = state.isFriday,
                            dailyHadith = null,
                            dailyDua = null,
                            worshipCard = null,
                            onNavigateToAlKahf = onNavigateToAlKahf,
                            onOpenHadith = {},
                            onNavigateToDua = onNavigateToDua,
                            onOpenWorship = onOpenWorship,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

// ──── Banner queue (shared by both layouts) ─────────────────────────────────

/**
 * Home's attention queue, in priority order: the active announcement, then the warnings that need
 * the user to act, then the informational update states. Empty when nothing applies — the slot
 * then renders nothing and the layout collapses.
 *
 * Owns the permission launchers, since the banners are their only callers; every launcher's result
 * re-reads the permissions so a granted warning goes away.
 */
@Composable
private fun homeBannerItems(
    state: HomeUiState,
    onEvent: (HomeEvent) -> Unit,
    onOpenAnnouncementRoute: (String) -> Unit,
): List<HomeBannerItem> {
    val context = LocalContext.current
    val refreshPermissions = { onEvent(HomeEvent.RefreshPermissions) }
    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { refreshPermissions() }
    val batteryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { refreshPermissions() }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        // When Android will not show the dialog — the user has said no twice on 13+, or the
        // device is on 12 or lower, where notifications are switched off in settings and this
        // request answers "denied" at once — the system's notification settings are the only way
        // back; send the person there.
        val dialogPossible = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.findActivity()?.let {
                ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.POST_NOTIFICATIONS)
            } == true
        if (!granted && !dialogPossible) {
            launchFirstAvailable(SystemSettingsIntents.appNotifications(context.packageName)) {
                context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        refreshPermissions()
    }
    val updateController = LocalAppUpdateController.current
    val updateState =
        updateController?.updateState?.collectAsStateWithLifecycle()?.value ?: UpdateState.Idle

    @Composable
    fun banner(
        id: String,
        icon: ImageVector,
        title: Int,
        variant: NimazBannerVariant,
        subtitle: Int? = null,
        actionLabel: Int? = null,
        isLoading: Boolean = false,
        onAction: (() -> Unit)? = null,
    ) = HomeBannerItem(
        id = id,
        icon = icon,
        title = stringResource(title),
        variant = variant,
        subtitle = subtitle?.let { stringResource(it) },
        actionLabel = actionLabel?.let { stringResource(it) },
        onAction = onAction,
        isLoading = isLoading,
    )

    val announcement = state.announcement
    return buildList {
        if (announcement != null) {
            val cta: (() -> Unit)? = if (state.showAnnouncementCta) {
                {
                    onEvent(HomeEvent.AnnouncementCtaClicked)
                    announcement.route?.let(onOpenAnnouncementRoute)
                }
            } else null
            add(
                HomeBannerItem(
                    id = announcement.id,
                    icon = announcement.icon(),
                    title = announcement.title,
                    subtitle = announcement.body,
                    variant = NimazBannerVariant.INFO,
                    actionLabel = announcement.ctaLabel.takeIf { cta != null },
                    onAction = cta,
                    onDismiss = if (announcement.dismissable) {
                        { onEvent(HomeEvent.DismissAnnouncement) }
                    } else null,
                )
            )
        }
        if (!state.hasNotificationPermission) {
            // On every version: the launcher's result sends the person to the system settings
            // whenever Android will not show the dialog.
            add(banner("notifications", Icons.Default.Notifications, R.string.notifications_disabled_title,
                NimazBannerVariant.WARNING, R.string.notifications_disabled_subtitle, R.string.enable) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            })
        }
        if (!state.hasLocationPermission) {
            add(banner("location", Icons.Default.LocationOn, R.string.location_permission_title,
                NimazBannerVariant.WARNING, R.string.location_permission_subtitle, R.string.grant) {
                locationLauncher.launch(
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                )
            })
        }
        if (state.isBatteryOptimized) {
            add(banner("battery", Icons.Default.BatteryAlert, R.string.battery_optimization_title,
                NimazBannerVariant.WARNING, R.string.battery_optimization_subtitle, R.string.fix) {
                launchFirstAvailable(SystemSettingsIntents.batteryOptimization(context.packageName)) {
                    batteryLauncher.launch(it)
                }
            })
        }
        when (updateState) {
            is UpdateState.UpdateAvailable -> add(banner("update_available", Icons.Default.Download,
                R.string.update_available, NimazBannerVariant.UPDATE, R.string.update_available_subtitle,
                R.string.update_action) { updateController?.startUpdate() })
            is UpdateState.Starting -> add(banner("starting_update", Icons.Default.Download,
                R.string.starting_update, NimazBannerVariant.UPDATE, isLoading = true))
            is UpdateState.Downloading -> add(banner("downloading", Icons.Default.Download,
                R.string.downloading_update, NimazBannerVariant.UPDATE, isLoading = true))
            is UpdateState.Downloaded -> add(banner("update_ready", Icons.Default.Refresh,
                R.string.update_ready, NimazBannerVariant.UPDATE, R.string.update_ready_subtitle,
                R.string.restart) { updateState.completeUpdate() })
            else -> Unit
        }
    }
}

/** The banner never holds a CELEBRATION — those render as occasion cards. */
private fun Announcement.icon() = when (type) {
    AnnouncementType.CHANGELOG -> Icons.Default.NewReleases
    AnnouncementType.PRIVACY, AnnouncementType.TOS -> Icons.Default.Policy
    else -> Icons.Default.Info
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
