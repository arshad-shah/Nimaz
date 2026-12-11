package com.arshadshah.nimaz.presentation.viewmodel.onboarding

data class OnboardingUiState(
    val isLoading: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val currentPage: Int = 0,
    val locationPermissionGranted: Boolean = false,
    val notificationPermissionGranted: Boolean = false,
    val batteryOptimizationDisabled: Boolean = false,
    val locationDetected: Boolean = false,
    val locationName: String = "",
    /** A string resource, never raw exception text, so it is shown in the app's language (S16). */
    @androidx.annotation.StringRes val error: Int? = null
)
