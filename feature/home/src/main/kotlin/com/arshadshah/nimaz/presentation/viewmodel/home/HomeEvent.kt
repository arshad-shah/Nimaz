package com.arshadshah.nimaz.presentation.viewmodel.home

import com.arshadshah.nimaz.domain.model.PrayerStatus
import com.arshadshah.nimaz.domain.model.PrayerType

sealed interface HomeEvent {
    data object RefreshPrayerTimes : HomeEvent
    data object RefreshPermissions : HomeEvent

    /**
     * The hour, as the screen's ticker sees it. The dua of the moment is re-picked when it has
     * changed since the last pick — its category follows the time of day.
     */
    data class RefreshDailyDua(val hourOfDay: Int) : HomeEvent
    data class TogglePrayerStatus(val prayerType: PrayerType) : HomeEvent
    data class SetPrayerStatus(val prayerType: PrayerType, val status: PrayerStatus) : HomeEvent
    /** Dismiss the banner's announcement — never a celebration, which the banner filters out. */
    data object DismissAnnouncement : HomeEvent

    /** Dismiss the pushed celebration card carrying [announcementId], permanently. */
    data class DismissCelebration(val announcementId: String) : HomeEvent
    data object AnnouncementCtaClicked : HomeEvent
}
