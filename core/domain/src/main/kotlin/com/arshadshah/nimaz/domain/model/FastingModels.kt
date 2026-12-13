package com.arshadshah.nimaz.domain.model

data class FastRecord(
    val id: Long,
    val date: Long,
    val hijriDate: String?,
    val hijriMonth: Int?,
    val hijriYear: Int?,
    val fastType: FastType,
    val status: FastStatus,
    val exemptionReason: ExemptionReason?,
    val suhoorTime: Long?,
    val iftarTime: Long?,
    val note: String?,
    val createdAt: Long,
    val updatedAt: Long
)

data class MakeupFast(
    val id: Long,
    val originalDate: Long,
    val originalHijriDate: String?,
    val reason: String,
    val status: MakeupFastStatus,
    val completedDate: Long?,
    val fidyaAmount: Double?,
    val note: String?,
    val createdAt: Long,
    val updatedAt: Long
)

/**
 * What [MakeupFast.reason] holds for a make-up fast the tracker created: a **key**, resolved to
 * a localized label at the leaf.
 *
 * The column used to receive `ExemptionReason.displayName()` or the literal
 * `"Missed Ramadan fast"` — English text in every user's database, whatever their locale.
 * [MakeupFast.reason] is non-null and the user can also edit it into free text, so a row may hold
 * one of these keys, one of the legacy English strings (which [parse] still recognises), or
 * the user's own words (which [parse] returns null for, and are shown as written).
 */
sealed interface MakeupFastReason {
    /** The day was logged as not fasted. */
    data object MissedRamadan : MakeupFastReason

    /** The day was exempt for [reason]. */
    data class Exempt(val reason: ExemptionReason) : MakeupFastReason

    companion object {
        const val MISSED_RAMADAN_KEY = "missed_ramadan"

        /** The legacy English text rows created before the key existed still carry. */
        private const val LEGACY_MISSED_RAMADAN = "Missed Ramadan fast"

        /** The stored key for a make-up fast created for a day exempt for [exemption], or missed. */
        fun keyFor(exemption: ExemptionReason?): String =
            exemption?.name?.lowercase() ?: MISSED_RAMADAN_KEY

        /**
         * The reason a stored value names, or null when it is the user's own text. Both the
         * keys [keyFor] writes and the legacy English labels parse, so rows written before the
         * key existed are still shown in the reader's language.
         */
        fun parse(stored: String): MakeupFastReason? {
            val value = stored.trim()
            if (value.equals(MISSED_RAMADAN_KEY, ignoreCase = true) ||
                value.equals(LEGACY_MISSED_RAMADAN, ignoreCase = true)
            ) {
                return MissedRamadan
            }
            return ExemptionReason.fromString(value)?.let(::Exempt)
        }
    }
}

enum class FastType {
    RAMADAN,
    VOLUNTARY,
    MAKEUP,
    EXPIATION,
    VOW;

    companion object {
        /** Lenient: anything unrecognised reads as [VOLUNTARY]. See [fromStringOrNull]. */
        fun fromString(value: String): FastType = fromStringOrNull(value) ?: VOLUNTARY

        /**
         * Null for a value this build does not know. The sync importer needs the difference
         * (#803): a fast type from a newer peer's build would otherwise be written verbatim, read
         * back here as voluntary, and missed by `FastingDao`'s statistics, which compare the
         * stored spelling exactly.
         */
        fun fromStringOrNull(value: String): FastType? = when (value.lowercase()) {
            "ramadan" -> RAMADAN
            "voluntary", "nafl" -> VOLUNTARY
            "makeup", "qada" -> MAKEUP
            "expiation", "kaffarah" -> EXPIATION
            "vow", "nadhr" -> VOW
            else -> null
        }
    }

    fun displayName(): String {
        return when (this) {
            RAMADAN -> "Ramadan"
            VOLUNTARY -> "Voluntary"
            MAKEUP -> "Makeup (Qada)"
            EXPIATION -> "Expiation (Kaffarah)"
            VOW -> "Vow (Nadhr)"
        }
    }
}

enum class FastStatus {
    FASTED,
    NOT_FASTED,
    EXEMPTED,
    MAKEUP_DUE;

    companion object {
        /** Lenient: anything unrecognised reads as [NOT_FASTED]. See [fromStringOrNull]. */
        fun fromString(value: String): FastStatus = fromStringOrNull(value) ?: NOT_FASTED

        /** Null for a value this build does not know, for input from another device (#803). */
        fun fromStringOrNull(value: String): FastStatus? = when (value.lowercase()) {
            "fasted" -> FASTED
            "not_fasted", "notfasted" -> NOT_FASTED
            "exempted" -> EXEMPTED
            "makeup_due", "makeupdue" -> MAKEUP_DUE
            else -> null
        }
    }
}

enum class ExemptionReason {
    TRAVEL,
    ILLNESS,
    MENSTRUATION,
    PREGNANCY,
    BREASTFEEDING,
    ELDERLY,
    OTHER;

    companion object {
        fun fromString(value: String?): ExemptionReason? {
            return when (value?.lowercase()) {
                "travel" -> TRAVEL
                "illness", "sick" -> ILLNESS
                "menstruation", "period" -> MENSTRUATION
                "pregnancy" -> PREGNANCY
                "breastfeeding" -> BREASTFEEDING
                "elderly", "old_age" -> ELDERLY
                "other" -> OTHER
                else -> null
            }
        }
    }

    fun displayName(): String {
        return when (this) {
            TRAVEL -> "Travel"
            ILLNESS -> "Illness"
            MENSTRUATION -> "Menstruation"
            PREGNANCY -> "Pregnancy"
            BREASTFEEDING -> "Breastfeeding"
            ELDERLY -> "Elderly"
            OTHER -> "Other"
        }
    }
}

enum class MakeupFastStatus {
    PENDING,
    COMPLETED,
    FIDYA_PAID;

    companion object {
        fun fromString(value: String): MakeupFastStatus {
            return when (value.lowercase()) {
                "pending" -> PENDING
                "completed" -> COMPLETED
                "fidya_paid", "fidyapaid" -> FIDYA_PAID
                else -> PENDING
            }
        }
    }
}

data class FastingStats(
    val totalFasted: Int,
    val ramadanFasted: Int,
    val voluntaryFasted: Int,
    val pendingMakeupCount: Int,
    val totalFidyaPaid: Double,
    val currentStreak: Int,
    val startDate: Long,
    val endDate: Long
)
