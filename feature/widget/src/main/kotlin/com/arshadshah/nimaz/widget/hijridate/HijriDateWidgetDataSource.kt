package com.arshadshah.nimaz.widget.hijridate

import com.arshadshah.nimaz.domain.time.TodayProvider
import com.arshadshah.nimaz.domain.calendar.HijriDateCalculator
import com.arshadshah.nimaz.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.first
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject

/**
 * Computes what the Hijri-date widget shows.
 *
 * Split out of [HijriDateWorker] so it can be tested — `doWork()` returns early when no widget is
 * placed, which is always true on a test device, so none of this ran under `WidgetWorkersTest`
 * (#474).
 *
 * `hijriDayOffset` is a moon-sighting correction to the *Hijri* date only. It used to be added to
 * the Gregorian date rendered beside it too, so a user who set +1 saw tomorrow's weekday and date
 * — a date their phone knows exactly. The Gregorian half is now always today (#715, née #509).
 */
class HijriDateWidgetDataSource @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val todayProvider: TodayProvider,
) {

    suspend fun load(): HijriDateData {
        val offset = settingsRepository.hijriDayOffset.first()
        val today = todayProvider.today()
        val hijriDate = HijriDateCalculator.today(offset, today)

        return HijriDateData(
            hijriDay = hijriDate.day,
            hijriMonth = hijriDate.monthName,
            hijriYear = hijriDate.year,
            gregorianDayOfWeek = today.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()),
            gregorianDate = "${today.dayOfMonth} ${
                today.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
            }",
        )
    }
}
