package com.arshadshah.nimaz.widget.prayertimes

import com.arshadshah.nimaz.core.common.NextPrayerRules
import com.arshadshah.nimaz.core.common.PrayerSlot
import com.arshadshah.nimaz.core.common.nextPrayerIndexAt
import com.arshadshah.nimaz.domain.model.PrayerType
import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
sealed interface PrayerTimesWidgetState {

    /**
     * Whether this state is a reading worth keeping on screen when a refresh fails — see
     * `refreshWidget`. The default state every widget starts on is `Success` with an empty
     * payload, so "is it Success" is not the question; carrying loaded values is.
     */
    val hasData: Boolean get() = false

    @Serializable
    data object Loading : PrayerTimesWidgetState

    @Serializable
    data class Success(val data: PrayerTimesData) : PrayerTimesWidgetState {
        override val hasData: Boolean get() = data.fajrEpochMillis > 0L
    }

    @Serializable
    data class Error(val message: String?) : PrayerTimesWidgetState
}

@Serializable
data class PrayerTimesData(
    val locationName: String = "",
    val hijriDate: String = "",
    val fajrTime: String = "",
    val dhuhrTime: String = "",
    val asrTime: String = "",
    val maghribTime: String = "",
    val ishaTime: String = "",
    // Absolute prayer instants. The "next prayer" highlight and countdown are derived
    // from these live at render time, so they stay correct between refresh-worker runs.
    val fajrEpochMillis: Long = 0L,
    val dhuhrEpochMillis: Long = 0L,
    val asrEpochMillis: Long = 0L,
    val maghribEpochMillis: Long = 0L,
    val ishaEpochMillis: Long = 0L,
)

/** The five prayers this widget shows, in its row order, with the instant each falls at. */
fun PrayerTimesData.prayerInstants(): List<Pair<PrayerType, Long>> = listOf(
    PrayerType.FAJR to fajrEpochMillis,
    PrayerType.DHUHR to dhuhrEpochMillis,
    PrayerType.ASR to asrEpochMillis,
    PrayerType.MAGHRIB to maghribEpochMillis,
    PrayerType.ISHA to ishaEpochMillis,
)

/**
 * Which of [prayerInstants] to highlight as next at [nowMillis], or `-1` for none.
 *
 * Decided at render time from the wall clock — the widget redraws every minute and the worker
 * runs every fifteen — through the app's one "which prayer is next" rule under
 * [NextPrayerRules.PrayerTimesWidget]: Sunrise never counts, and after Isha nothing is
 * highlighted, because this widget is a grid of *today's* times. An unknown (`0L`) instant is
 * never chosen.
 */
fun PrayerTimesData.nextPrayerIndex(nowMillis: Long): Int = nextPrayerIndexAt(
    prayerInstants().map { (type, epochMillis) ->
        PrayerSlot(at = Instant.fromEpochMilliseconds(epochMillis), type = type)
    },
    Instant.fromEpochMilliseconds(nowMillis),
    NextPrayerRules.PrayerTimesWidget,
)
