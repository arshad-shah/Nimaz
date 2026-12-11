package com.arshadshah.nimaz.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** The two shapes the shipped catalogues use (274 "N:N" names refs; 56 "N:N" + 115 "N:N-N" prophet mentions). */
class VerseReferenceTest {

    @Test
    fun `a single verse opens on that verse`() {
        assertThat(VerseReference.parse("2:255")).isEqualTo(ContentTarget.Ayah(2, 255))
        assertThat(VerseReference.parse(" 59 : 22 ")).isEqualTo(ContentTarget.Ayah(59, 22))
    }

    @Test
    fun `a passage opens on its first verse`() {
        assertThat(VerseReference.parse("2:30-39")).isEqualTo(ContentTarget.Ayah(2, 30))
    }

    @Test
    fun `anything that is not a surah and verse opens nothing`() {
        assertThat(VerseReference.parse("Al-Baqarah")).isNull()
        assertThat(VerseReference.parse("115:1")).isNull()
        assertThat(VerseReference.parse("0:1")).isNull()
        assertThat(VerseReference.parse("2:0")).isNull()
        assertThat(VerseReference.parse("")).isNull()
    }
}
