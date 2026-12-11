package com.arshadshah.nimaz.presentation.screens.settings

import android.Manifest
import com.arshadshah.nimaz.presentation.theme.AdaptiveSpacing
import com.arshadshah.nimaz.presentation.theme.nimazContentWidth
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.core.navigation.ScreenTags
import com.arshadshah.nimaz.core.util.NotificationDiagnostics
import com.arshadshah.nimaz.data.audio.AdhanSound
import com.arshadshah.nimaz.domain.model.PrayerAlertStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadge
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.components.molecules.NimazBanner
import com.arshadshah.nimaz.presentation.components.molecules.NimazBannerVariant
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuDivider
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuGroup
import com.arshadshah.nimaz.presentation.components.molecules.NimazSettingsItem
import com.arshadshah.nimaz.presentation.components.organisms.NimazBackTopAppBar
import com.arshadshah.nimaz.presentation.viewmodel.settings.NotificationSummary
import com.arshadshah.nimaz.presentation.viewmodel.settings.SettingsEvent
import com.arshadshah.nimaz.presentation.viewmodel.settings.SettingsViewModel
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox
import androidx.compose.foundation.lazy.rememberLazyListState

/**
 * Notifications hub (#301): a master switch and five rows into focused subscreens.
 *
 * Each row's subtitle reports what is actually set — read from [SettingsViewModel.notificationSummary],
 * which follows DataStore, never from this instance's `notificationState` snapshot, because the
 * subscreens each run their own ViewModel (S8) — rather than describing what the screen
 * behind it contains — the hub is where you check your settings, not just a menu. The
 * warning banner appears only when the device is genuinely in a state that would delay or
 * drop alerts; it is read from the OS on every resume, and it links to Diagnostics.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationSettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToPrayers: () -> Unit = {},
    onNavigateToWorshipReminders: () -> Unit = {},
    onNavigateToWeekly: () -> Unit = {},
    onNavigateToSound: () -> Unit = {},
    onNavigateToDiagnostics: () -> Unit = {},
    // Seams for the two permission actions; null uses the real ones. Tests pass their own.
    onRequestNotificationPermission: (() -> Unit)? = null,
    onOpenNotificationSettings: (() -> Unit)? = null,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val notificationState by viewModel.notificationState.collectAsStateWithLifecycle()
    val summary by viewModel.notificationSummary.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    // Re-read on every resume: the user may have just left to grant a permission, and a
    // banner still warning about it would read as the fix not having worked.
    val context = LocalContext.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow
        .collectAsStateWithLifecycle()
    val diagnostics = remember(lifecycleState) {
        if (lifecycleState.isAtLeast(Lifecycle.State.RESUMED)) {
            NotificationDiagnostics.read(context)
        } else {
            null
        }
    }

    // S17: someone who skipped the permission in onboarding could turn alerts on here and never
    // be asked, and nothing would arrive. Turning them on asks (Android 13+); while they stay
    // blocked a banner says so, with Allow opening the system's notification settings — the only
    // way back once the user has said no twice.
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* The resume that follows the dialog re-reads the diagnostics. */ }
    val requestPermission = onRequestNotificationPermission ?: {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val openNotificationSettings = onOpenNotificationSettings ?: {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
    val notificationsBlocked = diagnostics?.notificationsPermitted == false

    NimazScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            NimazBackTopAppBar(
                title = stringResource(R.string.notifications),
                onBackClick = onNavigateBack,
                scrollBehavior = scrollBehavior
            )
        }
    ) { paddingValues ->
        val scrollbarState = rememberLazyListState()
        NimazScrollbarBox(
            state = scrollbarState,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
        ) {
            LazyColumn(
                state = scrollbarState,
                modifier = Modifier.fillMaxSize().nimazContentWidth(AdaptiveSpacing.maxContentWidth()).testTag(ScreenTags.NotificationsList).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item { Spacer(modifier = Modifier.height(4.dp)) }

                item {
                    NimazMenuGroup {
                        NimazSettingsItem(
                            title = stringResource(R.string.notification_settings_enable),
                            subtitle = stringResource(R.string.notification_settings_enable_subtitle),
                            checked = notificationState.notificationsEnabled,
                            onCheckedChange = {
                                viewModel.onEvent(SettingsEvent.SetNotificationsEnabled(it))
                                if (it && notificationsBlocked) requestPermission()
                            }
                        )
                    }
                }

                if (notificationState.notificationsEnabled) {
                    if (notificationsBlocked) {
                        item {
                            NimazBanner(
                                title = stringResource(R.string.notif_permission_blocked_title),
                                message = stringResource(R.string.notif_permission_blocked_message),
                                variant = NimazBannerVariant.ERROR,
                                actionLabel = stringResource(R.string.notif_permission_allow),
                                onAction = openNotificationSettings,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else if (diagnostics?.hasProblem == true) {
                        item {
                            NimazBanner(
                                title = stringResource(R.string.notif_hub_delivery_warning),
                                variant = NimazBannerVariant.WARNING,
                                onClick = onNavigateToDiagnostics,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    item {
                        NimazMenuGroup {
                            NimazSettingsItem(
                                title = stringResource(R.string.notif_hub_prayers_title),
                                subtitle = prayersSubtitle(
                                    summary.fajrAlertStyle,
                                    summary.reminderEnabled,
                                    summary.reminderMinutes
                                ),
                                value = stringResource(
                                    R.string.notif_hub_count_of,
                                    summary.enabledPrayerCount,
                                    5
                                ),
                                onClick = onNavigateToPrayers,
                                showArrow = true
                            )
                            NimazMenuDivider(inset = false)
                            NimazSettingsItem(
                                title = stringResource(R.string.notif_hub_sound_title),
                                subtitle = soundSubtitle(summary),
                                onClick = onNavigateToSound,
                                showArrow = true
                            )
                        }
                    }

                    item {
                        NimazMenuGroup {
                            NimazSettingsItem(
                                title = stringResource(R.string.worship_settings_title),
                                subtitle = stringResource(R.string.notif_hub_worship_subtitle),
                                value = stringResource(
                                    R.string.notif_hub_count_on,
                                    summary.worshipRemindersOn
                                ),
                                onClick = onNavigateToWorshipReminders,
                                showArrow = true
                            )
                            NimazMenuDivider(inset = false)
                            NimazSettingsItem(
                                title = stringResource(R.string.notif_hub_weekly_title),
                                subtitle = weeklySubtitle(summary),
                                onClick = onNavigateToWeekly,
                                showArrow = true
                            )
                        }
                    }

                    item {
                        NimazMenuGroup {
                            NimazSettingsItem(
                                title = stringResource(R.string.notif_hub_diagnostics_title),
                                subtitle = stringResource(R.string.notif_hub_diagnostics_subtitle),
                                onClick = onNavigateToDiagnostics,
                                showArrow = true,
                                trailingContent = if (diagnostics?.hasProblem == true) {
                                    {
                                        NimazBadge(
                                            text = stringResource(R.string.notif_diag_needs_attention),
                                            tone = NimazTone.WARNING
                                        )
                                    }
                                } else {
                                    null
                                }
                            )
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}

/** Fajr's settings, standing in for the set: one line cannot report five different ones. */
@Composable
private fun prayersSubtitle(
    style: PrayerAlertStyle,
    reminderEnabled: Boolean,
    reminderMinutes: Int,
): String {
    val styleLabel = stringResource(NotificationHubSubtitles.alertStyle(style))
    if (!reminderEnabled) return styleLabel
    return stringResource(
        R.string.notif_prayer_summary,
        styleLabel,
        pluralStringResource(
            R.plurals.notif_reminder_minutes_before,
            reminderMinutes,
            reminderMinutes
        )
    )
}

@Composable
private fun soundSubtitle(state: NotificationSummary): String = stringResource(
    NotificationHubSubtitles.sound(state.respectDnd, state.vibrationEnabled),
    AdhanSound.fromName(state.selectedAdhanSound).displayName
)

@Composable
private fun weeklySubtitle(state: NotificationSummary): String = stringResource(
    NotificationHubSubtitles.weekly(
        jumuahEnabled = state.fridayReminderEnabled,
        khatamEnabled = state.khatamReminderEnabled
    )
)
