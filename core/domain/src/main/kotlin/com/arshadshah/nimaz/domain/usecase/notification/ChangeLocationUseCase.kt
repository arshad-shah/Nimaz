package com.arshadshah.nimaz.domain.usecase.notification

import com.arshadshah.nimaz.domain.repository.settings.LocationSettings
import javax.inject.Inject

/**
 * Stores a new location **and re-arms today's prayer alarms for it**, as one step.
 *
 * Every alarm is computed from the stored coordinates, but the three places that change them —
 * the location screen (search and GPS), onboarding, and the settings location list — only wrote
 * the preference. The alarms already armed kept the old city's times until the midnight chain ran
 * (move from London to Istanbul and the Fajr alert still came at London's Fajr), and a new
 * install, which sets its first location in onboarding, had no alarms at all until the app was
 * opened again (S2).
 *
 * A use case rather than a reschedule call at each site, so a fourth place that sets a location
 * cannot forget the second half: there is no way to store a location through this that does not
 * re-arm.
 */
class ChangeLocationUseCase @Inject constructor(
    private val locationSettings: LocationSettings,
    private val rescheduleNotifications: RescheduleNotificationsUseCase,
) {

    suspend operator fun invoke(latitude: Double, longitude: Double, name: String) {
        locationSettings.updateLocation(latitude = latitude, longitude = longitude, name = name)
        // After the write, so the use case reads the new coordinates back from the store.
        rescheduleNotifications()
    }
}
