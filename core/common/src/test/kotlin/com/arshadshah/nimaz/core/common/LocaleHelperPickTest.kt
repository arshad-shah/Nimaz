package com.arshadshah.nimaz.core.common

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LocaleHelperPickTest {

    @Test
    fun `a language chosen in system settings wins over the stored one`() {
        assertThat(LocaleHelper.pickLanguage(systemTag = "fr-FR", stored = "de")).isEqualTo("fr")
    }

    @Test
    fun `without a system choice the stored one stands`() {
        assertThat(LocaleHelper.pickLanguage(systemTag = null, stored = "de")).isEqualTo("de")
    }

    @Test
    fun `Indonesian is stored as id, never the legacy in`() {
        assertThat(LocaleHelper.pickLanguage(systemTag = "id", stored = "")).isEqualTo("id")
    }
}
