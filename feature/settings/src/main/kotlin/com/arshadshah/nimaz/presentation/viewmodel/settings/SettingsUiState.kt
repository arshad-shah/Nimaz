package com.arshadshah.nimaz.presentation.viewmodel.settings

import java.time.LocalDate
import java.time.LocalDateTime
import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.domain.model.AsrCalculation
import com.arshadshah.nimaz.domain.model.CalculationMethod
import com.arshadshah.nimaz.domain.model.HighLatitudeRule
import com.arshadshah.nimaz.domain.model.Location
import com.arshadshah.nimaz.domain.model.MushafScript
import com.arshadshah.nimaz.domain.model.PrayerAlertStyle
import com.arshadshah.nimaz.presentation.theme.NimazPatternStyle

data class GeneralSettingsUiState(
    val theme: AppTheme = AppTheme.SYSTEM,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val useHijriPrimary: Boolean = false,
    val hijriDayOffset: Int = 0,
    val use24HourFormat: Boolean = false,
    val hapticFeedback: Boolean = true,
    val showIslamicPatterns: Boolean = true,
    val patternStyle: NimazPatternStyle = NimazPatternStyle.CORNER_MEDALLION,
    val animationsEnabled: Boolean = true,
    val showCountdown: Boolean = true,
    val showQuickActions: Boolean = true
)

data class PrayerSettingsUiState(
    val calculationMethod: CalculationMethod = CalculationMethod.MUSLIM_WORLD_LEAGUE,
    val asrMethod: AsrCalculation = AsrCalculation.STANDARD,
    val highLatitudeRule: HighLatitudeRule = HighLatitudeRule.MIDDLE_OF_THE_NIGHT,
    val fajrAdjustment: Int = 0,
    val sunriseAdjustment: Int = 0,
    val dhuhrAdjustment: Int = 0,
    val asrAdjustment: Int = 0,
    val maghribAdjustment: Int = 0,
    val ishaAdjustment: Int = 0
)

/**
 * Today's times under the settings the reader has now, for the prayer settings' live preview.
 *
 * Built from the same use cases reminders and the Prayer Times screen read, so what the preview
 * shows is what the app will do. [changed] names the times the most recent settings change moved,
 * so the screen can mark them, and [moves] says by how many minutes each moved (positive is
 * later); both are empty on first load, and again when [date] — the day [times] are for — turns
 * over at midnight, since a new day's times are a day later without any setting having moved them. [methodFajr], [methodIsha] and [asrTimes] are today's Fajr
 * and Isha under every method and Asr under both rules, for the pickers to show beside each option.
 *
 * [highLatitudeTimes] is Fajr and Isha under each high-latitude rule on [highLatitudeDate], the
 * longest day at the reader's location (21 June in the north, 21 December in the south): the rule
 * only matters in summer, so that is the day that shows what it does.
 *
 * [seasonalLimits] is true when the method keeps Fajr and Isha within its own seasonal limits
 * (the Moon Sighting Committee's) — adhan2 then ignores the high-latitude rule altogether, so every
 * rule gives the same times at any latitude, and that sameness says nothing about the sky here.
 */
data class PrayerPreviewUiState(
    val date: LocalDate? = null,
    val times: Map<PrayerType, LocalDateTime> = emptyMap(),
    val changed: Set<PrayerType> = emptySet(),
    val moves: Map<PrayerType, Int> = emptyMap(),
    val methodFajr: Map<CalculationMethod, LocalDateTime> = emptyMap(),
    val methodIsha: Map<CalculationMethod, LocalDateTime> = emptyMap(),
    val asrTimes: Map<AsrCalculation, LocalDateTime> = emptyMap(),
    val highLatitudeDate: LocalDate? = null,
    val highLatitudeTimes: Map<HighLatitudeRule, Pair<LocalDateTime, LocalDateTime>> = emptyMap(),
    val locationName: String? = null,
    val latitude: Double? = null,
    val isFallbackLocation: Boolean = false,
    val seasonalLimits: Boolean = false,
) {
    /**
     * Whether the high-latitude rule changes anything here. Near the equator the night is dark
     * enough all year and every rule gives the same Fajr and Isha even on the longest day, so the
     * sheet says so rather than listing three identical pairs.
     */
    val highLatitudeMatters: Boolean
        get() = highLatitudeTimes.values.toSet().size > 1

    /**
     * Whether it is true to tell the reader "the sky gets dark enough here, so this rule changes
     * nothing": every rule gives the same times on the longest day *because of where they are*.
     * Not under a method with its own [seasonalLimits] — there the rules agree everywhere, London
     * included, because the method never asks the rule at all.
     */
    val ruleHasNoEffect: Boolean
        get() = !seasonalLimits && highLatitudeDate != null && highLatitudeTimes.isNotEmpty() &&
            times.isNotEmpty() && !highLatitudeMatters
}

data class NotificationSettingsUiState(
    val notificationsEnabled: Boolean = true,
    val fajrNotification: Boolean = true,
    val sunriseNotification: Boolean = false,
    val dhuhrNotification: Boolean = true,
    val asrNotification: Boolean = true,
    val maghribNotification: Boolean = true,
    val ishaNotification: Boolean = true,
    val adhanEnabled: Boolean = false,
    // Per-prayer alert style and reminder, keyed by prayer name ("fajr" … "isha").
    // Sunrise has neither: it is a plain alert with a beep and no pre-reminder.
    val alertStyles: Map<String, PrayerAlertStyle> = emptyMap(),
    val reminderEnabled: Map<String, Boolean> = emptyMap(),
    val reminderOffsets: Map<String, Int> = emptyMap(),
    val vibrationEnabled: Boolean = true,
    val respectDnd: Boolean = true,
    val reminderMinutes: Int = 15,
    val showReminderBefore: Boolean = true,
    val persistentNotification: Boolean = false,
    val fridayReminderEnabled: Boolean = false,
    val fridayReminderMinutes: Int = 60,
    val khatamReminderEnabled: Boolean = false,
    val khatamReminderTime: String = "06:00",
    val selectedAdhanSound: String = "MISHARY",
    // Extended worship reminders, keyed by WorshipReminderType.key.
    val worshipReminders: Map<String, Boolean> = emptyMap(),
    val worshipOffsets: Map<String, Int> = emptyMap(),
    // Per-reminder mode (currently only Witr: "after_isha" | "before_fajr").
    val worshipModes: Map<String, String> = emptyMap(),
)

data class QuranSettingsUiState(
    val selectedTranslatorId: String = "sahih_international",
    val selectedArabicFontId: String = "amiri",
    val showTranslation: Boolean = true,
    val showTransliteration: Boolean = false,
    val arabicFontSize: Float = 28f,
    val translationFontSize: Float = 16f,
    val continuousReading: Boolean = true,
    val keepScreenOn: Boolean = true,
    val selectedReciterId: String? = null,
    val showTajweed: Boolean = false,
    val tajweedUnderline: Boolean = false,
    /** The Mushaf edition/layout for the page reader (default Uthmani/604 vs 16-line IndoPak/548). */
    val mushafScript: MushafScript = MushafScript.DEFAULT,
    /**
     * The selected translation's actual text for the preview card's sample ayah, so the
     * preview shows the chosen translation rather than a fixed English string. Null until
     * the first load; the previous value is kept while a newly picked translation resolves
     * (its first read seeds it), so the card never flashes empty.
     */
    val previewTranslation: String? = null
)

data class DuaSettingsUiState(
    val selectedArabicFontId: String = "amiri",
    val arabicFontSize: Float = 28f,
    val translationFontSize: Float = 16f,
    val showArabic: Boolean = true,
    val showTransliteration: Boolean = true,
    val showTranslation: Boolean = true
)

data class HadithSettingsUiState(
    val selectedArabicFontId: String = "amiri",
    val arabicFontSize: Float = 24f,
    val translationFontSize: Float = 16f,
    val showArabic: Boolean = true,
    val showTranslation: Boolean = true,
    val showGrade: Boolean = true,
    val showChain: Boolean = true
)

data class LocationSettingsUiState(
    val currentLocation: Location? = null,
    val savedLocations: List<Location> = emptyList(),
    val favoriteLocations: List<Location> = emptyList(),
    val isLoading: Boolean = true
)

/**
 * The reciter-preview row on `SelectReciterScreen`.
 *
 * @param reciterId the reciter whose sample this ViewModel last started, or null when none is.
 * @param isPlaying the sample is audible now — false while it is still buffering.
 * @param isDownloading the player is fetching the sample.
 */
data class ReciterPreviewUiState(
    val reciterId: String? = null,
    val isPlaying: Boolean = false,
    val isDownloading: Boolean = false,
)
