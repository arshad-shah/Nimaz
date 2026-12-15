package com.arshadshah.nimaz.data.sync

import kotlinx.serialization.Serializable

@Serializable
data class SyncPayload(
    val exportedAt: Long = System.currentTimeMillis(),
    val appVersion: Int = 0,
    // Quran
    val bookmarks: List<SyncBookmark> = emptyList(),
    val favorites: List<SyncFavorite> = emptyList(),
    val readingProgress: SyncReadingProgress? = null,
    /** The Qur'an reading log (user schema v3). Empty from a peer on an older version. */
    val quranReadAyahs: List<SyncQuranReadAyah> = emptyList(),
    val quranReadingDays: List<SyncQuranReadingDay> = emptyList(),
    // Prayer & Fasting
    val prayerRecords: List<SyncPrayerRecord> = emptyList(),
    val fastRecords: List<SyncFastRecord> = emptyList(),
    val makeupFasts: List<SyncMakeupFast> = emptyList(),
    // Tasbih
    val tasbihPresets: List<SyncTasbihPreset> = emptyList(),
    val tasbihSessions: List<SyncTasbihSession> = emptyList(),
    // Khatam
    val khatams: List<SyncKhatam> = emptyList(),
    val khatamAyahs: List<SyncKhatamAyah> = emptyList(),
    val khatamDailyLogs: List<SyncKhatamDailyLog> = emptyList(),
    // Tafseer
    val tafseerHighlights: List<SyncTafseerHighlight> = emptyList(),
    val tafseerNotes: List<SyncTafseerNote> = emptyList(),
    // Zakat
    val zakatHistory: List<SyncZakatHistory> = emptyList(),
    // Names & Prophets favorites
    val asmaUlHusnaBookmarks: List<SyncNameBookmark> = emptyList(),
    val asmaUnNabiBookmarks: List<SyncNameBookmark> = emptyList(),
    val prophetBookmarks: List<SyncNameBookmark> = emptyList(),
    // Hadith & Dua bookmarks
    val hadithBookmarks: List<SyncHadithBookmark> = emptyList(),
    val duaBookmarks: List<SyncDuaBookmark> = emptyList(),
    val duaProgress: List<SyncDuaProgress> = emptyList(),
    // Qaida learning progress
    val qaidaLessonProgress: List<SyncQaidaLessonProgress> = emptyList(),
    val qaidaCellProgress: List<SyncQaidaCellProgress> = emptyList(),
    // Saved (favorite) locations — never the device's current-location flag
    val favoriteLocations: List<SyncLocation> = emptyList(),
    // Preferences
    val preferences: Map<String, String> = emptyMap()
)

// --- Names & Prophets (favorite toggles) ---

/** A favorited name (Asma ul Husna / Asma un Nabi) or prophet. */
@Serializable
data class SyncNameBookmark(
    val id: Long,
    val refId: Int,
    val isFavorite: Boolean,
    val createdAt: Long
)

// --- Hadith & Dua bookmarks ---

@Serializable
data class SyncHadithBookmark(
    val id: Long,
    val hadithId: Int,
    val bookId: Int,
    val hadithNumber: Int,
    val note: String?,
    val color: String?,
    val createdAt: Long,
    val updatedAt: Long
)

@Serializable
data class SyncDuaBookmark(
    val id: Long,
    val duaId: Int,
    val categoryId: Int,
    val note: String?,
    val isFavorite: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

@Serializable
data class SyncDuaProgress(
    val id: Long,
    val duaId: Int,
    val date: Long,
    val completedCount: Int,
    val targetCount: Int,
    val isCompleted: Boolean,
    /** The first count of that dua on that day. Never moves after the row is created. */
    val createdAt: Long,
    /**
     * The last count (#697). The merge is gated on this: [createdAt] never moves, so a dua
     * counted again after the first sync never re-synced. Defaulted so a payload from a build
     * that did not send it still decodes, treating the row as last touched when it was created.
     */
    val updatedAt: Long = createdAt,
)

// --- Qaida (Arabic letter learning progress) ---

@Serializable
data class SyncQaidaLessonProgress(
    val lessonId: Int,
    val status: String,
    val stars: Int,
    val lastCellId: Int?,
    val completedCells: Int,
    val totalCells: Int,
    val updatedAt: Long
)

@Serializable
data class SyncQaidaCellProgress(
    val lessonId: Int,
    val cellId: Int,
    val heardCount: Int,
    val isCompleted: Boolean,
    val lastPracticedAt: Long
)

// --- Saved locations (favorites only) ---

/**
 * A user-saved favorite location with its per-location calculation settings.
 * The device's "current location" flag is intentionally NOT carried — imported
 * locations are always added as non-current favorites so a sync never changes
 * the receiving device's active location or prayer times.
 */
@Serializable
data class SyncLocation(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val timezone: String,
    val country: String?,
    val city: String?,
    val calculationMethod: String?,
    val asrCalculation: String?,
    val highLatitudeRule: String?,
    val fajrAngle: Double?,
    val ishaAngle: Double?,
    val createdAt: Long,
    val updatedAt: Long
)

/**
 * A single human-countable category within a [SyncPayload].
 *
 * - [key] is a stable identifier the UI maps to a localized label.
 * - [count] is the number of records (or 1/0 for singletons).
 * - [isFlag] marks present/absent categories (reading progress, preferences)
 *   that should be shown as "included" rather than with a number.
 */
data class SyncCategory(
    val key: String,
    val count: Int,
    val isFlag: Boolean = false,
)

/**
 * Single source of truth for everything a [SyncPayload] carries.
 *
 * The sync settings screen and the transfer summary are BOTH derived from this
 * list, so whenever a new data field is added to [SyncPayload] it must be added
 * here too — and then it automatically shows up in the UI. `SyncPayloadCoverageTest`
 * uses reflection to fail the build if a payload data field is ever forgotten
 * here, which keeps the sync screen from silently lagging behind new features.
 */
fun SyncPayload.categories(): List<SyncCategory> = listOf(
    SyncCategory("bookmarks", bookmarks.size),
    SyncCategory("favorites", favorites.size),
    SyncCategory("readingProgress", if (readingProgress != null) 1 else 0, isFlag = true),
    SyncCategory("quranReadAyahs", quranReadAyahs.size),
    SyncCategory("quranReadingDays", quranReadingDays.size),
    SyncCategory("prayerRecords", prayerRecords.size),
    SyncCategory("fastRecords", fastRecords.size),
    SyncCategory("makeupFasts", makeupFasts.size),
    SyncCategory("tasbihPresets", tasbihPresets.size),
    SyncCategory("tasbihSessions", tasbihSessions.size),
    SyncCategory("khatams", khatams.size),
    SyncCategory("khatamAyahs", khatamAyahs.size),
    SyncCategory("khatamDailyLogs", khatamDailyLogs.size),
    SyncCategory("tafseerHighlights", tafseerHighlights.size),
    SyncCategory("tafseerNotes", tafseerNotes.size),
    SyncCategory("zakatHistory", zakatHistory.size),
    SyncCategory("asmaUlHusnaBookmarks", asmaUlHusnaBookmarks.size),
    SyncCategory("asmaUnNabiBookmarks", asmaUnNabiBookmarks.size),
    SyncCategory("prophetBookmarks", prophetBookmarks.size),
    SyncCategory("hadithBookmarks", hadithBookmarks.size),
    SyncCategory("duaBookmarks", duaBookmarks.size),
    SyncCategory("duaProgress", duaProgress.size),
    SyncCategory("qaidaLessonProgress", qaidaLessonProgress.size),
    SyncCategory("qaidaCellProgress", qaidaCellProgress.size),
    SyncCategory("favoriteLocations", favoriteLocations.size),
    SyncCategory("preferences", preferences.size, isFlag = true),
)

// --- Quran ---

@Serializable
data class SyncBookmark(
    val id: Long,
    val ayahId: Int,
    val surahNumber: Int,
    val ayahNumber: Int,
    val note: String?,
    val color: String?,
    val createdAt: Long,
    val updatedAt: Long
)

@Serializable
data class SyncFavorite(
    val ayahId: Int,
    val surahNumber: Int,
    val ayahNumber: Int,
    val createdAt: Long,
    val updatedAt: Long
)

@Serializable
data class SyncReadingProgress(
    val lastReadSurah: Int,
    val lastReadAyah: Int,
    val lastReadPage: Int,
    val lastReadJuz: Int,
    val totalAyahsRead: Int,
    val currentKhatmaCount: Int,
    val updatedAt: Long
)

// --- Prayer & Fasting ---

@Serializable
data class SyncPrayerRecord(
    val id: Long,
    val date: Long,
    val prayerName: String,
    val status: String,
    val prayedAt: Long?,
    val scheduledTime: Long,
    val isJamaah: Boolean,
    val isQadaFor: Long?,
    val note: String?,
    val createdAt: Long,
    val updatedAt: Long
)

@Serializable
data class SyncFastRecord(
    val id: Long,
    val date: Long,
    val hijriDate: String?,
    val hijriMonth: Int?,
    val hijriYear: Int?,
    val fastType: String,
    val status: String,
    val exemptionReason: String?,
    val suhoorTime: Long?,
    val iftarTime: Long?,
    val note: String?,
    val createdAt: Long,
    val updatedAt: Long
)

@Serializable
data class SyncMakeupFast(
    val id: Long,
    val originalDate: Long,
    val originalHijriDate: String?,
    val reason: String,
    val status: String,
    val completedDate: Long?,
    val fidyaAmount: Double?,
    val note: String?,
    val createdAt: Long,
    val updatedAt: Long
)

// --- Tasbih ---

@Serializable
data class SyncTasbihPreset(
    val id: Long,
    val name: String,
    val arabic: String,
    val transliteration: String,
    val translation: String,
    val targetCount: Int,
    val isCustom: Int,
    val displayOrder: Int,
    val updatedAt: Long
)

@Serializable
data class SyncTasbihSession(
    val id: Long,
    val presetId: Long?,
    val presetName: String?,
    val date: Long,
    val currentCount: Int,
    val targetCount: Int,
    val totalLaps: Int,
    val isCompleted: Boolean,
    val duration: Long?,
    val startedAt: Long,
    val completedAt: Long?,
    val note: String?,
    val updatedAt: Long
)

// --- Khatam ---

@Serializable
data class SyncKhatam(
    val id: Long,
    val name: String,
    val notes: String?,
    val status: String,
    val isActive: Boolean,
    val dailyTarget: Int,
    val deadline: Long?,
    val reminderEnabled: Boolean,
    val reminderTime: String?,
    val totalAyahsRead: Int,
    val createdAt: Long,
    val startedAt: Long?,
    val completedAt: Long?,
    val updatedAt: Long
)

/** One verse read on one day — `quran_read_ayahs`. */
@Serializable
data class SyncQuranReadAyah(
    val date: Long,
    val ayahId: Int,
    val surah: Int,
    val page: Int,
    val readAt: Long,
    val updatedAt: Long
)

/** Seconds read on one day — `quran_reading_days`. */
@Serializable
data class SyncQuranReadingDay(
    val date: Long,
    val seconds: Long,
    val updatedAt: Long
)

@Serializable
data class SyncKhatamAyah(
    val khatamId: Long,
    val ayahId: Int,
    val readAt: Long,
    val updatedAt: Long
)

@Serializable
data class SyncKhatamDailyLog(
    val khatamId: Long,
    val date: Long,
    val ayahsRead: Int,
    val updatedAt: Long
)

// --- Tafseer ---

@Serializable
data class SyncTafseerHighlight(
    val id: Long,
    val ayahId: Int,
    val tafseerId: String,
    val startOffset: Int,
    val endOffset: Int,
    val color: String,
    val note: String?,
    val createdAt: Long,
    val updatedAt: Long
)

@Serializable
data class SyncTafseerNote(
    val id: Long,
    val ayahId: Int,
    val tafseerId: String,
    val text: String,
    val createdAt: Long,
    val updatedAt: Long
)

// --- Zakat ---

@Serializable
data class SyncZakatHistory(
    val id: Long,
    val calculatedAt: Long,
    val totalAssets: Double,
    val totalLiabilities: Double,
    val netWorth: Double,
    val zakatDue: Double,
    val nisabType: String,
    val nisabValue: Double,
    val isPaid: Boolean,
    val paidAt: Long?,
    val notes: String?,
    val updatedAt: Long,
    /** ISO 4217 code (C3). Defaulted so a payload from an older build still decodes. */
    val currency: String = "",
)
