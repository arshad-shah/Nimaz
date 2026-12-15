package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.arshadshah.nimaz.domain.model.RevelationType
import com.arshadshah.nimaz.domain.model.Surah
import com.arshadshah.nimaz.presentation.foundation.text.BISMILLAH_TEXT
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The surah heading both reading modes share: the frame, the gold name, and the printed-Mushaf
 * details in its two end panels — "مكية"/"مدنية" on one side, "آياتها ٦٠" over "ركوعاتها ٦" on
 * the other, in Arabic-Indic digits.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2200dp")
class SurahHeadingTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val rum = Surah(
        number = 30, nameArabic = "الروم", nameEnglish = "Ar-Rum", nameTransliteration = "Ar-Rum",
        revelationType = RevelationType.MECCAN, ayahCount = 60, orderInMushaf = 30, rukuCount = 6,
    )
    private val baqarah = Surah(
        number = 2, nameArabic = "البقرة", nameEnglish = "Al-Baqara", nameTransliteration = "Al-Baqara",
        revelationType = RevelationType.MEDINAN, ayahCount = 286, orderInMushaf = 2, rukuCount = 40,
    )
    private val fatiha = baqarah.copy(number = 1, nameArabic = "الفاتحة", nameEnglish = "Al-Fatiha",
        revelationType = RevelationType.MECCAN, ayahCount = 7, rukuCount = 1)
    private val tawbah = baqarah.copy(number = 9, nameArabic = "التوبة", nameEnglish = "At-Tawba",
        ayahCount = 129, rukuCount = 16)

    private fun render(surah: Surah, basmalah: SurahHeadingBasmalah = SurahHeadingBasmalah.LIST) {
        composeRule.setThemedContent { SurahHeading(surah = surah, basmalah = basmalah) }
    }

    private fun text(value: String) = composeRule.onNodeWithText(value, useUnmergedTree = true)

    // ---- The end panels ----

    @Test
    fun `a Makki surah prints its place, verses and rukus in Mushaf wording`() {
        render(rum)

        text("الروم").assertExists()
        text("مكية").assertExists()
        text("آياتها ٦٠").assertExists()
        text("ركوعاتها ٦").assertExists()
    }

    @Test
    fun `a Madani surah is marked Madani`() {
        render(baqarah)

        text("مدنية").assertExists()
        text("مكية").assertDoesNotExist()
        text("آياتها ٢٨٦").assertExists()
        text("ركوعاتها ٤٠").assertExists()
    }

    @Test
    fun `each detail sits in its own end panel`() {
        render(rum)

        composeRule.onNode(
            hasText("مكية").and(hasAncestorTag(SURAH_HEADING_REVELATION_TAG)), useUnmergedTree = true
        ).assertExists()
        composeRule.onNode(
            hasText("آياتها ٦٠").and(hasAncestorTag(SURAH_HEADING_COUNTS_TAG)), useUnmergedTree = true
        ).assertExists()
    }

    @Test
    fun `a surah whose content carries no rukus count leaves that line out`() {
        render(rum.copy(rukuCount = 0))

        text("آياتها ٦٠").assertExists()
        composeRule.onNode(hasText("ركوعاتها", substring = true), useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `the heading is spoken once, in the reader's language`() {
        render(rum)

        composeRule.onNodeWithContentDescription("Ar-Rum, Revealed in Makkah, 60 Verses, 6 rukūʿ")
            .assertExists()
    }

    @Test
    fun `the labels say what a printed Mushaf says`() {
        assertThat(revelationLabelArabic(RevelationType.MECCAN)).isEqualTo("مكية")
        assertThat(revelationLabelArabic(RevelationType.MEDINAN)).isEqualTo("مدنية")
        assertThat(versesLabelArabic(286)).isEqualTo("آياتها ٢٨٦")
        assertThat(rukusLabelArabic(40)).isEqualTo("ركوعاتها ٤٠")
        assertThat(rukusLabelArabic(0)).isNull()
    }

    // ---- The Basmala ----

    @Test
    fun `the verse list sets the Basmala under the heading`() {
        render(rum, SurahHeadingBasmalah.LIST)

        composeRule.onNodeWithText(BISMILLAH_TEXT).assertExists()
    }

    @Test
    fun `the Mushaf page sets the Basmala under the heading`() {
        render(rum, SurahHeadingBasmalah.PAGE)

        composeRule.onNodeWithText(BISMILLAH_TEXT).assertExists()
    }

    @Test
    fun `Al-Fatiha has no Basmala under its heading, because it is its first verse`() {
        render(fatiha)

        composeRule.onNodeWithText(BISMILLAH_TEXT).assertDoesNotExist()
    }

    @Test
    fun `At-Tawbah has no Basmala`() {
        render(tawbah, SurahHeadingBasmalah.PAGE)

        composeRule.onNodeWithText(BISMILLAH_TEXT).assertDoesNotExist()
        text("التوبة").assertExists()
    }

    @Test
    fun `the 16-line Mushaf leaves the Basmala to its own line`() {
        render(rum, SurahHeadingBasmalah.NONE)

        composeRule.onNodeWithText(BISMILLAH_TEXT).assertDoesNotExist()
    }

    private fun hasAncestorTag(tag: String) = androidx.compose.ui.test.hasAnyAncestor(
        SemanticsMatcher.expectValue(SemanticsProperties.TestTag, tag)
    )
}
