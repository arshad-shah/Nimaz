package com.arshadshah.nimaz.presentation.foundation.tokens

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode

/**
 * Presentation-layer visual helpers for [PrayerType]. Used by every component
 * that renders a prayer accent (cards, dots, top-bar). Keep behaviour here so
 * the colours/icons/Arabic names stay consistent across the app.
 */

@Composable
fun getPrayerColor(prayerType: PrayerType?): Color {
    return when (prayerType) {
        PrayerType.FAJR -> NimazColors.PrayerColors.Fajr      // Indigo
        PrayerType.SUNRISE -> NimazColors.PrayerColors.Sunrise    // Amber
        PrayerType.DHUHR -> NimazColors.PrayerColors.Dhuhr       // Yellow
        PrayerType.ASR -> NimazColors.PrayerColors.Asr          // Orange
        PrayerType.MAGHRIB -> NimazColors.PrayerColors.Maghrib    // Red
        PrayerType.ISHA -> NimazColors.PrayerColors.Isha        // Violet
        else -> MaterialTheme.colorScheme.primary
    }
}

fun getPrayerIcon(prayerType: PrayerType?): ImageVector {
    return when (prayerType) {
        PrayerType.FAJR -> _root_ide_package_.com.arshadshah.nimaz.presentation.components.atoms.PrayerIconFajr
        PrayerType.SUNRISE -> _root_ide_package_.com.arshadshah.nimaz.presentation.components.atoms.PrayerIconSunrise
        PrayerType.DHUHR -> _root_ide_package_.com.arshadshah.nimaz.presentation.components.atoms.PrayerIconDhuhr
        PrayerType.ASR -> _root_ide_package_.com.arshadshah.nimaz.presentation.components.atoms.PrayerIconAsr
        PrayerType.MAGHRIB -> _root_ide_package_.com.arshadshah.nimaz.presentation.components.atoms.PrayerIconMaghrib
        PrayerType.ISHA -> _root_ide_package_.com.arshadshah.nimaz.presentation.components.atoms.PrayerIconIsha
        else -> _root_ide_package_.com.arshadshah.nimaz.presentation.components.atoms.PrayerIconDhuhr
    }
}

fun getArabicPrayerName(prayerType: PrayerType?): String {
    return when (prayerType) {
        PrayerType.FAJR -> "الفجر"
        PrayerType.SUNRISE -> "الشروق"
        PrayerType.DHUHR -> "الظهر"
        PrayerType.ASR -> "العصر"
        PrayerType.MAGHRIB -> "المغرب"
        PrayerType.ISHA -> "العشاء"
        else -> ""
    }
}

/**
 * The string resource naming [prayerType] in the app's language.
 *
 * **This, never [PrayerType.displayName], is what goes on screen.** `displayName` is the domain's
 * English label (the domain layer has no resources); printing it put "Sunrise" on German Home and
 * "Fajr" on Turkish Prayer Times, where Turkish says "Sabah". Widgets and notifications have their
 * own lookups (`prayerShortNameRes`, `NotificationContentHelper.prayerLabel`).
 */
@StringRes
fun prayerNameRes(prayerType: PrayerType): Int = when (prayerType) {
    PrayerType.FAJR -> R.string.prayer_fajr
    PrayerType.SUNRISE -> R.string.prayer_sunrise
    PrayerType.DHUHR -> R.string.prayer_dhuhr
    PrayerType.ASR -> R.string.prayer_asr
    PrayerType.MAGHRIB -> R.string.prayer_maghrib
    PrayerType.ISHA -> R.string.prayer_isha
}

/** [prayerType]'s name in the app's language. See [prayerNameRes]. */
@Composable
fun localizedPrayerName(prayerType: PrayerType): String = stringResource(prayerNameRes(prayerType))


// ==================== PREVIEWS ====================

/**
 * Renders the colour swatch + icon + Arabic name produced by the helpers for
 * every [PrayerType], so the per-prayer accent/icon/name mapping is visible.
 */
@Composable
private fun PrayerVisualsShowcase() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PrayerType.entries.forEach { prayer ->
            val color = getPrayerColor(prayer)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(color)
                )
                _root_ide_package_.com.arshadshah.nimaz.presentation.components.atoms.NimazIcon(
                    imageVector = getPrayerIcon(prayer),
                    contentDescription = localizedPrayerName(prayer),
                    iconSize = 28.dp,
                    tint = color
                )
                Text(
                    text = localizedPrayerName(prayer),
                    style = MaterialTheme.typography.bodyLarge
                )
                // Arabic must not be drawn in a body style: Outfit and Plus Jakarta carry no
                // Arabic-script glyphs, so a plain Text falls back to whatever face the
                // device happens to have. Every other site renders these names via ArabicText;
                // this showcase was the one that didn't, so it misrepresented the mapping it
                // exists to document.
                _root_ide_package_.com.arshadshah.nimaz.presentation.components.atoms.ArabicText(
                    text = getArabicPrayerName(prayer),
                    size = com.arshadshah.nimaz.presentation.components.atoms.ArabicTextSize.SMALL,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Preview(showBackground = true, name = "Prayer Visuals — Light")
@Composable
private fun PrayerVisualsLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) {
        PrayerVisualsShowcase()
    }
}

@Preview(
    showBackground = true, name = "Prayer Visuals — Dark",
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
@Composable
private fun PrayerVisualsDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) {
        PrayerVisualsShowcase()
    }
}
