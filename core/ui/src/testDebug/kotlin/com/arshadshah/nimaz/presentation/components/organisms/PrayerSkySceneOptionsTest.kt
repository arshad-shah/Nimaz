package com.arshadshah.nimaz.presentation.components.organisms

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The prayer-times hero's own surface — the labels over the sky, rather than the sky itself.
 *
 * `PrayerSkySceneArtTest` draws the scene; what it does not assert is the text, because a bitmap
 * cannot tell you whether the time reads "13:04". Both pills are `GlassPill`s over the scene's own
 * backdrop, and they are the only two things on the hero a user actually reads.
 *
 * The top bar is all-three-or-nothing — a location *and* both actions — and it also decides
 * whether the status-bar band is reserved. Those three used to be separate nullable parameters,
 * so a partial combination was a real call that had to draw nothing; they are now one
 * [PrayerSkyNavigation], so a half-wired bar cannot be written at all, and what is left to pin is
 * that the bar appears with one and not without.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
class PrayerSkySceneOptionsTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private fun hero(
        navigation: PrayerSkyNavigation? = null,
        statusLabel: String,
    ) = @androidx.compose.runtime.Composable {
        Box(Modifier.fillMaxWidth().height(300.dp)) {
            PrayerSkyScene(
                timeOfDay = 0.53f,
                timeLabel = "13:04",
                statusLabel = statusLabel,
                modifier = Modifier,
                moonFraction = 0.25f,
                shape = RoundedCornerShape(4.dp),
                cloudsEnabled = false,
                sunriseFraction = 0.24f,
                sunsetFraction = 0.84f,
                navigation = navigation,
            )
        }
    }

    @Test
    fun `the hero reads out the time and the status`() {
        composeRule.setThemedContent {
            hero(statusLabel = "Dhuhr in 2 hours")()
        }

        composeRule.onNodeWithText("13:04").assertExists()
        composeRule.onNodeWithText("Dhuhr in 2 hours").assertExists()
    }

    @Test
    fun `the top bar appears only with a location and both actions`() {
        composeRule.setThemedContent {
            hero(
                navigation = PrayerSkyNavigation(
                    locationName = "Abbeyleix",
                    onBack = {},
                    onSettings = {},
                ),
                statusLabel = "Dhuhr in 2 hours",
            )()
        }

        composeRule.onNodeWithText("Abbeyleix").assertExists()
    }

    @Test
    fun `a scene with no navigation draws no bar`() {
        // The Home hero: labels over the sky, nothing under the system clock.
        composeRule.setThemedContent {
            hero(statusLabel = "no nav")()
        }

        composeRule.onNodeWithText("Abbeyleix").assertDoesNotExist()
        composeRule.onNodeWithText("no nav").assertExists()
    }

    @Test
    fun `the navigation's location click and trailing action reach the bar`() {
        composeRule.setThemedContent {
            hero(
                navigation = PrayerSkyNavigation(
                    locationName = "Abbeyleix",
                    onBack = {},
                    onSettings = {},
                    onLocationClick = {},
                    trailingAction = { androidx.compose.material3.Text("Today") },
                ),
                statusLabel = "with action",
            )()
        }

        composeRule.onNodeWithText("Abbeyleix").assertExists()
        composeRule.onNodeWithText("Today").assertExists()
    }
}
