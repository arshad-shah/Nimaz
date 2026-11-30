package com.arshadshah.nimaz.presentation.screens.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.testing.SettingsViewModelHarness
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import androidx.compose.ui.test.onNodeWithText
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * S8: the hub's subtitles against a **real** `SettingsViewModel`, changed from somewhere else.
 *
 * Every settings destination gets its own ViewModel instance; DataStore is what they share. The
 * hub read the weekly, sound and worship rows from `notificationState`, a snapshot its own
 * instance took on construction — so turning the Jumu'ah reminder on in the Weekly screen and
 * coming back left the hub saying it was off. Changing the stub's flow after composition is
 * exactly that: another instance writing the preference.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2200dp")
class NotificationHubLiveTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val harness = SettingsViewModelHarness()

    private fun show() {
        val viewModel = harness.build()
        composeRule.setThemedContent {
            NotificationSettingsScreen(onNavigateBack = {}, viewModel = viewModel)
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `turning the Jumuah reminder on elsewhere updates the weekly row`() {
        show()
        composeRule.onNodeWithText(context.getString(R.string.notif_hub_weekly_none)).assertExists()

        harness.repo.fridayReminderEnabled.value = true
        composeRule.waitForIdle()

        composeRule.onNodeWithText(context.getString(R.string.notif_hub_weekly_jumuah)).assertExists()
    }

    @Test
    fun `changing Do Not Disturb or the voice elsewhere updates the sound row`() {
        show()

        harness.repo.adhanRespectDnd.value = false
        harness.repo.notificationVibration.value = false
        harness.repo.selectedAdhanSound.value = "MAKKAH"
        composeRule.waitForIdle()

        val makkah = com.arshadshah.nimaz.data.audio.AdhanSound.fromName("MAKKAH").displayName
        composeRule.onNodeWithText(context.getString(R.string.notif_hub_sound_plain, makkah))
            .assertExists()
    }

    @Test
    fun `a worship reminder switched on elsewhere is counted`() {
        val isha = harness.repo.worshipEnabled.getOrPut("tahajjud") { MutableStateFlow(false) }
        show()
        composeRule.onNodeWithText(context.getString(R.string.notif_hub_count_on, 0)).assertExists()

        isha.value = true
        composeRule.waitForIdle()

        composeRule.onNodeWithText(context.getString(R.string.notif_hub_count_on, 1)).assertExists()
    }
}
