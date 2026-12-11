package com.arshadshah.nimaz.storeshots

import android.app.Application
import com.arshadshah.nimaz.domain.calendar.HijriDateCalculator
import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.presentation.screens.home.HomeScreen
import com.arshadshah.nimaz.presentation.viewmodel.home.AnnouncementUiState
import com.arshadshah.nimaz.presentation.viewmodel.home.HomeUiState
import com.arshadshah.nimaz.presentation.viewmodel.home.HomeViewModel
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Store screenshot: Home, with the living sky and today's prayer card. See `StoreShots`. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34], qualifiers = StoreShots.QUALIFIERS)
class HomeStoreShots(private val locale: String) {

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun locales() = StoreShots.locales()
    }

    @get:Rule(order = 0) val localeRule = StoreShots.localeRule(locale)
    @get:Rule(order = 1) val rule = createComponentComposeRule()

    @Test
    fun home() {
        val prayers = StoreShots.prayerDisplays()
        val byType = prayers.associateBy { it.type }
        fun fraction(type: PrayerType): Float {
            val t = java.time.Instant.ofEpochMilli(byType.getValue(type).timeAt.toEpochMilliseconds())
                .atZone(StoreShots.ZONE).toLocalTime()
            return (t.hour * 60 + t.minute) / 1440f
        }
        val state = HomeUiState(
            isLoading = false,
            hijriDate = HijriDateCalculator.toHijri(StoreShots.DATE).formatted(),
            locationName = "Dublin",
            latitude = StoreShots.LATITUDE,
            longitude = StoreShots.LONGITUDE,
            prayerTimes = prayers,
            tomorrowFajrAt = StoreShots.prayerTimes(StoreShots.DATE.plusDays(1)).first { it.type == PrayerType.FAJR }.time,
            sunriseFraction = fraction(PrayerType.SUNRISE),
            sunsetFraction = fraction(PrayerType.MAGHRIB),
            // Tonight's night prayer, with localized copy from resources exactly as the ViewModel
            // builds it. Witr rather than, say, a Sunnah fast: compact Home subtitles every worship
            // row "Witr and Tahajjud tonight", which only reads true under a night-prayer name.
            worshipCard = run {
                val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<Application>()
                val type = com.arshadshah.nimaz.domain.model.WorshipReminderType.WITR
                val content = com.arshadshah.nimaz.core.util.WorshipReminderContent
                com.arshadshah.nimaz.presentation.components.organisms.WorshipCardUi(
                    type = type,
                    name = content.name(context, type),
                    arabic = content.arabic(context, type),
                    body = content.body(context, type),
                    eventAt = StoreShots.instant(StoreShots.DATE, 23, 30),
                )
            },
        )
        val viewModel: HomeViewModel = mockk(relaxed = true) {
            every { this@mockk.state } returns MutableStateFlow(state)
            every { announcement } returns MutableStateFlow(AnnouncementUiState())
        }
        StoreShots.content(rule) {
            HomeScreen(
                onNavigateToAlKahf = {}, onNavigateToHadith = {}, onNavigateToDua = {},
                onNavigateToTasbih = {}, onNavigateToCalendar = {}, onNavigateToFasting = {},
                onNavigateToZakat = {}, onNavigateToPrayerTracker = {}, onNavigateToSettings = {},
                onNavigateToPrayerSettings = {}, viewModel = viewModel,
            )
        }
        StoreShots.capture(rule, locale, "home")
    }
}
