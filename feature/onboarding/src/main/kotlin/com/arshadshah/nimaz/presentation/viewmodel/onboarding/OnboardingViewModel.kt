package com.arshadshah.nimaz.presentation.viewmodel.onboarding

import kotlinx.coroutines.CancellationException
import androidx.lifecycle.ViewModel
import com.arshadshah.nimaz.core.monitoring.AppAnalytics
import com.arshadshah.nimaz.core.monitoring.CrashReporter
import com.arshadshah.nimaz.core.monitoring.Telemetry
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.core.monitoring.launchSafely
import com.arshadshah.nimaz.domain.repository.DeviceLocationRepository
import com.arshadshah.nimaz.domain.repository.PermissionChecker
import com.arshadshah.nimaz.domain.repository.PowerSettings
import com.arshadshah.nimaz.domain.repository.settings.AppSettings
import com.arshadshah.nimaz.domain.usecase.notification.ChangeLocationUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val deviceLocation: DeviceLocationRepository,
    private val permissions: PermissionChecker,
    private val powerSettings: PowerSettings,
    private val appSettings: AppSettings,
    private val changeLocation: ChangeLocationUseCase,
    private val telemetry: Telemetry,
) : ViewModel() {

    private val _state = MutableStateFlow(OnboardingUiState())
    val state: StateFlow<OnboardingUiState> = _state.asStateFlow()


    init {
        checkOnboardingStatus()
        checkAllPermissions()
    }

    fun onEvent(event: OnboardingEvent) {
        when (event) {
            OnboardingEvent.CheckOnboardingStatus -> checkOnboardingStatus()
            OnboardingEvent.CompleteOnboarding -> completeOnboarding()
            is OnboardingEvent.SetCurrentPage -> {
                _state.update { it.copy(currentPage = event.page) }
                telemetry.onboardingStep(event.page)
            }

            OnboardingEvent.CheckLocationPermission -> checkLocationPermission()
            OnboardingEvent.CheckNotificationPermission -> checkNotificationPermission()
            OnboardingEvent.CheckBatteryOptimization -> checkBatteryOptimization()
            OnboardingEvent.DetectLocation -> detectLocation()
            OnboardingEvent.DismissError -> _state.update { it.copy(error = null) }
            is OnboardingEvent.UpdatePermissionStatus -> {
                _state.update { state ->
                    state.copy(
                        locationPermissionGranted = event.location
                            ?: state.locationPermissionGranted,
                        notificationPermissionGranted = event.notification
                            ?: state.notificationPermissionGranted,
                        batteryOptimizationDisabled = event.battery
                            ?: state.batteryOptimizationDisabled
                    )
                }
                // If location was just granted, try to detect location
                if (event.location == true) {
                    detectLocation()
                }
            }
        }
    }

    private fun checkOnboardingStatus() {
        launchSafely(telemetry, AppAnalytics.Feature.ONBOARDING, "check_onboarding_status") {
            try {
                val completed = appSettings.onboardingCompleted.first()
                _state.update {
                    it.copy(
                        onboardingCompleted = completed,
                        isLoading = false
                    )
                }
            } catch (e: CancellationException) {
                // Cancellation is not a failure: reporting it as one showed an error for a
                // screen that had simply been left, and swallowing it kept a cancelled
                // coroutine running.
                throw e
            } catch (e: Exception) {
                telemetry.failure(AppAnalytics.Feature.ONBOARDING, "check_status", e)
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = R.string.error_onboarding_status
                    )
                }
            }
        }
    }

    private fun completeOnboarding() {
        launchSafely(telemetry, AppAnalytics.Feature.ONBOARDING, "complete_onboarding") {
            try {
                appSettings.setOnboardingCompleted(true)
                val current = _state.value
                telemetry.onboardingCompleted(
                    locationGranted = current.locationPermissionGranted,
                    notificationGranted = current.notificationPermissionGranted,
                    batteryOptimizationDisabled = current.batteryOptimizationDisabled,
                )
                _state.update { it.copy(onboardingCompleted = true) }
            } catch (e: CancellationException) {
                // Cancellation is not a failure: reporting it as one showed an error for a
                // screen that had simply been left, and swallowing it kept a cancelled
                // coroutine running.
                throw e
            } catch (e: Exception) {
                // Both channels are reached by telemetry.failure() below.
                _state.update { it.copy(error = R.string.error_onboarding_complete) }
                // The `type` is the operation, as at every other logError site. Passing
                // `e.javaClass.simpleName` made this one dimension unbounded — a new
                // exception class is a new value — so onboarding failures never grouped
                // with anything and could not be counted. The class still reaches
                // Crashlytics via telemetry.failure(), where cardinality is the point.
                telemetry.failure(AppAnalytics.Feature.ONBOARDING, "complete", e)
            }
        }
    }

    private fun checkAllPermissions() {
        checkLocationPermission()
        checkNotificationPermission()
        checkBatteryOptimization()
    }

    private fun checkLocationPermission() {
        _state.update { it.copy(locationPermissionGranted = permissions.hasLocationPermission()) }
    }

    private fun checkNotificationPermission() {
        _state.update {
            it.copy(notificationPermissionGranted = permissions.hasNotificationPermission())
        }
    }

    /**
     * Whether the app is exempt from battery optimisation.
     *
     * `as?` rather than `as`, matching `AppAnalytics` — which does the same lookup, defensively,
     * two hundred lines away. This runs from `init`, so on any device or emulator without the
     * service the hard cast threw during **ViewModel construction**: an onboarding crash on
     * first launch, with nothing else on screen to fall back to. Absent service reads as "not
     * exempt", which is the safe answer — it shows the user the prompt rather than silently
     * skipping it.
     */
    private fun checkBatteryOptimization() {
        _state.update {
            it.copy(batteryOptimizationDisabled = powerSettings.isIgnoringBatteryOptimizations())
        }
    }

    fun hasLocationPermission(): Boolean = permissions.hasLocationPermission()

    fun hasNotificationPermission(): Boolean = permissions.hasNotificationPermission()


    private fun detectLocation() {
        if (!hasLocationPermission()) {
            _state.update { it.copy(error = R.string.error_location_permission) }
            return
        }

        launchSafely(telemetry, AppAnalytics.Feature.ONBOARDING, "detect_location") {
            try {
                val location = getCurrentLocation()
                if (location != null) {
                    // No `withContext(Dispatchers.IO)` here any more: geocoding moved behind
                    // DeviceLocationRepository, whose implementation already does its own
                    // `withContext(ioDispatcher)`. Wrapping it again pinned the work to a real
                    // dispatcher that no test scheduler can advance — which is half of why this
                    // ViewModel had no tests.
                    val locationName = reverseGeocode(location.first, location.second)

                    // Save the location and arm the first day's alarms for it. A new install
                    // otherwise had no prayer alerts until the app was next opened (S2).
                    changeLocation(
                        latitude = location.first,
                        longitude = location.second,
                        name = locationName
                    )

                    _state.update {
                        it.copy(
                            locationDetected = true,
                            locationName = locationName
                        )
                    }
                } else {
                    _state.update { it.copy(error = R.string.error_location_not_detected) }
                }
            } catch (e: CancellationException) {
                // Cancellation is not a failure: reporting it as one showed an error for a
                // screen that had simply been left, and swallowing it kept a cancelled
                // coroutine running.
                throw e
            } catch (e: Exception) {
                telemetry.failure(AppAnalytics.Feature.ONBOARDING, "detect_location", e)
                _state.update { it.copy(error = R.string.error_location_not_detected) }
            }
        }
    }

    private suspend fun getCurrentLocation(): Pair<Double, Double>? =
        deviceLocation.currentCoordinates()?.let { it.latitude to it.longitude }

    private suspend fun reverseGeocode(latitude: Double, longitude: Double): String =
        // Empty rather than an English "Unknown Location" saved as the city name (S16).
        deviceLocation.reverseGeocode(latitude, longitude) ?: ""
}
