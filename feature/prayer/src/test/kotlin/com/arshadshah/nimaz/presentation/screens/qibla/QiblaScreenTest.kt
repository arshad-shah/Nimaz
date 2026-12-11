package com.arshadshah.nimaz.presentation.screens.qibla

import android.Manifest
import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.CompassAccuracy
import com.arshadshah.nimaz.domain.model.CompassData
import com.arshadshah.nimaz.domain.model.QiblaCalculator
import com.arshadshah.nimaz.domain.model.QiblaInfo
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorKind
import com.arshadshah.nimaz.presentation.viewmodel.UiError
import com.arshadshah.nimaz.presentation.viewmodel.prayer.QiblaEvent
import com.arshadshah.nimaz.presentation.viewmodel.prayer.QiblaUiState
import com.arshadshah.nimaz.presentation.viewmodel.prayer.QiblaViewModel
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The qibla screen's own logic: the compass lifecycle, the error surface, and the camera gate.
 *
 * The compass drawing itself is `CompassQiblaView`'s (tested separately). What is *here* is the
 * wiring around it, and every piece of it fails silently:
 *
 * - **The sensor lifecycle.** `StartCompass`/`StopCompass` are dispatched from a
 *   `DisposableEffect`. A screen that never sends `Stop` leaves the magnetometer registered after
 *   the reader has navigated away — a battery drain nobody can see and nothing else will catch.
 * - **The error surface only shows when there is nothing to draw.** A refresh that fails while a
 *   bearing is already on screen must not replace a working compass with a red message.
 * - **The camera gate.** AR mode is `state.isArMode && cameraPermissionGranted`, held in local
 *   state the ViewModel cannot see, so no ViewModel test can reach it. Getting it wrong points
 *   the camera surface at a permission that was never granted, or strands a reader who denied it
 *   with no explanation.
 */
@RunWith(RobolectricTestRunner::class)
// Density pinned deliberately: `lightZ` is a theme dimension resolved against
// `DisplayMetrics.density`, and a class that inherits its density can have Robolectric's renderer
// setup reject it as `Infinity` and throw out of the compose rule's `before` — before a line of
// this screen runs. See the camera note in the module's build file.
@Config(qualifiers = "w411dp-h891dp-mdpi")
class QiblaScreenTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val state = MutableStateFlow(QiblaUiState())
    private val events = mutableListOf<QiblaEvent>()

    private val viewModel: QiblaViewModel = mockk(relaxed = true) {
        // Counted: the root reads `qiblaState` once per recomposition of the whole screen.
        every { qiblaState } answers { rootRecompositions++; this@QiblaScreenTest.state }
        every { onEvent(any()) } answers { events += firstArg<QiblaEvent>() }
    }

    private var backs = 0
    private var rootRecompositions = 0
    private var locationOpens = 0

    /** The screen's lifecycle, driven by the test: Home button = STARTED -> CREATED. */
    private val lifecycleOwner = object : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this).apply {
            currentState = Lifecycle.State.RESUMED
        }
        override val lifecycle: Lifecycle get() = registry
    }
    private var activity: ComponentActivity? = null

    /** Drives the screen out of the composition, which is the `onDispose` the sensors hang on. */
    private val onScreen = mutableStateOf(true)

    private fun str(@StringRes id: Int): String =
        ApplicationProvider.getApplicationContext<Context>().getString(id)

    private fun grantCamera() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .grantPermissions(Manifest.permission.CAMERA)
    }

    private fun render() {
        composeRule.setThemedContent {
            val context = LocalContext.current
            SideEffect { activity = context as? ComponentActivity }
            if (onScreen.value) {
                CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                    QiblaScreen(
                        onNavigateBack = { backs++ },
                        onOpenLocation = { locationOpens++ },
                        viewModel = viewModel,
                        // No CameraX under Robolectric: there is no camera to bind, and the
                        // half-initialised provider it leaves behind is what made this class
                        // flaky. The seam stands in a marker the AR test can find.
                        cameraPreview = { modifier -> Box(modifier.testTag(FAKE_PREVIEW)) },
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun pointing(
        bearing: Double = 119.0,
        accuracy: CompassAccuracy = CompassAccuracy.HIGH,
    ) = QiblaUiState(
        qiblaDirection = QiblaCalculator.calculateQiblaDirection(53.35, -6.26),
        qiblaInfo = QiblaInfo(
            direction = QiblaCalculator.calculateQiblaDirection(53.35, -6.26),
            locationName = "Dublin, Ireland",
            latitude = 53.35,
            longitude = -6.26,
            distanceToMecca = 4_900.0,
        ),
        compassData = CompassData(azimuth = bearing.toFloat(), accuracy = accuracy, timestamp = 0L),
        isCompassReady = true,
        isLoading = false,
    )

    /**
     * P12. The compass publishes about fifty readings a second, and the screen's root read every
     * one — so the top bar, the error arm and the scaffold recomposed fifty times a second for a
     * needle that is one composable deep.
     */
    @Test
    fun `compass readings recompose the compass, not the whole screen`() {
        state.value = pointing()
        render()
        val before = rootRecompositions

        repeat(50) { i ->
            state.value = state.value.copy(
                animatedAzimuth = i.toFloat(),
                compassData = state.value.compassData.copy(azimuth = i.toFloat()),
                rotationToQibla = 119f - i,
            )
            composeRule.waitForIdle()
        }

        assertThat(rootRecompositions - before).isEqualTo(0)
    }

    @Test
    fun `the compass is started on entry and stopped when the screen leaves`() {
        state.value = pointing()
        render()

        assertThat(events).containsExactly(QiblaEvent.StartCompass)

        // Leaving the screen is a disposal, not a lifecycle callback the ViewModel can observe.
        onScreen.value = false
        composeRule.waitForIdle()

        assertThat(events).contains(QiblaEvent.StopCompass)
    }

    /**
     * P4. Both buttons were wired to nothing: "Try again" dispatched an empty branch and "Set
     * location" set a flag no composable read. With no location there is nothing to retry, so
     * the one way out is the Location screen.
     */
    @Test
    fun `with no location set, Set location opens the Location screen`() {
        state.value = QiblaUiState(
            isLoading = false,
            error = UiError(message = R.string.qibla_no_location, kind = NimazErrorKind.LOCATION),
        )
        render()

        composeRule.onNodeWithText(str(R.string.qibla_no_location)).assertIsDisplayed()
        // A retry that cannot change anything is a button that does nothing.
        composeRule.onNodeWithText(str(R.string.try_again)).assertDoesNotExist()

        composeRule.onNodeWithText(str(R.string.location_set_prompt)).performClick()

        assertThat(locationOpens).isEqualTo(1)
    }

    @Test
    fun `a failed resolve offers a retry that re-reads the location`() {
        state.value = QiblaUiState(
            isLoading = false,
            error = UiError(message = R.string.qibla_failed, kind = NimazErrorKind.LOCATION),
        )
        render()

        composeRule.onNodeWithText(str(R.string.try_again)).performClick()
        composeRule.onNodeWithText(str(R.string.location_set_prompt)).performClick()

        assertThat(events).contains(QiblaEvent.RefreshLocation)
        assertThat(locationOpens).isEqualTo(1)
    }

    /**
     * P5. The sensors were stopped only when the screen left the composition. Pressing Home
     * leaves it composed, so the magnetometer and accelerometer kept running at game rate in
     * the background.
     */
    @Test
    fun `the compass stops when the app goes to the background and resumes on return`() {
        state.value = pointing()
        render()
        events.clear()

        composeRule.runOnIdle { lifecycleOwner.registry.currentState = Lifecycle.State.CREATED }
        composeRule.waitForIdle()
        assertThat(events).containsExactly(QiblaEvent.StopCompass)

        events.clear()
        composeRule.runOnIdle { lifecycleOwner.registry.currentState = Lifecycle.State.RESUMED }
        composeRule.waitForIdle()
        assertThat(events).containsExactly(QiblaEvent.StartCompass)
    }

    @Test
    fun `an error beside a working bearing does not replace the compass`() {
        state.value = pointing().copy(
            error = UiError(message = R.string.qibla_failed, kind = NimazErrorKind.LOCATION),
        )
        render()

        // A compass already pointing somewhere is more use than a message about a refresh that
        // failed; the error arm is gated on `qiblaInfo == null` for exactly this.
        composeRule.onNodeWithText(str(R.string.qibla_no_location_body)).assertDoesNotExist()
        composeRule.onNodeWithText("Dublin, Ireland").assertIsDisplayed()
    }

    @Test
    fun `the calibrate action opens the sheet and dismissing it is reported`() {
        composeRule.mainClock.autoAdvance = false
        state.value = pointing(accuracy = CompassAccuracy.LOW)
        render()

        composeRule.onNodeWithContentDescription(str(R.string.calibrate_compass)).performClick()
        assertThat(events).contains(QiblaEvent.ShowCalibrationDialog)

        // The sheet is rendered from state, not from a local `remember`, so the dismissal has to
        // travel back or it can never be re-opened.
        state.value = state.value.copy(showCalibrationDialog = true)
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.onNodeWithText(str(R.string.got_it)).performClick()

        assertThat(events).contains(QiblaEvent.DismissCalibrationDialog)
    }

    @Test
    fun `with the camera already granted, the toggle goes straight to AR`() {
        grantCamera()
        state.value = pointing()
        render()

        composeRule.onNodeWithContentDescription(str(R.string.point_with_camera)).performClick()

        assertThat(events).contains(QiblaEvent.SetArMode(true))
    }

    @Test
    fun `without the camera, the toggle asks for it rather than entering AR`() {
        state.value = pointing()
        render()

        composeRule.onNodeWithContentDescription(str(R.string.point_with_camera)).performClick()
        composeRule.waitForIdle()

        val requested = shadowOf(activity!!).lastRequestedPermission
        assertThat(requested.requestedPermissions.toList())
            .contains(Manifest.permission.CAMERA)
        // AR is not entered on the strength of the request — only on the grant.
        assertThat(events).doesNotContain(QiblaEvent.SetArMode(true))
    }

    @Test
    fun `denying the camera explains why AR did not open`() {
        state.value = pointing()
        render()

        composeRule.onNodeWithContentDescription(str(R.string.point_with_camera)).performClick()
        composeRule.waitForIdle()

        val requested = shadowOf(activity!!).lastRequestedPermission
        activity!!.onRequestPermissionsResult(
            requested.requestCode,
            arrayOf(Manifest.permission.CAMERA),
            intArrayOf(android.content.pm.PackageManager.PERMISSION_DENIED),
        )
        composeRule.waitForIdle()

        // A denial that says nothing reads as a broken button.
        composeRule.onNodeWithText(str(R.string.camera_permission_title)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.not_now)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(str(R.string.camera_permission_title)).assertDoesNotExist()
    }

    @Test
    fun `granting the camera from the prompt enters AR`() {
        state.value = pointing()
        render()

        composeRule.onNodeWithContentDescription(str(R.string.point_with_camera)).performClick()
        composeRule.waitForIdle()

        val requested = shadowOf(activity!!).lastRequestedPermission
        grantCamera()
        activity!!.onRequestPermissionsResult(
            requested.requestCode,
            arrayOf(Manifest.permission.CAMERA),
            intArrayOf(android.content.pm.PackageManager.PERMISSION_GRANTED),
        )
        composeRule.waitForIdle()

        assertThat(events).contains(QiblaEvent.SetArMode(true))
    }

    @Test
    fun `AR mode is refused while the permission is not held, whatever state says`() {
        state.value = pointing().copy(isArMode = true)
        render()

        // `isArMode && cameraPermissionGranted`: a state flag alone must not put the camera
        // surface on screen — the top bar still offers to *enter* AR, not to leave it.
        composeRule.onNodeWithContentDescription(str(R.string.point_with_camera))
            .assertIsDisplayed()
    }

    @Test
    fun `in AR mode the toggle offers the way back to the compass`() {
        grantCamera()
        state.value = pointing().copy(isArMode = true)
        render()

        // The camera surface comes through the seam, so this class never touches CameraX.
        composeRule.onNodeWithTag(FAKE_PREVIEW).assertExists()

        composeRule.onNodeWithContentDescription(str(R.string.back_to_compass)).performClick()

        assertThat(events).contains(QiblaEvent.SetArMode(false))
    }
}

private const val FAKE_PREVIEW = "fake_camera_preview"
