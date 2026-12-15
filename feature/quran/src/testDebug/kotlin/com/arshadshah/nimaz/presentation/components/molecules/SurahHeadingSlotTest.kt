package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import com.arshadshah.nimaz.domain.model.MushafLine
import com.arshadshah.nimaz.domain.model.MushafLineType
import com.arshadshah.nimaz.domain.model.RevelationType
import com.arshadshah.nimaz.domain.model.Surah
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The surah heading on the 16-line Mushaf takes the slot the ruled heading it replaced took.
 *
 * Every line of that page keeps its rhythm only if the heading row does not grow; a taller
 * heading would shrink the whole page to fit its frame. The ruled heading measured 65.5dp in
 * this row (6dp above and below a 53.5dp frame); the new end panels have to fit inside it.
 *
 * NATIVE graphics, because the legacy mode gives every line of text the same fake height, so
 * a panel that is too tall cannot fail there.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2200dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SurahHeadingSlotTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private fun headerRowHeight(surah: Surah): Float {
        composeRule.setThemedContent {
            Box(Modifier.testTag("row")) {
                MushafLineLayout(
                    lines = listOf(
                        MushafLine(page = 1, lineNumber = 1, type = MushafLineType.SURAH_HEADER, surahId = surah.number)
                    ),
                    surahMap = mapOf(surah.number to surah),
                    onAyahClick = { _, _ -> },
                )
            }
        }
        val bounds = composeRule.onNodeWithTag("row").getBoundsInRoot()
        return (bounds.bottom - bounds.top).value
    }

    @Test
    fun `a surah with both count lines keeps the ruled heading's slot`() {
        val baqarah = Surah(
            number = 2, nameArabic = "البقرة", nameEnglish = "Al-Baqara", nameTransliteration = "Al-Baqara",
            revelationType = RevelationType.MEDINAN, ayahCount = 286, orderInMushaf = 2, rukuCount = 40,
        )

        assertThat(headerRowHeight(baqarah)).isWithin(1f).of(RULED_HEADING_SLOT_DP)
    }

    private companion object {
        /** The ruled heading's row on the 16-line page, measured before it was replaced. */
        const val RULED_HEADING_SLOT_DP = 65.5f
    }
}
