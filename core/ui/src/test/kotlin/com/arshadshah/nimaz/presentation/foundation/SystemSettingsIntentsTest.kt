package com.arshadshah.nimaz.presentation.foundation

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SystemSettingsIntentsTest {

    @Test
    fun `a device without the battery request screen falls back instead of crashing`() {
        val launched = mutableListOf<String?>()
        val ok = launchFirstAvailable(SystemSettingsIntents.batteryOptimization("com.example")) { intent ->
            if (intent.action == Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS) {
                throw ActivityNotFoundException()
            }
            launched += intent.action
        }

        assertThat(ok).isTrue()
        assertThat(launched).containsExactly(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
    }

    @Test
    fun `every list ends at the app details page`() {
        listOf(
            SystemSettingsIntents.batteryOptimization("com.example"),
            SystemSettingsIntents.appNotifications("com.example"),
        ).forEach { intents ->
            assertThat(intents.last().action).isEqualTo(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            assertThat(intents.last().data.toString()).isEqualTo("package:com.example")
        }
    }

    @Test
    fun `nothing handled reports false rather than throwing`() {
        val ok = launchFirstAvailable(listOf(Intent("x"), Intent("y"))) { throw ActivityNotFoundException() }
        assertThat(ok).isFalse()
    }
}
