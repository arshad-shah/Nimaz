package com.arshadshah.nimaz.presentation.components.organisms

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import com.arshadshah.nimaz.presentation.model.DailyDua
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * U25. The hadith and dua lines were cut by character count — `take(80) + "…"` — whatever the
 * width, so a phone cut mid-word and a tablet cut a line that would have fitted. They are whole
 * strings now, ellipsised by the layout at two lines.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h1400dp")
class HomeAlsoTodaySectionTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val hadith =
        "Actions are judged by intentions, and every person will get what they intended. So " +
            "whoever emigrated for worldly benefits or for a woman to marry, his emigration " +
            "was for what he emigrated for."

    @Test
    fun `the hadith line is the whole text, laid out on at most two lines`() {
        composeRule.setThemedContent {
            HomeAlsoTodaySection(
                isFriday = false,
                dailyHadith = hadith,
                dailyDua = null,
                worshipCard = null,
                onNavigateToAlKahf = {},
                onOpenHadith = {},
                onNavigateToDua = {},
                onOpenWorship = {},
            )
        }

        val node = composeRule.onNodeWithText(hadith, useUnmergedTree = true)
        val layouts = mutableListOf<TextLayoutResult>()
        node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        assertThat(layouts.single().lineCount).isAtMost(2)
    }

    @Test
    fun `the dua line is the whole translation`() {
        val translation = "O Allah, by You we enter the morning and by You we enter the evening, " +
            "by You we live and by You we die, and to You is the resurrection."
        composeRule.setThemedContent {
            HomeAlsoTodaySection(
                isFriday = false,
                dailyHadith = null,
                dailyDua = DailyDua(
                    duaId = "1", title = "Morning", arabic = "", translation = translation,
                    source = "", categoryLabel = "Morning", categoryIcon = "",
                ),
                worshipCard = null,
                onNavigateToAlKahf = {},
                onOpenHadith = {},
                onNavigateToDua = {},
                onOpenWorship = {},
            )
        }

        composeRule.onNodeWithText(translation, useUnmergedTree = true).assertExists()
    }
}
