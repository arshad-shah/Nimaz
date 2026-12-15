package com.arshadshah.nimaz.core.util

import com.arshadshah.nimaz.data.repository.PrayerRepositoryImpl
import com.arshadshah.nimaz.domain.prayer.PrayerTimeCalculator
import com.arshadshah.nimaz.domain.repository.PrayerRepository
import com.arshadshah.nimaz.domain.repository.SettingsRepository
import com.arshadshah.nimaz.domain.time.FakeTodayProvider
import io.mockk.mockk
import java.time.LocalDate

/**
 * The **real** [PrayerRepositoryImpl] over a test's [settings] mock, with real astronomy.
 *
 * Since #717 the alarm re-arm takes its calculation settings from
 * `PrayerRepository.observeCalculationSettings()` rather than re-reading preferences itself. The
 * reboot and launch tests below exist to prove the user's method, school, high-latitude rule and
 * adjustments reach the alarms; a fake repository would prove only that the fake was wired. This
 * keeps the parse under test the one Home and the widgets use. Only the DAOs are mocked — the
 * settings snapshot never touches them.
 */
internal fun settingsBackedPrayerRepository(settings: SettingsRepository): PrayerRepository =
    PrayerRepositoryImpl(
        prayerDao = mockk(relaxed = true),
        locationDao = mockk(relaxed = true),
        prayerTimeCalculator = PrayerTimeCalculator(),
        settingsRepository = settings,
        todayProvider = FakeTodayProvider(LocalDate.of(2026, 3, 1)),
    )
