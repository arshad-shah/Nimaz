package com.arshadshah.nimaz.presentation.screens.qibla

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.molecules.NimazConfirmDialog
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorAction
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorDefaults
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorState
import com.arshadshah.nimaz.presentation.components.molecules.qibla.QiblaCalibrationSheet
import com.arshadshah.nimaz.presentation.components.organisms.qibla.ArQiblaView
import com.arshadshah.nimaz.presentation.components.organisms.qibla.CameraXPreview
import com.arshadshah.nimaz.presentation.components.organisms.qibla.CompassQiblaView
import com.arshadshah.nimaz.presentation.components.molecules.qibla.QiblaTopBar
import com.arshadshah.nimaz.presentation.viewmodel.prayer.QiblaEvent
import com.arshadshah.nimaz.presentation.viewmodel.prayer.QiblaUiState
import com.arshadshah.nimaz.presentation.viewmodel.prayer.QiblaViewModel
import com.arshadshah.nimaz.presentation.viewmodel.UiError
import com.arshadshah.nimaz.domain.model.CompassAccuracy

/**
 * Qibla screen — screen-level logic only. It owns the compass lifecycle, the
 * azimuth animation, the camera-permission flow and the Compass/AR mode switch.
 * All UI is delegated to the shared [QiblaTopBar], [CompassQiblaView] and
 * [ArQiblaView] components.
 */
@Composable
fun QiblaScreen(
    onNavigateBack: () -> Unit,
    onOpenLocation: () -> Unit,
    viewModel: QiblaViewModel = hiltViewModel(),
    cameraPreview: @Composable (Modifier) -> Unit = { CameraXPreview(it) },
) {
    // The compass publishes ~50 readings a second. The root reads only the slices that change
    // rarely — through `derivedStateOf`, so a reading that moves just the needle does not
    // recompose the top bar, the error arm and the scaffold (P12). The needle's own state is
    // read inside the compass content below.
    val qiblaState = viewModel.qiblaState.collectAsStateWithLifecycle()
    val chrome by remember(qiblaState) {
        derivedStateOf { QiblaChrome.of(qiblaState.value) }
    }
    val context = LocalContext.current

    // The sensors follow the screen's *visibility*, not just its composition (P5). Pressing
    // Home leaves this composable composed, and stopping only in `onDispose` kept the
    // magnetometer and accelerometer running at game rate in the background.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.onEvent(QiblaEvent.StartCompass)
                Lifecycle.Event.ON_STOP -> viewModel.onEvent(QiblaEvent.StopCompass)
                else -> Unit
            }
        }
        // Adding the observer replays ON_START if the screen is already visible.
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                viewModel.onEvent(QiblaEvent.StopCompass)
            }
        }
    }

    // Camera permission state
    var cameraPermissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var showCameraRationale by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraPermissionGranted = granted
        if (granted) {
            viewModel.onEvent(QiblaEvent.SetArMode(true))
        } else {
            showCameraRationale = true
        }
    }

    fun requestArMode() {
        if (cameraPermissionGranted) {
            viewModel.onEvent(QiblaEvent.SetArMode(true))
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    if (chrome.showCalibrationDialog) {
        QiblaCalibrationSheet(
            accuracy = chrome.accuracy,
            onDismiss = { viewModel.onEvent(QiblaEvent.DismissCalibrationDialog) }
        )
    }

    if (showCameraRationale) {
        NimazConfirmDialog(
            title = stringResource(R.string.camera_permission_title),
            message = stringResource(R.string.camera_permission_message),
            confirmText = stringResource(R.string.grant_permission),
            cancelText = stringResource(R.string.not_now),
            titleIcon = Icons.Default.CameraAlt,
            onConfirm = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
            onDismiss = { showCameraRationale = false },
        )
    }

    val isArMode = chrome.isArMode && cameraPermissionGranted

    NimazScreenScaffold(
        topBar = {
            QiblaTopBar(
                isArMode = isArMode,
                onCameraToggle = {
                    if (isArMode) viewModel.onEvent(QiblaEvent.SetArMode(false))
                    else requestArMode()
                },
                onCalibrate = { viewModel.onEvent(QiblaEvent.ShowCalibrationDialog) },
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
                .background(
                    if (isArMode) Color.Black
                    else MaterialTheme.colorScheme.background
                )
        ) {
            // Only when there is no direction to draw: a compass already pointing somewhere
            // is more use than a message about a refresh that failed.
            val error = chrome.error
            if (error != null && !chrome.hasQiblaInfo) {
                val noLocation = error.message == R.string.qibla_no_location
                val setLocation = NimazErrorAction(
                    label = stringResource(R.string.location_set_prompt),
                    onClick = onOpenLocation,
                )
                NimazErrorState(
                    title = stringResource(error.message),
                    message = stringResource(R.string.qibla_no_location_body),
                    kind = error.kind,
                    details = error.details,
                    // Both buttons used to be wired to nothing (P4): the retry was an empty
                    // branch and "Set location" set a flag no composable read. With no location
                    // there is nothing to retry, so the Location screen is the only action; a
                    // resolve that *failed* can be retried, with the Location screen beside it.
                    primaryAction = if (noLocation) setLocation else NimazErrorDefaults.retry(
                        onRetry = { viewModel.onEvent(QiblaEvent.RefreshLocation) },
                        label = stringResource(R.string.try_again),
                    ),
                    secondaryAction = if (noLocation) null else setLocation,
                    modifier = Modifier.padding(20.dp),
                )
                return@Box
            }

            Crossfade(
                targetState = isArMode,
                animationSpec = tween(400),
                label = "qibla_mode_crossfade"
            ) { arMode ->
                // The needle's state, read here so that only the compass follows each reading.
                val state by qiblaState
                val animatedAzimuth by animateFloatAsState(
                    targetValue = state.animatedAzimuth,
                    animationSpec = tween(150),
                    label = "compass_rotation"
                )
                if (arMode) {
                    ArQiblaView(
                        azimuth = state.compassData.azimuth,
                        animatedAzimuth = animatedAzimuth,
                        qiblaInfo = state.qiblaInfo,
                        isFacingQibla = state.isFacingQibla,
                        rotationToQibla = state.rotationToQibla,
                        isCompassReady = state.isCompassReady,
                        compassAccuracy = state.compassData.accuracy,
                        locationName = chrome.locationName,
                        cameraPreview = cameraPreview,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    CompassQiblaView(
                        qiblaBearing = (state.qiblaInfo?.direction?.bearing
                            ?: state.qiblaDirection?.bearing ?: 0.0).toFloat(),
                        animatedAzimuth = animatedAzimuth,
                        isFacingQibla = state.isFacingQibla,
                        rotationToQibla = state.rotationToQibla,
                        isCompassReady = state.isCompassReady,
                        accuracy = state.compassData.accuracy,
                        locationName = chrome.locationName,
                        hasQiblaInfo = state.qiblaInfo != null,
                        onCalibrate = { viewModel.onEvent(QiblaEvent.ShowCalibrationDialog) }
                    )
                }
            }
        }
    }
}

/** What the screen's frame reads from the state: everything except the per-reading needle. */
private data class QiblaChrome(
    val locationName: String?,
    val accuracy: CompassAccuracy,
    val isArMode: Boolean,
    val error: UiError?,
    val hasQiblaInfo: Boolean,
    val showCalibrationDialog: Boolean,
) {
    companion object {
        fun of(state: QiblaUiState) = QiblaChrome(
            locationName = state.qiblaInfo?.locationName,
            accuracy = state.compassData.accuracy,
            isArMode = state.isArMode,
            error = state.error,
            hasQiblaInfo = state.qiblaInfo != null,
            showCalibrationDialog = state.showCalibrationDialog,
        )
    }
}
