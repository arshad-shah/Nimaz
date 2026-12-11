package com.arshadshah.nimaz.presentation.screens.quran

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.AudioState
import com.arshadshah.nimaz.domain.model.Ayah
import com.arshadshah.nimaz.domain.model.RevelationType
import com.arshadshah.nimaz.domain.model.Surah
import com.arshadshah.nimaz.domain.model.SurahWithAyahs
import com.arshadshah.nimaz.presentation.components.atoms.NimazAssistChipLeadingIconTag
import com.arshadshah.nimaz.presentation.components.atoms.NimazProgressPillFillTag
import com.arshadshah.nimaz.presentation.components.organisms.NimazTopAppBarActionsTag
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
 * keeps its place on a narrow phone at large text by letting the title ellipsize instead. Since
 * option A the pill is its own progress bar, with no icon, and "Done" when the khatam is.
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

    private fun viewModel(readingMode: ReadingMode, readAyahs: Int): QuranViewModel =
        mockk(relaxed = true) {
            every { readerState } returns MutableStateFlow(
                QuranReaderUiState(
                    isLoading = false,
                    readingMode = readingMode,
                    surahWithAyahs = SurahWithAyahs(surah, (1..3).map { ayah(it) }),
                    activeKhatamId = 7L,
                    khatamReadAyahIds = (1..readAyahs).toSet(),
                )
            )
            every { bookmarksState } returns MutableStateFlow(QuranBookmarksUiState())
            every { audioState } returns MutableStateFlow(AudioState())
            every { homeState } returns MutableStateFlow(QuranHomeUiState())
        }

    private val opened = mutableListOf<Long>()

    private lateinit var fontFamilyResolver: FontFamily.Resolver
    private lateinit var titleStyle: TextStyle

    /** 811 of 6236 verses read is 13%. */
    private fun show(readingMode: ReadingMode = ReadingMode.SURAH, readAyahs: Int = 811) {
        val viewModel = viewModel(readingMode, readAyahs)
        composeRule.setThemedContent {
            fontFamilyResolver = LocalFontFamilyResolver.current
            titleStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            QuranReaderScreen(
                surahNumber = 3.takeIf { readingMode == ReadingMode.SURAH },
                pageNumber = 50.takeIf { readingMode == ReadingMode.PAGE },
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

        // The title is the one that gives way — but it still reads: at least its first six
        // characters and the ellipsis fit, where the owner's screenshot showed "T…".
        val title = composeRule.onNode(hasText("The Family of Imran") and isHeading())
        val titleLayout = layoutOf(title)
        assertThat(titleLayout.isLineEllipsized(0)).isTrue()
        val sixAndEllipsis = TextMeasurer(fontFamilyResolver, composeRule.density, LayoutDirection.Ltr)
            .measure("The Fa\u2026", titleStyle).size.width
        assertThat(titleLayout.size.width).isAtLeast(sixAndEllipsis)
        assertThat(title.fetchSemanticsNode().boundsInRoot.right).isAtMost(pillBounds.left)
    }

    /**
     * To make room for the title the reading-mode control leaves the bar for the ⋮ menu, where
     * it is still one tap away — both modes, with the current one marked.
     */
    @Test
    @Config(qualifiers = "w360dp-h800dp", fontScale = 1.3f)
    fun `at 360dp and large text the reading mode moves into the overflow menu`() {
        show()
        composeRule.onNodeWithContentDescription(str(R.string.reader_mode)).assertDoesNotExist()

        composeRule.onNodeWithContentDescription(str(R.string.cd_more_options)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(str(R.string.reader_mode_translation)).assertExists()
        composeRule.onNodeWithText(str(R.string.reader_mode_mushaf))
            .assertHasClickAction()
            .performClick()
        composeRule.waitForIdle()
        // The menu closes itself once a mode is picked.
        composeRule.onNodeWithText(str(R.string.reader_mode_translation)).assertDoesNotExist()
    }

    @Test
    fun `with room to spare the reading mode keeps its own icon`() {
        show()
        composeRule.onNodeWithContentDescription(str(R.string.reader_mode)).assertExists()
        composeRule.onNodeWithContentDescription(str(R.string.cd_more_options)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(str(R.string.reader_mode_mushaf)).assertDoesNotExist()
    }

    private fun boundsDp(node: SemanticsNodeInteraction): Rect {
        val px = node.fetchSemanticsNode().boundsInRoot
        val d = composeRule.density.density
        return Rect(px.left / d, px.top / d, px.right / d, px.bottom / d)
    }

    /**
     * Option A: the pill is the progress bar, so the progress icon it used to lead with is gone
     * — nothing in the pill but its fill and "13%", and the label sits in the pill's centre.
     */
    @Test
    fun `the pill has no icon and centres its percentage`() {
        show()
        composeRule.onNode(
            androidx.compose.ui.test.hasTestTag(NimazAssistChipLeadingIconTag),
            useUnmergedTree = true,
        ).assertDoesNotExist()
        val children = composeRule.onNodeWithTag(KHATAM_PILL_TAG, useUnmergedTree = true)
            .fetchSemanticsNode().children
        assertThat(children.map { it.config.getOrNull(SemanticsProperties.TestTag) })
            .containsExactly(NimazProgressPillFillTag, null)
        val pill = boundsDp(pill())
        val text = boundsDp(composeRule.onNodeWithText("13%", useUnmergedTree = true))
        assertThat(text.center.x).isWithin(1f).of(pill.center.x)
        assertThat(text.center.y).isWithin(1f).of(pill.center.y)
        // 13% of the pill is filled.
        val fill = boundsDp(
            composeRule.onNode(
                androidx.compose.ui.test.hasTestTag(NimazProgressPillFillTag),
                useUnmergedTree = true,
            )
        )
        assertThat(fill.width).isWithin(1f).of(pill.width * 811f / 6236f)
    }

    @Test
    fun `a finished khatam reads Done`() {
        show(readAyahs = 6236)
        assertThat(pill().fetchSemanticsNode().config[SemanticsProperties.Text].map { it.text })
            .containsExactly(str(R.string.done))
        assertThat(pill().fetchSemanticsNode().config[SemanticsProperties.ContentDescription])
            .containsExactly(str(R.string.quran_khatam_progress_cd, 100))
    }

    /** The owner saw "Al Qur…" on a 411dp phone at normal text size. */
    @Test
    fun `in the mushaf the title reads Al Quran in full at 411dp`() {
        show(readingMode = ReadingMode.PAGE, readAyahs = 1934) // 31%
        val title = composeRule.onNode(hasText(str(R.string.al_quran)) and isHeading())
        val layout = layoutOf(title)
        assertThat(layout.isLineEllipsized(0)).isFalse()
        assertThat(layout.lineCount).isEqualTo(1)
        assertThat(title.fetchSemanticsNode().boundsInRoot.right)
            .isAtMost(pill().fetchSemanticsNode().boundsInRoot.left)
    }

    /**
     * The pill sat 2dp inside the glass action group, against 14dp for the overflow icon at the
     * other end and for the space between the pill and the icon after it.
     */
    @Test
    fun `the pill's inset inside the action group matches the group's other gaps`() {
        show()
        val group = boundsDp(composeRule.onNodeWithTag(NimazTopAppBarActionsTag))
        val pill = boundsDp(pill())
        val modeIcon = boundsDp(
            composeRule.onNodeWithContentDescription(str(R.string.reader_mode), useUnmergedTree = true)
        )
        val moreIcon = boundsDp(
            composeRule.onNodeWithContentDescription(str(R.string.cd_more_options), useUnmergedTree = true)
        )

        val leading = pill.left - group.left
        val pillToNext = modeIcon.left - pill.right
        val trailing = group.right - moreIcon.right
        assertThat(leading).isWithin(1f).of(trailing)
        assertThat(pillToNext).isWithin(1f).of(trailing)
    }
}
