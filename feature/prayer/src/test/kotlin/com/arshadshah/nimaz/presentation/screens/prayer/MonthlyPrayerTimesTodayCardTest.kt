package com.arshadshah.nimaz.presentation.screens.prayer

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.arshadshah.nimaz.domain.model.DayPrayerTimes
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import com.arshadshah.nimaz.presentation.viewmodel.prayer.MonthlyPrayerTimesUiState
import com.arshadshah.nimaz.presentation.viewmodel.prayer.MonthlyPrayerTimesViewModel
import com.google.common.truth.Truth.assertWithMessage
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * The "today" day card is an ordinary card; only its header says it is today.
 *
 * The owner, on 3.0.160 in the light theme: the whole expanded today card was tinted
 * (a primary-container gradient behind the header *and* the six prayer tiles) — "adding highlight
 * to the full card is useless as only one can be opened". Today is now marked by its header (the
 * filled date tile, plus "Today ·" in the title); the card body and the tiles sit on the same
 * surface as any other day's.
 *
 * Pixels, not semantics: a card's container colour is not in the semantics tree, so the screen is
 * drawn for real (`GraphicsMode.NATIVE`, the real `NimazTheme`) and read back off a bitmap, the
 * way `OnboardingIllustrationTest` does it.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h1600dp-mdpi")
class MonthlyPrayerTimesTodayCardTest {

    @Suppress("DEPRECATION")
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val today = LocalDate.now()
    // Another day of the same month, so both rows are in one list.
    private val other = if (today.dayOfMonth < today.lengthOfMonth()) today.plusDays(1) else today.minusDays(1)

    private val state = MutableStateFlow(MonthlyPrayerTimesUiState())
    private val viewModel: MonthlyPrayerTimesViewModel = mockk(relaxed = true) {
        every { this@mockk.state } returns this@MonthlyPrayerTimesTodayCardTest.state
    }

    private fun at(date: LocalDate, hour: Int, minute: Int): kotlin.time.Instant =
        kotlin.time.Instant.fromEpochMilliseconds(
            date.atTime(hour, minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        )

    private fun day(date: LocalDate) = DayPrayerTimes(
        date = date,
        fajr = at(date, 5, 45), sunrise = at(date, 7, 12), dhuhr = at(date, 12, 30),
        asr = at(date, 15, 15), maghrib = at(date, 17, 48), isha = at(date, 19, 18),
    )

    private fun show(themeMode: ThemeMode, expanded: LocalDate?) {
        state.value = MonthlyPrayerTimesUiState(
            currentMonth = YearMonth.from(today),
            dayPrayerTimes = listOf(today, other).sorted().map(::day),
            expandedDay = expanded,
            locationName = "Dublin, Ireland",
            isLoading = false,
        )
        composeRule.setContent {
            NimazTheme(themeMode = themeMode, dynamicColor = false) {
                MonthlyPrayerTimesScreen(onNavigateBack = {}, viewModel = viewModel)
            }
        }
        composeRule.waitForIdle()
    }

    /** Opens [day] (or none), letting the expand animation finish. */
    private fun expand(day: LocalDate?) {
        state.value = state.value.copy(expandedDay = day)
        composeRule.mainClock.advanceTimeBy(2_000)
        composeRule.waitForIdle()
    }

    private fun draw(): Bitmap {
        val root = composeRule.activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
        return Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
            .also { root.draw(Canvas(it)) }
    }

    /** The clickable day card whose (merged) text contains [text]. */
    private fun cardBounds(text: String): Rect =
        composeRule.onAllNodes(hasClickAction() and hasText(text, substring = true))
            .fetchSemanticsNodes().single().boundsInRoot

    private val dp get() = composeRule.activity.resources.displayMetrics.density

    /** Just inside the card's top edge, mid-width: container, never content. */
    private fun Bitmap.headerFill(card: Rect) =
        getPixel(card.center.x.toInt(), (card.top + 3 * dp).toInt())

    /** Just inside the card's bottom edge, mid-width: below the tiles of an expanded day. */
    private fun Bitmap.bodyFill(card: Rect) =
        getPixel(card.center.x.toInt(), (card.bottom - 4 * dp).toInt())

    private fun hex(c: Int) = "#%08X".format(c)

    private fun titleOf(date: LocalDate) = "${date.dayOfMonth} ${
        date.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())
    }"

    private fun assertTodayLooksLikeAnyOtherDay(themeMode: ThemeMode) {
        // Collapsed: both cards, one render.
        show(themeMode, expanded = null)
        var bmp = draw()
        val todayCard = cardBounds(titleOf(today))
        val otherCard = cardBounds(titleOf(other))
        assertWithMessage("$themeMode collapsed: today's card fill vs another day's")
            .that(hex(bmp.headerFill(todayCard))).isEqualTo(hex(bmp.headerFill(otherCard)))

        // Expanded: today's body, then another day's body, in the same place on the card.
        expand(today)
        bmp = draw()
        val todayBody = bmp.bodyFill(cardBounds(titleOf(today)))
        expand(other)
        bmp = draw()
        val otherBody = bmp.bodyFill(cardBounds(titleOf(other)))
        assertWithMessage("$themeMode expanded: today's card body vs another day's")
            .that(hex(todayBody)).isEqualTo(hex(otherBody))
    }

    @Test
    fun `in the light theme today's card is an ordinary card`() =
        assertTodayLooksLikeAnyOtherDay(ThemeMode.LIGHT)

    @Test
    fun `in the dark theme today's card is an ordinary card`() =
        assertTodayLooksLikeAnyOtherDay(ThemeMode.DARK)

    @Test
    fun `the header still marks today - the date tile is filled, another day's is not`() {
        show(ThemeMode.LIGHT, expanded = null)
        val bmp = draw()
        // The 52dp date tile starts 12dp in and 8dp down; its middle column, just under its top
        // edge, is tile fill and never text.
        fun tile(card: Rect) =
            bmp.getPixel((card.left + 38 * dp).toInt(), (card.top + 11 * dp).toInt())
        val todayTile = tile(cardBounds(titleOf(today)))
        val otherTile = tile(cardBounds(titleOf(other)))
        assertWithMessage("today's date tile vs another day's")
            .that(hex(todayTile)).isNotEqualTo(hex(otherTile))
        composeRule.onAllNodes(hasText("Today", substring = true)).fetchSemanticsNodes().let {
            assertWithMessage("'Today' in the header").that(it).isNotEmpty()
        }
    }
}
