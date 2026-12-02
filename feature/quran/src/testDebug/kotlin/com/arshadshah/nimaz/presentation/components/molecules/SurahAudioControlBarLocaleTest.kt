package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.screens.str
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * U21: surah info's audio buttons speak the reader's language and are buttons.
 *
 * The pause button's label was the English literal "Pause" in every language, and both buttons
 * were clickable boxes that TalkBack did not call buttons.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "tr-w411dp-h900dp")
class SurahAudioControlBarLocaleTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private fun render(isPlaying: Boolean) {
        composeRule.setThemedContent {
            SurahAudioControlBar(
                isPlaying = isPlaying,
                isDownloading = false,
                isPreparing = false,
                downloadProgress = 0f,
                downloadedCount = 0,
                totalToDownload = 0,
                currentAyah = 3,
                totalAyahs = 7,
                surahProgress = 0.43f,
                onPlayPauseClick = {},
                onStopClick = {},
            )
        }
    }

    private val isButton = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

    @Test
    fun `pause and stop are localised 48dp buttons`() {
        render(isPlaying = true)

        composeRule.onNodeWithContentDescription(str(R.string.cd_pause), useUnmergedTree = true)
            .assertExists()
        composeRule.onNodeWithContentDescription(str(R.string.cd_pause))
            .assert(isButton)
            .assertTouchHeightIsEqualTo(48.dp)
        composeRule.onNodeWithContentDescription(str(R.string.cd_stop))
            .assert(isButton)
            .assertTouchHeightIsEqualTo(48.dp)
    }

    @Test
    fun `play is localised too`() {
        render(isPlaying = false)

        composeRule.onNodeWithContentDescription(str(R.string.cd_play)).assert(isButton)
    }
}
