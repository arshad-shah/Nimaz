package com.arshadshah.nimaz.presentation.screens.quran

import android.graphics.Bitmap
import android.view.View
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.arshadshah.nimaz.domain.model.AudioState
import com.arshadshah.nimaz.domain.model.Ayah
import com.arshadshah.nimaz.domain.model.RevelationType
import com.arshadshah.nimaz.domain.model.Surah
import com.arshadshah.nimaz.domain.model.SurahWithAyahs
import com.arshadshah.nimaz.presentation.components.molecules.AYAH_POPUP_TAG
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranBookmarksUiState
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranHomeUiState
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranReaderUiState
import com.arshadshah.nimaz.presentation.viewmodel.quran.QuranViewModel
import com.arshadshah.nimaz.presentation.viewmodel.quran.ReadingMode
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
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
 * The verse list's quick popup marks the verse it is for, and never covers it.
 *
 * Tapping a verse in the list opened the popup with nothing on the verse itself to say which one
 * it was for — the Mushaf page washes the selected verse; the list did not.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp")
class QuranReaderListPopupTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val surah = Surah(18, "الكهف", "The Cave", "Al-Kahf", RevelationType.MECCAN, 110, 18, 293)

    private fun ayah(number: Int) = Ayah(
        id = 18_000 + number, surahNumber = 18, ayahNumber = number,
        textArabic = "نص الآية $number", textSimple = "nass $number",
        juzNumber = 15, hizbNumber = 29, rubNumber = 0, pageNumber = 293,
        sajdaType = null, sajdaNumber = null, translation = "verse $number translated",
    )

    private val viewModel: QuranViewModel = mockk(relaxed = true) {
        every { readerState } returns MutableStateFlow(
            QuranReaderUiState(
                isLoading = false,
                readingMode = ReadingMode.SURAH,
                surahWithAyahs = SurahWithAyahs(surah, (1..4).map { ayah(it) }),
                showTranslation = true,
            )
        )
        every { bookmarksState } returns MutableStateFlow(QuranBookmarksUiState())
        every { audioState } returns MutableStateFlow(AudioState())
        every { homeState } returns MutableStateFlow(QuranHomeUiState())
    }

    private var view: View? = null

    private fun render() {
        composeRule.setThemedContent {
            view = LocalView.current
            QuranReaderScreen(surahNumber = 18, onNavigateBack = {}, viewModel = viewModel)
        }
        composeRule.waitForIdle()
    }

    private fun row(n: Int) = composeRule.onNodeWithText("verse $n translated").fetchSemanticsNode()

    private fun snapshot(): Bitmap {
        val root = view!!
        return Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888).also {
            root.draw(android.graphics.Canvas(it))
        }
    }

    @Test
    fun `the tapped verse is washed and marked selected, the others are not`() {
        render()
        val before = snapshot()
        composeRule.onNodeWithText("verse 3 translated").performClick()
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(1_000)
        val after = snapshot()

        assertThat(row(3).config.getOrNull(SemanticsProperties.Selected)).isTrue()
        assertThat(row(2).config.getOrNull(SemanticsProperties.Selected)).isNotEqualTo(true)

        // A point in the verse's own padding, clear of its text and of the popup above it.
        val r3 = row(3).boundsInRoot
        val x = r3.right.toInt() - 4
        val y = r3.bottom.toInt() - 6
        assertWithMessage("verse 3's ground changes when it is selected")
            .that(after.getPixel(x, y)).isNotEqualTo(before.getPixel(x, y))
        // And verse 2's, the same distance into its own padding, does not.
        val r2 = row(2).boundsInRoot
        assertThat(after.getPixel(r2.right.toInt() - 4, r2.bottom.toInt() - 6))
            .isEqualTo(before.getPixel(r2.right.toInt() - 4, r2.bottom.toInt() - 6))
    }

    @Test
    fun `the popup sits above the tapped verse when it fits, and never over it`() {
        render()
        composeRule.onNodeWithText("verse 3 translated").performClick()
        composeRule.waitForIdle()

        val verse: Rect = row(3).boundsInRoot
        val popup: Rect = composeRule.onNodeWithTag(AYAH_POPUP_TAG, useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        assertWithMessage("popup $popup overlaps the tapped verse $verse").that(popup.overlaps(verse)).isFalse()
        assertThat(popup.bottom).isAtMost(verse.top)
    }
}
