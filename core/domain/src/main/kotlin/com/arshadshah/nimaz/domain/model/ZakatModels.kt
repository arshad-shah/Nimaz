package com.arshadshah.nimaz.domain.model

data class ZakatCalculation(
    val id: Long = 0,
    /** No default: the caller stamps it from an injected `Clock` — see [ZakatCalculator.calculate]. */
    val calculatedAt: Long,
    val totalAssets: Double,
    val totalLiabilities: Double,
    val netWorth: Double,
    val nisabType: NisabType,
    val nisabValue: Double,
    val isAboveNisab: Boolean,
    val zakatableAmount: Double = netWorth,
    val zakatDue: Double,
    val goldValue: Double = 0.0,
    val silverValue: Double = 0.0,
    val currency: String = "USD",
    val note: String? = null
)

/** A persisted zakat calculation record, including payment status. */
data class ZakatHistoryEntry(
    val id: Long = 0,
    val calculatedAt: Long,
    val totalAssets: Double,
    val totalLiabilities: Double,
    val netWorth: Double,
    val zakatDue: Double,
    val nisabType: NisabType,
    val nisabValue: Double,
    val isPaid: Boolean = false,
    val paidAt: Long? = null,
    val notes: String? = null,
    /**
     * The ISO 4217 code this was calculated in (C3), or `""` for a record saved before the
     * currency was stored — read back in the user's current zakat currency, the best guess.
     */
    val currency: String = "",
)

data class ZakatAssets(
    val cashOnHand: Double = 0.0,
    val bankBalance: Double = 0.0,
    val goldGrams: Double = 0.0,
    val silverGrams: Double = 0.0,
    val investments: Double = 0.0,
    val businessInventory: Double = 0.0,
    val receivables: Double = 0.0,
    val rentalIncome: Double = 0.0,
    val otherAssets: Double = 0.0
) {
    val total: Double
        get() = cashOnHand + bankBalance + investments + businessInventory +
                receivables + rentalIncome + otherAssets
    // Note: goldGrams and silverGrams need to be converted to value separately
}

data class ZakatLiabilities(
    val debts: Double = 0.0,
    val loans: Double = 0.0,
    val billsDue: Double = 0.0,
    val otherLiabilities: Double = 0.0
) {
    val total: Double
        get() = debts + loans + billsDue + otherLiabilities
}

enum class NisabType {
    GOLD,
    SILVER;

    fun displayName(): String {
        return when (this) {
            GOLD -> "Gold (87.48g)"
            SILVER -> "Silver (612.36g)"
        }
    }

    fun weightInGrams(): Double {
        return when (this) {
            GOLD -> 87.48    // 7.5 tola
            SILVER -> 612.36 // 52.5 tola
        }
    }

    companion object {
        /**
         * The basis a user who has never chosen one calculates against.
         *
         * Gold, not silver, because it is the majority position and the more conservative
         * of the two — the silver nisab is roughly an order of magnitude lower, so
         * defaulting to it would tell people zakat is owed when the ruling they follow may
         * say it is not.
         */
        val DEFAULT: NisabType = GOLD

        /**
         * Maps a persisted enum name back to a basis, falling back to [DEFAULT].
         *
         * The preference is stored as a raw name (the same shape as `quran_mushaf_script`),
         * and names arrive from DataStore *and* from synced payloads written by other
         * builds — a value this build does not know must land on a sane basis rather than
         * throw in the middle of someone's zakat.
         */
        fun fromName(name: String?): NisabType =
            entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

enum class MetalType {
    GOLD,
    SILVER
}

data class ZakatHistory(
    val calculations: List<ZakatCalculation>,
    val totalZakatPaid: Double,
    val lastCalculationDate: Long?
)

/**
 * The one zakat calculation.
 *
 * It used to be two: this object, and an inline copy inside `ZakatViewModel`. Only the
 * ViewModel's ran — and this one was wrong, because it took `assets.total`, which by design
 * excludes gold and silver (the grams have to be priced first). A caller would have got a
 * figure that ignored the user's precious metals entirely. A wrong calculator that nothing
 * calls is still a trap: it type-checks, it reads as canonical, and it sits in the domain
 * layer where the next person will reach for it.
 *
 * Metal prices are per gram and in the same currency as every other amount.
 */
object ZakatCalculator {
    const val ZAKAT_RATE = 0.025 // 2.5%
    const val GOLD_NISAB_GRAMS = 87.48
    const val SILVER_NISAB_GRAMS = 612.36

    /**
     * The threshold the chosen basis prices out to, in the same currency as the prices.
     *
     * Exposed separately from [calculate] because the zakat **settings** screen shows the
     * threshold a basis and price combination produces before any assets have been entered —
     * and a second copy of `87.48 × goldPrice` living on a UI state class is exactly how the
     * screen and the calculator would come to disagree about what nisab is.
     */
    fun nisabValue(
        nisabType: NisabType,
        goldPricePerGram: Double,
        silverPricePerGram: Double,
    ): Double = when (nisabType) {
        NisabType.GOLD -> GOLD_NISAB_GRAMS * goldPricePerGram
        NisabType.SILVER -> SILVER_NISAB_GRAMS * silverPricePerGram
    }

    fun calculate(
        assets: ZakatAssets,
        liabilities: ZakatLiabilities,
        nisabType: NisabType,
        goldPricePerGram: Double,
        silverPricePerGram: Double,
        currency: String,
        /** When the calculation was made. A parameter, so the calculator stays a pure function. */
        calculatedAt: Long,
    ): ZakatCalculation {
        val goldValue = assets.goldGrams * goldPricePerGram
        val silverValue = assets.silverGrams * silverPricePerGram

        // `assets.total` is the cash-like holdings only; the metals are priced here.
        val totalAssets = assets.total + goldValue + silverValue
        val totalLiabilities = liabilities.total

        // Not clamped at zero: someone who owes more than they own should see that, not a
        // break-even 0. It cannot make them liable — a negative net worth is below any
        // positive threshold.
        val netWorth = totalAssets - totalLiabilities

        val nisabValue = nisabValue(nisabType, goldPricePerGram, silverPricePerGram)

        // A threshold priced at zero has not been *met*, it has failed to be established —
        // and `netWorth >= 0.0` would otherwise make every user liable, including one who
        // owns nothing.
        val isAboveNisab = nisabValue > 0.0 && netWorth >= nisabValue
        val zakatDue = if (isAboveNisab) netWorth * ZAKAT_RATE else 0.0

        return ZakatCalculation(
            calculatedAt = calculatedAt,
            totalAssets = totalAssets,
            totalLiabilities = totalLiabilities,
            netWorth = netWorth,
            nisabType = nisabType,
            nisabValue = nisabValue,
            isAboveNisab = isAboveNisab,
            zakatableAmount = netWorth,
            zakatDue = zakatDue,
            goldValue = goldValue,
            silverValue = silverValue,
            currency = currency,
            note = null
        )
    }
}
