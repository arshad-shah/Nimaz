package com.arshadshah.nimaz.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.util.Locale

/**
 * The calculator's starting currency follows the reader's region. It was a literal "USD", so a
 * user in Dublin opened Zakat on dollar amounts and a nisab in dollars (#789).
 */
class ZakatDefaultsTest {

    @Test
    fun `a region's own currency is the default when the calculator offers it`() {
        assertThat(ZakatDefaults.currencyFor(Locale.forLanguageTag("en-IE"))).isEqualTo("EUR")
        assertThat(ZakatDefaults.currencyFor(Locale.forLanguageTag("en-GB"))).isEqualTo("GBP")
        assertThat(ZakatDefaults.currencyFor(Locale.forLanguageTag("ms-MY"))).isEqualTo("MYR")
        assertThat(ZakatDefaults.currencyFor(Locale.forLanguageTag("en-US"))).isEqualTo("USD")
    }

    @Test
    fun `a locale with no region falls back to the fixed default`() {
        // Currency.getInstance throws for a language-only locale.
        assertThat(ZakatDefaults.currencyFor(Locale.forLanguageTag("en"))).isEqualTo(ZakatDefaults.CURRENCY)
    }

    @Test
    fun `a currency the calculator does not list falls back to the fixed default`() {
        // ISK is real but not offered, and the picker could not show it as selected.
        assertThat(ZakatDefaults.currencyFor(Locale.forLanguageTag("is-IS"))).isEqualTo(ZakatDefaults.CURRENCY)
    }
}
