package com.arshadshah.nimaz.presentation.theme

import androidx.compose.ui.graphics.toArgb

/**
 * The colours the exported PDFs draw with, as `android.graphics` ARGB ints.
 *
 * A PDF is drawn on an `android.graphics.Canvas`, which cannot read the Compose theme — but it
 * can read [NimazPalette]. The prayer-times exporter (`:feature:prayer`) and the tafseer exporter
 * (`:feature:quran`) each used to carry a private copy of these values as hex literals; this is
 * the one copy, built from the palette, so a brand colour changed there reaches the PDFs too.
 *
 * It lives here rather than in either feature's `core/util` because both exporters read it, and
 * a feature module cannot see another's. PDFs are always printed light, so there is no dark
 * variant.
 */
object PdfPalette {
    val Teal: Int = NimazPalette.Teal500.toArgb()
    val TealDark: Int = NimazPalette.Teal700.toArgb()
    val Gold: Int = NimazPalette.Gold500.toArgb()
    val GoldDark: Int = NimazPalette.GoldDark.toArgb()

    /** Text on a gold pill. */
    val InkOnGold: Int = NimazPalette.BrownDeep.toArgb()
    val Ink: Int = NimazPalette.Stone900.toArgb()
    val Muted: Int = NimazPalette.Stone500.toArgb()
    val Faint: Int = NimazPalette.Stone400.toArgb()
    val RowAlt: Int = NimazPalette.Stone50.toArgb()
    val Line: Int = NimazPalette.Stone200.toArgb()

    /** The last-ten-nights wash. */
    val Night: Int = NimazPalette.Violet500.toArgb()
    val Indigo: Int = NimazPalette.Indigo500.toArgb()

    /** Per-prayer column accents — the same hues as [NimazColors.PrayerColors]. */
    val Fajr: Int = NimazColors.PrayerColors.Fajr.toArgb()
    val Dhuhr: Int = NimazColors.PrayerColors.Dhuhr.toArgb()
    val Asr: Int = NimazColors.PrayerColors.Asr.toArgb()
    val Maghrib: Int = NimazColors.PrayerColors.Maghrib.toArgb()
    val Isha: Int = NimazColors.PrayerColors.Isha.toArgb()
}
