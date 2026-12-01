package com.arshadshah.nimaz.storeshots

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.inspector.WindowInspector
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import com.arshadshah.nimaz.presentation.components.atoms.ProvideNimazClock
import com.arshadshah.nimaz.presentation.components.atoms.TickResolution
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import org.robolectric.RuntimeEnvironment
import java.awt.image.BufferedImage
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import java.util.TimeZone
import javax.imageio.ImageIO

/**
 * The shared harness for the Play Store screenshot renders.
 *
 * **Not a test source.** This file is compiled into a module's unit tests only when the build runs
 * with `-PstoreShots` (see `configureStoreShots` in build-logic), together with that module's
 * `src/storeShots/kotlin`. `scripts/store_screenshots/build.sh` is the one entry point; it then
 * frames the raw PNGs this writes with `compose.py`.
 *
 * Every render shares one world, so the eight screens read as one moment in one place: Dublin, on
 * [DATE] at [TIME], with the real prayer times for that day and place, in dark theme.
 */
object StoreShots {
    /** A Pixel-class phone: 411×891dp at 420dpi (2.625×) → 1079×2339px. */
    const val QUALIFIERS = "w411dp-h891dp-420dpi"

    val ZONE: ZoneId = ZoneId.of("Europe/Dublin")
    const val LATITUDE = 53.3498
    const val LONGITUDE = -6.2603

    /** Wednesday 23 September 2026 — a day with a long evening, so the sky has colour. */
    val DATE: LocalDate = LocalDate.of(2026, 9, 23)
    val TIME: LocalDateTime = DATE.atTime(15, 47)

    /** The instant the shared clock reports; [content] can move it for one screen. */
    var now: kotlin.time.Instant = at(TIME)
        private set

    fun at(time: LocalDateTime): kotlin.time.Instant =
        kotlin.time.Instant.fromEpochMilliseconds(time.atZone(ZONE).toInstant().toEpochMilli())

    fun instant(date: LocalDate, hour: Int, minute: Int): kotlin.time.Instant =
        kotlin.time.Instant.fromEpochMilliseconds(date.atTime(hour, minute).atZone(ZONE).toInstant().toEpochMilli())

    /** The real prayer times for Dublin on [date] — Muslim World League, as a new install has them. */
    fun prayerTimes(date: LocalDate = DATE): List<com.arshadshah.nimaz.domain.model.PrayerTime> =
        com.arshadshah.nimaz.domain.prayer.PrayerTimeCalculator().getPrayerTimes(
            latitude = LATITUDE,
            longitude = LONGITUDE,
            date = date,
            highLatitudeRule = com.arshadshah.nimaz.domain.model.HighLatitudeRule.TWILIGHT_ANGLE,
        )

    /** [prayerTimes] as the rows Home and Prayer Times draw, with the day's earlier prayers ticked off. */
    fun prayerDisplays(
        date: LocalDate = DATE,
        prayed: Set<com.arshadshah.nimaz.domain.model.PrayerType> = setOf(
            com.arshadshah.nimaz.domain.model.PrayerType.FAJR,
            com.arshadshah.nimaz.domain.model.PrayerType.DHUHR,
        ),
    ): List<com.arshadshah.nimaz.presentation.model.PrayerTimeDisplay> = prayerTimes(date).map {
        com.arshadshah.nimaz.presentation.model.PrayerTimeDisplay(
            type = it.type,
            name = it.type.displayName,
            timeAt = it.time,
            prayerStatus = if (it.type in prayed) com.arshadshah.nimaz.domain.model.PrayerStatus.PRAYED
            else com.arshadshah.nimaz.domain.model.PrayerStatus.NOT_PRAYED,
        )
    }

    fun outDir(): File = File(System.getProperty("nimaz.storeShots.out").orEmpty().ifBlank { "build/storeShots" })

    /** The locales to render, from `-PstoreShotsLocales` (comma-separated, Android language tags). */
    @JvmStatic
    fun locales(): List<Array<Any>> =
        System.getProperty("nimaz.storeShots.locales").orEmpty().ifBlank { "en" }
            .split(',').map { it.trim() }.filter { it.isNotEmpty() }.map { arrayOf<Any>(it) }

    /**
     * Applies [locale] before the Compose rule launches its activity — so it must be the *outer*
     * rule (`order = 0`). Robolectric reads the qualifiers when the activity is created; changing
     * them afterwards would not reach the screen.
     */
    fun localeRule(locale: String): TestRule = object : TestRule {
        override fun apply(base: Statement, description: Description) = object : Statement() {
            override fun evaluate() {
                val oldLocale = Locale.getDefault()
                val oldZone = TimeZone.getDefault()
                Locale.setDefault(Locale.forLanguageTag(locale))
                TimeZone.setDefault(TimeZone.getTimeZone(ZONE))
                RuntimeEnvironment.setQualifiers("+$locale")
                try {
                    base.evaluate()
                } finally {
                    Locale.setDefault(oldLocale)
                    TimeZone.setDefault(oldZone)
                }
            }
        }
    }

    private var root: View? = null

    /** A stable value, not an inline lambda: a new lambda per recomposition would restart the ticker. */
    private val fixedTime: () -> kotlin.time.Instant = { now }

    /**
     * Sets [body] inside the app theme, on the app background, with the shared clock pinned to
     * [time] (default [TIME]) so every countdown, "next prayer" and sky position is the same in every render.
     */
    fun content(
        rule: ComposeContentTestRule,
        dark: Boolean = true,
        time: LocalDateTime = TIME,
        body: @Composable () -> Unit,
    ) {
        now = at(time)
        rule.setContent {
            root = LocalView.current
            // 24-hour times everywhere but English, as a phone set to those languages shows them
            // (the app's own setting defaults to 12-hour; users in these locales switch it on).
            NimazTheme(
                themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT,
                use24HourFormat = Locale.getDefault().language != "en",
                localeCode = Locale.getDefault().language,
            ) {
                ProvideNimazClock(resolution = TickResolution.SECONDS, timeSource = fixedTime) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { body() }
                }
            }
        }
        rule.waitForIdle()
    }

    /**
     * Draws the window — and any sheet or popup window above it — to
     * `<out>/<locale>/<name>.png`. Overlays are composited the way the system would: dimmed
     * behind if they ask for it, centred if their gravity says so.
     */
    fun capture(rule: ComposeContentTestRule, locale: String, name: String, settleMillis: Long = 2_000) {
        rule.mainClock.advanceTimeBy(settleMillis)
        rule.waitForIdle()
        rule.runOnIdle {
            val view = root!!.rootView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            view.draw(canvas)
            WindowInspector.getGlobalWindowViews().filter { it !== view && it.isShown }.forEach { overlay ->
                val location = IntArray(2)
                overlay.getLocationOnScreen(location)
                val params = overlay.layoutParams as? WindowManager.LayoutParams
                if (params != null && params.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND != 0) {
                    canvas.drawRect(
                        0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat(),
                        Paint().apply { color = android.graphics.Color.BLACK; alpha = (params.dimAmount * 255).toInt() },
                    )
                }
                val x = if (params != null && params.gravity and Gravity.HORIZONTAL_GRAVITY_MASK == Gravity.CENTER_HORIZONTAL)
                    (view.width - overlay.width) / 2f else location[0].toFloat()
                val y = if (params != null && params.gravity and Gravity.VERTICAL_GRAVITY_MASK == Gravity.CENTER_VERTICAL)
                    (view.height - overlay.height) / 2f else location[1].toFloat()
                canvas.save(); canvas.translate(x, y); overlay.draw(canvas); canvas.restore()
            }
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            // A blank canvas means the native graphics mode did not engage; fail loudly rather
            // than hand the composer a black rectangle.
            check(pixels.toSet().size > 50) { "store shot $name/$locale rendered blank" }
            val image = BufferedImage(bitmap.width, bitmap.height, BufferedImage.TYPE_INT_ARGB)
            image.setRGB(0, 0, bitmap.width, bitmap.height, pixels, 0, bitmap.width)
            val dir = File(outDir(), locale).apply { mkdirs() }
            ImageIO.write(image, "png", File(dir, "$name.png"))
            bitmap.recycle()
        }
    }
}
