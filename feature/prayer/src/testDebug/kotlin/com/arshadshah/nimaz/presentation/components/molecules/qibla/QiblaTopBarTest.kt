package com.arshadshah.nimaz.presentation.components.molecules.qibla

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.arshadshah.nimaz.domain.model.CompassAccuracy
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent

import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Tests for [QiblaTopBar] and [QiblaLocationLine].
 *
 * Since #783 the bar is the glass-pill `NimazTopAppBar` every tab uses — the "Qibla" title, a
 * camera icon and a calibrate icon — and the location/accuracy line is content under the turn
 * instruction, so the assertions on that text test [QiblaLocationLine] instead.
 */
@RunWith(RobolectricTestRunner::class)
class QiblaTopBarTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun rendersLocationNameWhenProvided() {
        composeRule.setThemedContent {
            QiblaLocationLine(locationName = "London, UK", accuracy = CompassAccuracy.HIGH)
        }
        composeRule.onNodeWithText("London, UK").assertExists()
    }

    @Test
    fun rendersAccuracyLabel() {
        composeRule.setThemedContent {
            QiblaLocationLine(locationName = "London, UK", accuracy = CompassAccuracy.MEDIUM)
        }
        // Says what is medium: a bare "Medium" beside the place named nothing (#784).
        composeRule.onNodeWithText("Compass: Medium").assertExists()
    }

    /** The label is the translated resource, not the enum's name — "High" leaked into every locale. */
    @Test
    @Config(qualifiers = "tr")
    fun accuracyLabelIsTranslated() {
        composeRule.setThemedContent {
            QiblaLocationLine(locationName = "Dublin", accuracy = CompassAccuracy.HIGH)
        }
        composeRule.onNodeWithText("Pusula: Yüksek").assertExists()
        composeRule.onNodeWithText("High", substring = true).assertDoesNotExist()
    }

    /** #783: the bar is titled "Qibla" as a heading, and carries no location or accuracy text. */
    @Test
    fun barIsTheQiblaTitleWithoutTheLocationLine() {
        composeRule.setThemedContent {
            QiblaTopBar(isArMode = false, onCameraToggle = {}, onCalibrate = {})
        }
        composeRule.onNode(hasText("Qibla") and isHeading()).assertIsDisplayed()
        composeRule.onNodeWithText("Compass:", substring = true).assertDoesNotExist()
    }

    /** A blank location still shows the accuracy — the line is never empty. */
    @Test
    fun locationLineWithoutAPlaceStillShowsTheAccuracy() {
        composeRule.setThemedContent {
            QiblaLocationLine(locationName = null, accuracy = CompassAccuracy.LOW)
        }
        composeRule.onNodeWithText("Compass: Low").assertExists()
    }

    @Test
    fun cameraToggleCallbackFires() {
        var fired = false
        composeRule.setThemedContent {
            QiblaTopBar(
                isArMode = false,
                onCameraToggle = { fired = true },
                onCalibrate = {},
            )
        }
        composeRule.onNodeWithContentDescription("Point with the camera").performClick()
        assertThat(fired).isTrue()
    }

    @Test
    fun calibrateCallbackFires() {
        var fired = false
        composeRule.setThemedContent {
            QiblaTopBar(
                isArMode = false,
                onCameraToggle = {},
                onCalibrate = { fired = true },
            )
        }
        composeRule.onNodeWithContentDescription("Calibrate Compass").performClick()
        assertThat(fired).isTrue()
    }

    @Test
    fun cameraButtonShowsBackLabelInArMode() {
        composeRule.setThemedContent {
            QiblaTopBar(
                isArMode = true,
                onCameraToggle = {},
                onCalibrate = {},
            )
        }
        composeRule.onNodeWithContentDescription("Back to the compass").assertIsDisplayed()
    }
}
