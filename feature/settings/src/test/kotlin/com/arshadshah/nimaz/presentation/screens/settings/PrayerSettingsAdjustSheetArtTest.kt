package com.arshadshah.nimaz.presentation.screens.settings

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.core.common.formatClockTime
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.presentation.components.molecules.NimazPrayerDayStripDefaults
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import com.arshadshah.nimaz.presentation.viewmodel.settings.PrayerPreviewUiState
import com.arshadshah.nimaz.testing.FakeSettingsScreenViewModel
import com.arshadshah.nimaz.testing.settingsRow
import com.google.common.truth.Truth.assertThat
import java.time.LocalDateTime
import kotlin.math.abs
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Adjust by minutes sheet, drawn for real.
 *
 * Both claims here are colours, which no semantics assertion can see: that the group of steppers
 * reads as a card on the sheet (a BASE group is `surface`, the sheet's own colour, and vanished
 * into it), and that a time the latest change moved is the same gold the preview strip marks it
 * with, not the teal accent the rest of the sheet uses.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class PrayerSettingsAdjustSheetArtTest {

    @Suppress("DEPRECATION")
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun string(id: Int) = ApplicationProvider.getApplicationContext<android.content.Context>().getString(id)
    private fun at(h: Int, m: Int) = LocalDateTime.of(2026, 11, 30, h, m)

    private var gold = 0
    private var teal = 0
    private var raised = 0
    private var sheet = 0

    /** Opens the sheet with Asr just moved, and draws the sheet's own window. */
    private fun drawSheet(): Bitmap {
        val viewModel = FakeSettingsScreenViewModel()
        viewModel.prayerPreview.value = PrayerPreviewUiState(
            times = mapOf(
                PrayerType.FAJR to at(6, 13), PrayerType.SUNRISE to at(8, 19), PrayerType.DHUHR to at(12, 19),
                PrayerType.ASR to at(14, 29), PrayerType.MAGHRIB to at(16, 17), PrayerType.ISHA to at(18, 16),
            ),
            changed = setOf(PrayerType.ASR),
            moves = mapOf(PrayerType.ASR to 31),
        )
        composeRule.setContent {
            NimazTheme(themeMode = ThemeMode.DARK) {
                gold = NimazPrayerDayStripDefaults.changedTextColor().toArgb()
                teal = MaterialTheme.colorScheme.primary.toArgb()
                raised = MaterialTheme.colorScheme.surfaceContainer.toArgb()
                sheet = MaterialTheme.colorScheme.surface.toArgb()
                PrayerSettingsScreen(onNavigateBack = {}, viewModel = viewModel.mock)
            }
        }
        composeRule.settingsRow(string(R.string.prayer_settings_adjust_title)).performClick()
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(2_000)
        composeRule.waitForIdle()

        val global = Class.forName("android.view.WindowManagerGlobal")
        val instance = global.getMethod("getInstance").invoke(null)
        val views = global.getDeclaredField("mViews").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        val sheetRoot = (views.get(instance) as List<View>).last()
        return Bitmap.createBitmap(sheetRoot.width, sheetRoot.height, Bitmap.Config.ARGB_8888)
            .also { sheetRoot.draw(Canvas(it)) }
    }

    private fun near(a: Int, b: Int): Boolean =
        abs(android.graphics.Color.red(a) - android.graphics.Color.red(b)) +
            abs(android.graphics.Color.green(a) - android.graphics.Color.green(b)) +
            abs(android.graphics.Color.blue(a) - android.graphics.Color.blue(b)) < 60

    @Test
    fun `a time the last change moved is the strip's gold, not the teal accent`() {
        val bitmap = drawSheet()
        val bounds = composeRule.onNodeWithText(formatClockTime(14, 29, use24Hour = false), useUnmergedTree = true)
            .fetchSemanticsNode().boundsInWindow

        val pixels = (bounds.left.toInt() until bounds.right.toInt()).flatMap { x ->
            (bounds.top.toInt() until bounds.bottom.toInt()).map { y -> bitmap.getPixel(x, y) }
        }
        assertThat(pixels.count { near(it, gold) }).isGreaterThan(10)
        assertThat(pixels.count { near(it, teal) }).isEqualTo(0)
    }

    @Test
    fun `the group of steppers reads as a card on the sheet`() {
        val bitmap = drawSheet()
        // The last match is the sheet's row; the first is the preview strip's label behind it.
        val fajr = composeRule.onAllNodesWithText(string(R.string.prayer_fajr), useUnmergedTree = true)
            .onLast().fetchSemanticsNode().boundsInWindow
        // Just left of the row's text, inside the row's padding: the group card's own fill.
        val density = composeRule.density.density
        val pixel = bitmap.getPixel((fajr.left - 6 * density).toInt(), fajr.center.y.toInt())

        assertThat(raised).isNotEqualTo(sheet)
        assertThat(pixel).isEqualTo(raised)
    }
}
