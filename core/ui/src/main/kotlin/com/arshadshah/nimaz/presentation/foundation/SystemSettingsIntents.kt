package com.arshadshah.nimaz.presentation.foundation

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/**
 * Intents into the system settings this app sends people to, each with its fallbacks.
 *
 * Not every device has a handler for every settings screen — some OEM, Go and managed-profile
 * builds have no `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` activity at all — and launching an
 * intent nobody handles throws `ActivityNotFoundException`, which crashed the onboarding
 * permission page and Home's "fix" banner. Each list ends with the app's own details page, which
 * every device has.
 */
object SystemSettingsIntents {

    fun batteryOptimization(packageName: String): List<Intent> = listOf(
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).setData(packageUri(packageName)),
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
        appDetails(packageName),
    )

    /** The app's notification settings — the only way back once notifications were denied twice. */
    fun appNotifications(packageName: String): List<Intent> = listOf(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
        appDetails(packageName),
    )

    private fun appDetails(packageName: String) =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(packageUri(packageName))

    private fun packageUri(packageName: String): Uri = Uri.parse("package:$packageName")
}

/**
 * Launches the first of [intents] this device can handle, with [launch] — an
 * `ActivityResultLauncher::launch` or `Context::startActivity`. Returns whether one launched.
 */
inline fun launchFirstAvailable(intents: List<Intent>, launch: (Intent) -> Unit): Boolean {
    for (intent in intents) {
        try {
            launch(intent)
            return true
        } catch (_: ActivityNotFoundException) {
            // Try the next, more general screen.
        }
    }
    return false
}
