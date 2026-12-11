package com.arshadshah.nimaz.domain.model

import com.arshadshah.nimaz.domain.repository.settings.ZakatSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * The currency the gold and silver prices were last typed in, as a pair (gold, silver).
 *
 * `""` means never recorded — treated as "the same as the zakat currency", so an install from
 * before this existed is not flagged on its first run.
 */
fun ZakatSettings.priceCurrencies(): Flow<Pair<String, String>> =
    combine(zakatGoldPriceCurrency, zakatSilverPriceCurrency) { gold, silver -> gold to silver }

/**
 * The currency the metal prices are still in, when it is not [currency]; null when they match.
 *
 * Switching from USD to PKR used to keep a gold price of 65 — a dollar figure read as rupees —
 * which shrank the nisab to almost nothing and told nearly anyone zakat was due (C4). The
 * calculator and its settings screen both flag it until the prices are entered again.
 */
fun stalePricesCurrency(currency: String, priceCurrencies: Pair<String, String>): String? =
    listOf(priceCurrencies.first, priceCurrencies.second)
        .firstOrNull { it.isNotEmpty() && it != currency }
