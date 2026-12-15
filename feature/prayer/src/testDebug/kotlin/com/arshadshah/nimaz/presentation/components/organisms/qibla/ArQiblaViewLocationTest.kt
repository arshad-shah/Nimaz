package com.arshadshah.nimaz.presentation.components.organisms.qibla

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.test.onNodeWithText
import com.arshadshah.nimaz.domain.model.CompassAccuracy
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * AR mode still says where the direction is computed from and how far to trust the compass.
 *
 * #783 moved that line out of the top bar and under the compass view's turn instruction, which
 * AR mode does not draw, so in AR it showed nowhere. It now rides in AR's bottom HUD.
 */
@RunWith(RobolectricTestRunner::class)
class ArQiblaViewLocationTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `AR mode shows the place and the compass accuracy`() {
        composeRule.setThemedContent {
            ArQiblaView(
                azimuth = 0f,
                animatedAzimuth = 0f,
                // Before the direction is known: accuracy matters most then.
                qiblaInfo = null,
                isFacingQibla = false,
                rotationToQibla = 0f,
                isCompassReady = true,
                compassAccuracy = CompassAccuracy.LOW,
                locationName = "County Dublin",
                // CameraX cannot bind under Robolectric.
                cameraPreview = { Box(it) },
            )
        }
        composeRule.onNodeWithText("County Dublin").assertExists()
        composeRule.onNodeWithText("Compass: Low").assertExists()
    }
}
