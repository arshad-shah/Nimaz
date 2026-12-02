package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.text.TextLayoutResult
import com.arshadshah.nimaz.domain.model.Ayah
import com.arshadshah.nimaz.domain.model.MushafPageLayout
import com.arshadshah.nimaz.domain.model.RevelationType
import com.arshadshah.nimaz.domain.model.Surah
import com.arshadshah.nimaz.presentation.components.organisms.MushafLinePage
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The hizb-quarter star (۞) on a Mushaf page is the text's own glyph, never one the app adds.
 *
 * Owner's report on 3.0.159, page 256: after ﴿٩﴾ of Ibrahim 14:9 the page showed two stars — a
 * gold one the renderer inserted for the verse that opens the quarter (`Ayah.isRubStart`), and
 * the white one the Uthmani text of 14:10 already starts with. The data's glyph is the one kept.
 * The page bar's hizb label and hizb navigation read the same data and are untouched.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h900dp")
class MushafRubMarkerTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private fun pageText(ayahs: List<Ayah>): String {
        var layout: TextLayoutResult? = null
        composeRule.setThemedContent {
            MushafContinuousText(ayahs = ayahs, onAyahClick = { _, _ -> }, onTextLayout = { layout = it })
        }
        composeRule.waitForIdle()
        return layout!!.layoutInput.text.text
    }

    @Test
    fun `page 256 - one star after 14-9, and it is the one in 14-10's text`() {
        val verse10 = uthmaniPage256.single { it.surahNumber == 14 && it.ayahNumber == 10 }
        assertThat(verse10.isRubStart).isTrue()
        assertThat(verse10.textArabic).startsWith(RUB)

        val text = pageText(uthmaniPage256)

        assertWithMessage("stars on page 256 in: $text").that(text.count { it == RUB[0] }).isEqualTo(1)
        // The one star is where the verse's own text puts it: the start of 14:10's words.
        assertThat(text.substring(text.indexOf(RUB))).startsWith(verse10.textArabic)
    }

    @Test
    fun `page 1 - no star is drawn, the text of 1-1 has none`() {
        assertThat(uthmaniPage1.first().isRubStart).isTrue()
        assertThat(uthmaniPage1.none { RUB in it.textArabic }).isTrue()

        assertThat(pageText(uthmaniPage1)).doesNotContain(RUB)
    }

    @Test
    fun `16-line page 1 - no app-drawn star either`() {
        composeRule.setThemedContent {
            MushafLinePage(
                pageNumber = 1,
                layout = MushafPageLayout(page = 1, lines = indoPak16Page1),
                surahMap = mapOf(1 to Surah(1, "الفاتحة", "The Opening", "Al-Fatihah", RevelationType.MECCAN, 7, 1, 1)),
                // The ayah-keyed data, which marks 1:1 as opening the first quarter.
                ayahLookup = { id -> uthmaniPage1.find { it.id == id } },
            )
        }
        composeRule.waitForIdle()

        composeRule.onAllNodesWithText(RUB, substring = true, useUnmergedTree = true).fetchSemanticsNodes().let {
            assertWithMessage("star nodes on the 16-line page").that(it).isEmpty()
        }
    }

    private companion object {
        const val RUB = "۞"
    }
}
