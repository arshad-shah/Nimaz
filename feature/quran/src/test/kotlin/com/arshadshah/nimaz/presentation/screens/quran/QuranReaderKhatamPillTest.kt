package com.arshadshah.nimaz.presentation.screens.quran

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.AudioState
import com.arshadshah.nimaz.domain.model.Ayah
import com.arshadshah.nimaz.domain.model.RevelationType
import com.arshadshah.nimaz.domain.model.Surah
import com.arshadshah.nimaz.domain.model.SurahWithAyahs
import com.arshadshah.nimaz.presentation.screens.str
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranBookmarksUiState
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranHomeUiState
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranReaderUiState
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranViewModel
import com.arshadshah.nimaz.presentation.viewmodel.quran.ReadingMode
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Q13: the khatam progress in the reader's top bar is the approved pill — "13%" at a readable
 * size, read out as "Khatam 13% complete", a 48dp target that opens the active khatam, and it
 * keeps its place on a narrow phone at large text by letting the title ellipsize instead.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h900dp")
// Real text measurement: the fit test below is about widths, which legacy graphics fakes.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class QuranReaderKhatamPillTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val surah = Surah(
        number = 3,
        nameArabic = "آل عمران",
        nameEnglish = "The Family of Imran",
        nameTransliteration = "Ali 'Imran",
        revelationType = RevelationType.MEDINAN,
        ayahCount = 3,
        orderInMushaf = 3,
        startPage = 50,
    )

    private fun ayah(n: Int) = Ayah(
        id = 293 + n,
        surahNumber = 3,
        ayahNumber = n,
        textArabic = "آية $n",
        textSimple = "aya $n",
        juzNumber = 3,
        hizbNumber = 1,
        rubNumber = 0,
        pageNumber = 50,
        sajdaType = null,
        sajdaNumber = null,
        translation = "verse $n",
    )

    private val viewModel: QuranViewModel = mockk(relaxed = true) {
        every { readerState } returns MutableStateFlow(
            QuranReaderUiState(
                isLoading = false,
                readingMode = ReadingMode.SURAH,
                surahWithAyahs = SurahWithAyahs(surah, (1..3).map { ayah(it) }),
                activeKhatamId = 7L,
                khatamReadAyahIds = (1..811).toSet(), // 811 / 6236 = 13%
            )
        )
        every { bookmarksState } returns MutableStateFlow(QuranBookmarksUiState())
        every { audioState } returns MutableStateFlow(AudioState())
        every { homeState } returns MutableStateFlow(QuranHomeUiState())
    }

    private val opened = mutableListOf<Long>()

    private fun show() {
        composeRule.setThemedContent {
            QuranReaderScreen(
                surahNumber = 3,
                onNavigateBack = {},
                onNavigateToKhatam = { opened += it },
                viewModel = viewModel,
            )
        }
        composeRule.waitForIdle()
    }

    private fun pill() = composeRule.onNodeWithTag(KHATAM_PILL_TAG)

    private fun layoutOf(node: SemanticsNodeInteraction): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!
            .invoke(results)
        return results.single()
    }

    @Test
    fun `the pill shows the percentage`() {
        show()
        assertThat(pill().fetchSemanticsNode().config[SemanticsProperties.Text].map { it.text })
            .containsExactly("13%")
    }

    @Test
    fun `the pill is read out as a sentence`() {
        show()
        assertThat(pill().fetchSemanticsNode().config[SemanticsProperties.ContentDescription])
            .containsExactly(str(R.string.quran_khatam_progress_cd, 13))
    }

    @Test
    fun `tapping the pill opens the active khatam`() {
        show()
        pill().assertHasClickAction().performClick()
        assertThat(opened).containsExactly(7L)
    }

    @Test
    fun `the pill is a 48dp touch target`() {
        show()
        val height = with(composeRule.density) {
            pill().fetchSemanticsNode().touchBoundsInRoot.height.toDp()
        }
        assertThat(height.value).isAtLeast(48f)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp", fontScale = 1.3f)
    fun `at 360dp and large text the title ellipsizes, not the pill`() {
        show()
        val rootWidth = composeRule.onRoot().fetchSemanticsNode().boundsInRoot.width
        val pillBounds = pill().fetchSemanticsNode().boundsInRoot
        assertThat(pillBounds.left).isAtLeast(0f)
        assertThat(pillBounds.right).isAtMost(rootWidth)

        // The percentage is whole, on one line, inside the pill.
        val percent = composeRule.onNodeWithText("13%", useUnmergedTree = true)
        val percentLayout = layoutOf(percent)
        assertThat(percentLayout.lineCount).isEqualTo(1)
        assertThat(percentLayout.isLineEllipsized(0)).isFalse()
        assertThat(percentLayout.size.width.toFloat())
            .isAtLeast(percentLayout.multiParagraph.intrinsics.maxIntrinsicWidth - 1f)
        val percentBounds = percent.fetchSemanticsNode().boundsInRoot
        assertThat(percentBounds.left).isAtLeast(pillBounds.left)
        assertThat(percentBounds.right).isAtMost(pillBounds.right)

        // The title is the one that gives way.
        val title = composeRule.onNode(hasText("The Family of Imran") and isHeading())
        assertThat(layoutOf(title).isLineEllipsized(0)).isTrue()
        assertThat(title.fetchSemanticsNode().boundsInRoot.right).isAtMost(pillBounds.left)
    }
}
