package com.arshadshah.nimaz.presentation.viewmodel.tools

import com.arshadshah.nimaz.domain.model.NisabType
import com.arshadshah.nimaz.domain.model.ZakatAssets
import com.arshadshah.nimaz.domain.model.ZakatCalculation
import com.arshadshah.nimaz.domain.model.ZakatCalculator
import com.arshadshah.nimaz.domain.model.ZakatDefaults
import com.arshadshah.nimaz.domain.model.ZakatHistoryEntry
import com.arshadshah.nimaz.domain.model.ZakatLiabilities
import com.arshadshah.nimaz.presentation.viewmodel.UiError

data class ZakatCalculatorUiState(
    val assets: ZakatAssets = ZakatAssets(),
    val liabilities: ZakatLiabilities = ZakatLiabilities(),
    val nisabType: NisabType = NisabType.GOLD,
    val goldPricePerGram: Double = ZakatDefaults.GOLD_PRICE_PER_GRAM,
    val silverPricePerGram: Double = ZakatDefaults.SILVER_PRICE_PER_GRAM,
    val currency: String = ZakatDefaults.CURRENCY,
    /** The currency the metal prices are still in when it is not [currency] (C4); else null. */
    val stalePricesCurrency: String? = null,
    val calculation: ZakatCalculation? = null,
    val isCalculating: Boolean = false,
    /**
     * This exact calculation is already in the history (C14). Save turns into a disabled
     * "Saved" until a figure changes — tapping Save three times used to write three rows.
     */
    val isSaved: Boolean = false,
    /** A save is in flight, so a second tap before it lands is ignored too. */
    val isSaving: Boolean = false,
    /**
     * Whether the line-by-line working is open. Starts open: it is the part of the screen that
     * explains where the figure came from, and the toggle exists to get it out of the way once
     * you have read it — not to make you find it first.
     */
    val showBreakdown: Boolean = true,

    /**
     * A calculation that could not be completed, or a result that could not be saved.
     *
     * Rendered INLINE beside the result, never as a screen: everything the user typed is
     * still on the form and still valid, and taking that away to report a failed sum would
     * lose work they cannot get back with a button.
     */
    val error: UiError? = null,
) {
    /**
     * The threshold the current basis and prices come to, whether or not anything has been
     * typed yet.
     *
     * [calculation] carries the same figure, but only once the form has a value in it — and
     * the screen reports the basis above an empty form too. Derived through [ZakatCalculator]
     * so the row cannot quote a threshold the calculation would not use.
     */
    val nisabValue: Double
        get() = ZakatCalculator.nisabValue(nisabType, goldPricePerGram, silverPricePerGram)
}

data class ZakatHistoryUiState(
    val history: List<ZakatHistoryEntry> = emptyList(),
    val totalZakatPaid: Double = 0.0,
    /** The user's zakat currency: what a record saved before C3, with no currency of its own, is shown in. */
    val currency: String = ZakatDefaults.CURRENCY,
    val isLoading: Boolean = true,
    /** Set when past calculations could not be read. */
    val error: UiError? = null,
) {
    /** The currency [entry] is shown in: its own, or [currency] for a record that has none. */
    fun currencyOf(entry: ZakatHistoryEntry): String = entry.currency.ifEmpty { currency }

    /**
     * What was paid, per currency, the zakat currency first (C3). Amounts in two currencies
     * are never added together: a pound and a euro do not sum to anything.
     */
    val paidByCurrency: List<Pair<String, Double>>
        get() = history.filter { it.isPaid }
            .groupBy { currencyOf(it) }
            .map { (code, entries) -> code to entries.sumOf { it.zakatDue } }
            .sortedBy { (code, _) -> if (code == currency) 0 else 1 }
}
