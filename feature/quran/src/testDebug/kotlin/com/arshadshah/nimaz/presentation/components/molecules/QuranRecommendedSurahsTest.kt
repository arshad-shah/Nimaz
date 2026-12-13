package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.arshadshah.nimaz.domain.model.QuranStructureFixture
import com.arshadshah.nimaz.domain.model.RevelationType
import com.arshadshah.nimaz.domain.model.Surah
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class QuranRecommendedSurahsTest {
    @get:Rule
    val composeRule = createComponentComposeRule()

    private val alKahf =
        Surah(18, "الكهف", "Al-Kahf", "The Cave", RevelationType.MECCAN, 110, 18, 293)
    private val alMulk =
        Surah(67, "الملك", "Al-Mulk", "The Sovereignty", RevelationType.MECCAN, 30, 67, 562)

    @Test
    fun `announces surah name, number and reason as one label`() {
        composeRule.setThemedContent {
            QuranRecommendedSurahs(
                surahs = listOf(alKahf, alMulk),
                isFriday = true,
                onSurahClick = {},
            )
        }
        // The number renders as a decorative ghost numeral, so it is not its own
        // node — but it must still reach a screen reader via the card's label.
        composeRule.onNodeWithContentDescription("Al-Kahf, surah 18, Friday Sunnah")
            .assertExists()
    }

    @Test
    fun `renders the surah name, reason and verse metadata`() {
        composeRule.setThemedContent {
            QuranRecommendedSurahs(
                surahs = listOf(alKahf),
                isFriday = true,
                onSurahClick = {},
            )
        }
        composeRule.onNodeWithText("Al-Kahf", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("Friday Sunnah", useUnmergedTree = true).assertExists()
        // Juz 15 is where Al-Kahf's first verse is — read here from its Madani page 293, since
        // the list is not the whole Qur'an — rather than from a Surah.juzStart the mapper
        // filled with a literal 1 for all 114 rows, which is why every card used to read "Juz 1".
        composeRule.onNodeWithText("110 Verses · Juz 15", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `clicking a surah card reports its number`() {
        var clicked = -1
        composeRule.setThemedContent {
            QuranRecommendedSurahs(
                surahs = listOf(alKahf),
                isFriday = true,
                onSurahClick = { clicked = it },
            )
        }
        composeRule.onNodeWithContentDescription("Al-Kahf, surah 18, Friday Sunnah").performClick()
        assertThat(clicked).isEqualTo(18)
    }

    /**
     * Al-Kahf's virtue is for Friday, and the card says so. It was already first in the list, so
     * "move it to the front on Fridays" was a no-op and every day of the week opened on
     * "Friday Sunnah" (#775).
     */
    @Test
    fun `Al-Kahf leads on Friday and not on any other day`() {
        assertThat(recommendedSurahOrder(isFriday = true).first()).isEqualTo(18)
        assertThat(recommendedSurahOrder(isFriday = false).first()).isNotEqualTo(18)
        // Moved, not dropped: it is still worth reading on a Saturday.
        assertThat(recommendedSurahOrder(isFriday = false)).contains(18)
        assertThat(recommendedSurahOrder(isFriday = false))
            .containsExactlyElementsIn(recommendedSurahOrder(isFriday = true))
    }

    /**
     * Juz is a division of the text, the same in every mushaf. The juz used to be read off
     * `pagination.juzForPage(surah.startPage)` — a *Madani* page number looked up in the active
     * edition's table — so on IndoPak 16-line (548 pages) Al-Mulk read "Juz 30" and Ya-Sin
     * "Juz 25" (#812). The card takes no edition now; this renders the whole Qur'an.
     */
    @Test
    fun `the juz on each card does not move with the mushaf edition`() {
        val surahs = QuranStructureFixture.surahs
        composeRule.setThemedContent {
            QuranRecommendedSurahs(
                surahs = surahs,
                isFriday = false,
                onSurahClick = {},
            )
        }
        composeRule.onNodeWithText("30 Verses · Juz 29", useUnmergedTree = true).assertExists()
    }

    /**
     * The card no longer takes an edition at all, so "the same in every edition" is checked as
     * "the juz of the surah's first verse, from the shipped data" — for all 114 surahs, both with
     * the whole Qur'an to count through and with a surah handed over on its own.
     */
    @Test
    fun `every surah opens in the juz its first verse is in`() {
        val surahs = QuranStructureFixture.surahs
        val expected = QuranStructureFixture.expectedSurahSpans.associate { it.surahNumber to it.juz.first }
        assertThat(expected).hasSize(114)
        surahs.forEach { surah ->
            assertThat(surahOpeningJuz(surah, surahs)).isEqualTo(expected.getValue(surah.number))
            assertThat(surahOpeningJuz(surah, listOf(surah))).isEqualTo(expected.getValue(surah.number))
        }
        // The two the issue saw wrong on IndoPak 16-line.
        assertThat(surahOpeningJuz(surahs[66], surahs)).isEqualTo(29)
        assertThat(surahOpeningJuz(surahs[35], surahs)).isEqualTo(22)
    }
}
