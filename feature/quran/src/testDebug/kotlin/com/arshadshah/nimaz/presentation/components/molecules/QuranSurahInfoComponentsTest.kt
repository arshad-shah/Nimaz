package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Layers
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class QuranSurahInfoComponentsTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    // ----- SurahStatTiles / SurahFactChips -----

    @Test
    fun statTiles_showEveryValueWithItsLabel_andALabelFreeTile() {
        composeRule.setThemedContent {
            SurahStatTiles(
                tiles = listOf(
                    SurahStatTile(Icons.Default.FormatListNumbered, "286", "Verses"),
                    SurahStatTile(Icons.Default.Layers, "Juz 30", null),
                    SurahStatTile(Icons.AutoMirrored.Filled.MenuBook, "2–49", "Pages"),
                )
            )
        }

        composeRule.onNodeWithText("Verses").assertExists()
        composeRule.onNodeWithText("286").assertExists()
        composeRule.onNodeWithText("Juz 30").assertExists()
        composeRule.onNodeWithText("Pages").assertExists()
        composeRule.onNodeWithText("2–49").assertExists()
    }

    @Test
    fun factChips_showSajdahOnlyWhenAsked() {
        composeRule.setThemedContent { SurahFactChips(isMeccan = true, hasSajdah = false) }

        composeRule.onNodeWithText("Revealed in Makkah").assertExists()
        composeRule.onNodeWithText("Sajdah").assertDoesNotExist()
    }
}
