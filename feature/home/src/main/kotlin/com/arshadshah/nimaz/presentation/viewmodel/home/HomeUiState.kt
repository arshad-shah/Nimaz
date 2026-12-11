package com.arshadshah.nimaz.presentation.viewmodel.home

import com.arshadshah.nimaz.domain.model.Announcement
import com.arshadshah.nimaz.domain.model.HomeEventCard
import com.arshadshah.nimaz.presentation.components.organisms.WorshipCardUi
import com.arshadshah.nimaz.presentation.model.DailyDua
import com.arshadshah.nimaz.presentation.model.PrayerTimeDisplay
import com.arshadshah.nimaz.presentation.viewmodel.UiError
import kotlin.time.Instant

data class HomeUiState(
    val hijriDate: String = "",
    val prayerTimes: List<PrayerTimeDisplay> = emptyList(),
    // Tomorrow's Fajr, so the UI can wrap the "next prayer" countdown past Isha without the
    // ViewModel having to know what time it is. Which prayer is next — and the countdown to it —
    // is derived at the leaf from [prayerTimes] + this, via `withClockState`.
    val tomorrowFajrAt: Instant? = null,
    // Blank until a location arrives: the header and top bar each show their own localised
    // label for an unknown place.
    val locationName: String = "",
    val fastingToday: Boolean = false,
    val dailyHadith: String? = null,
    val dailyHadithReference: String? = null,
    val dailyHadithId: String? = null,
    val dailyHadithGrade: String? = null,
    // Today's sunrise/sunset as fractions of the day — anchor the living sky's sun arc to the
    // real sun. These vary with the day's prayer times, not with "now".
    val sunriseFraction: Float = 0.27f,
    val sunsetFraction: Float = 0.80f,
    val dailyDua: DailyDua? = null,
    val isFriday: Boolean = false,
    // Today's Dhuhr when it is Friday, else null. "Has it passed" and the countdown to it are
    // derived at the leaf.
    val jumuahAt: Instant? = null,
    val isLoading: Boolean = true,
    /**
     * Set when the day's prayer times could not be calculated — the one loader the dashboard is
     * arranged around. Every other card is built by an independent loader whose failure leaves
     * only that card absent.
     */
    val error: UiError? = null,
    // Permission states
    val hasNotificationPermission: Boolean = true,
    val hasLocationPermission: Boolean = true,
    val isBatteryOptimized: Boolean = false,
    // Local calendar occasions merged with any pushed CELEBRATION announcement. Compact Home
    // renders them as `HomeOccasionsSection`; tablet appends them to its events carousel. Both go
    // through `occasionEventCards`.
    val celebrationCards: List<HomeEventCard> = emptyList(),
    // The single nearest upcoming *enabled* extended worship reminder. Null when nothing is
    // enabled/near.
    val worshipCard: WorshipCardUi? = null,
    /**
     * The FCM engagement banner's announcement; null when nothing is active (nothing received,
     * dismissed, expired or outside the version window). Never a CELEBRATION — those are cards.
     */
    val announcement: Announcement? = null,
    /**
     * True only when [announcement] carries a CTA label AND its route resolves (allowlisted key
     * or https URL) — otherwise the banner renders without a button.
     */
    val showAnnouncementCta: Boolean = false,
)
