package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.presentation.components.atoms.NimazPlayPauseDefaults
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.RecitationRepeat
import com.arshadshah.nimaz.domain.model.RecitationSpeed
import com.arshadshah.nimaz.presentation.screens.str
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Q15: the recitation player, phone and tablet (approved Nimaz-player-compact and
 * Nimaz-player-proposal-2).
 */
@RunWith(RobolectricTestRunner::class)
class AudioPlayerLayoutTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private var name by mutableStateOf("Al-Fatiha")
    private var expanded = 0
    private var next = 0
    private var seekedTo: Long? = null

    private fun renderBar(repeatOn: Boolean = false) {
        composeRule.setThemedContent {
            AudioBottomBar(
                isAudioActive = true,
                isPlaying = true,
                isDownloading = false,
                isPreparing = false,
                downloadProgress = 0f,
                downloadedCount = 0,
                totalToDownload = 0,
                surahName = name,
                currentAyahInSurah = 2,
                totalAyahsInSurah = 118,
                pageNumber = 342,
                juzNumber = 18,
                onPlayClick = {},
                positionMs = 7_000,
                durationMs = 1_478_000,
                reciterName = "Muhammad Siddiq Al-Minshawi",
                speedLabel = if (repeatOn) "1.25×" else null,
                repeatLabel = if (repeatOn) "Repeat 3×" else null,
                repeatShort = if (repeatOn) "3×" else null,
                onSeek = { seekedTo = it },
                onNextAyah = { next++ },
                onExpand = { expanded++ },
            )
        }
    }

    private fun bounds(description: String): Rect =
        composeRule.onNodeWithContentDescription(description).fetchSemanticsNode().boundsInRoot

    private val hasSlider = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)

    /**
     * [maxBarHeight]: one row, not the old three. Robolectric's font metrics run tall — a 14sp
     * line measures about 35dp whatever the text size — so the figure is relative. In this same
     * environment, with its 12dp margin, the old three-row bar measured 196dp and the compact
     * one 99dp: half the height, as on a device (about 130dp to 68dp).
     */
    private fun assertPhoneBar(maxBarHeight: Float) {
        listOf(
            str(R.string.cd_previous_ayah_audio),
            str(R.string.cd_next_ayah_audio),
            str(R.string.recitation_settings),
        ).forEach {
            composeRule.onNodeWithContentDescription(it)
                .assertTouchHeightIsEqualTo(48.dp)
                .assertTouchWidthIsEqualTo(48.dp)
        }
        // The one big control is a little wider than tall (#830): it morphs between a round
        // pill and a soft square, and a square footprint would make the pill a circle.
        composeRule.onNodeWithContentDescription(str(R.string.cd_pause))
            .assertTouchHeightIsEqualTo(NimazPlayPauseDefaults.Height)
            .assertTouchWidthIsEqualTo(NimazPlayPauseDefaults.Width)
        // One slim bar: the seek bar is in the sheet, not here.
        assertThat(composeRule.onAllNodes(hasSlider).fetchSemanticsNodes()).isEmpty()

        // A long name ends in "…" and the controls stay exactly where they were.
        val nextBefore = bounds(str(R.string.cd_next_ayah_audio))
        name = "Al-Mumtahanah, the Woman to be Examined, a very long name indeed"
        composeRule.waitForIdle()
        assertThat(bounds(str(R.string.cd_next_ayah_audio))).isEqualTo(nextBefore)
        val layouts = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(name, useUnmergedTree = true).fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        assertThat(layouts.single().lineCount).isEqualTo(1)
        // Cut short ("…") inside its own space, never running under the buttons.
        val title = composeRule.onNodeWithText(name, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertThat(title.right).isAtMost(bounds(str(R.string.cd_previous_ayah_audio)).left)

        val bar = composeRule.onNode(
            SemanticsMatcher("opens the controls") {
                it.config.getOrNull(SemanticsActions.OnClick)?.label ==
                    str(R.string.audio_open_controls)
            }
        )
        // About 68dp tall: one row, not three.
        val barHeightDp = with(composeRule.density) {
            bar.fetchSemanticsNode().boundsInRoot.height.toDp()
        }
        println("Q15 compact bar height: $barHeightDp")
        assertThat(barHeightDp.value).isLessThan(maxBarHeight)

        // Tapping the bar opens the recitation sheet.
        bar.performSemanticsAction(SemanticsActions.OnClick)
        assertThat(expanded).isEqualTo(1)
    }

    @Test
    @Config(qualifiers = "w360dp-h740dp", fontScale = 1.3f)
    fun `phone 360dp at 130 percent text is one slim bar with 48dp controls that never move`() {
        renderBar()
        assertPhoneBar(maxBarHeight = 96f)
    }


    @Test
    @Config(qualifiers = "w411dp-h891dp", fontScale = 1.3f)
    fun `phone 411dp at 130 percent text is one slim bar with 48dp controls that never move`() {
        renderBar()
        assertPhoneBar(maxBarHeight = 96f)
    }

    @Test
    @Config(qualifiers = "w360dp-h740dp")
    fun `a dot on settings says repeat or speed is on`() {
        renderBar(repeatOn = true)

        composeRule.onNodeWithContentDescription(str(R.string.recitation_settings_active))
            .assertTouchHeightIsEqualTo(48.dp)
        composeRule.onNodeWithContentDescription("Repeat 3×").assertExists()
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp")
    fun `tablet is one centred row of at most 900dp with the seek bar on its own row`() {
        renderBar(repeatOn = true)

        val sliderNode = composeRule.onAllNodes(hasSlider).fetchSemanticsNodes().single()
        val slider = sliderNode.boundsInRoot
        val play = bounds(str(R.string.cd_pause))
        val settings = bounds(str(R.string.recitation_settings))
        with(composeRule.density) {
            // The seek bar runs most of the card's width, beneath the controls.
            assertThat(slider.width.toDp().value).isGreaterThan(600f)
            assertThat(slider.top).isAtLeast(play.bottom)
            // The card is at most 900dp, centred in the 1280dp window.
            val cardRight = settings.right
            assertThat((cardRight - slider.left).toDp().value).isAtMost(900f)
        }
        // The transport sits in the middle of the window.
        val windowCentre = composeRule.onRoot().fetchSemanticsNode().boundsInRoot.center.x
        assertThat(kotlin.math.abs(play.center.x - windowCentre))
            .isLessThan(with(composeRule.density) { 24.dp.toPx() })
        composeRule.onNodeWithText("Muhammad Siddiq Al-Minshawi").assertExists()
        composeRule.onNodeWithText("Ayah 2 / 118 · Juz 18 · p. 342").assertExists()
    }

    @Test
    @Config(qualifiers = "w360dp-h740dp", fontScale = 1.3f)
    fun `the recitation sheet opens with the seek bar, the clocks and the transport`() {
        composeRule.setThemedContent {
            RecitationSheet(
                reciterName = "Mishary Rashid Alafasy",
                repeat = RecitationRepeat.Off,
                speed = RecitationSpeed.NORMAL,
                followAlong = true,
                ayahCount = 118,
                onOpenReciters = {},
                onRepeatChange = {},
                onSpeedChange = {},
                onFollowAlongChange = {},
                onStop = {},
                onDismiss = {},
                nowPlaying = RecitationNowPlaying(
                    title = "Al-Muminun",
                    subtitle = "Ayah 2 / 118 · Juz 18 · p. 342",
                    isPlaying = true,
                    isBusy = false,
                    positionMs = 7_000,
                    durationMs = 1_478_000,
                    onPlayPause = {},
                    onPrevious = {},
                    onNext = { next++ },
                    onSeek = { seekedTo = it },
                ),
            )
        }

        composeRule.onNodeWithText("Al-Muminun").assertExists()
        composeRule.onNodeWithText("0:07").assertExists()
        composeRule.onNodeWithText("-24:31").assertExists()
        assertThat(composeRule.onAllNodes(hasSlider).fetchSemanticsNodes()).hasSize(1)
        composeRule.onNodeWithContentDescription(str(R.string.cd_next_ayah_audio))
            .assertTouchHeightIsEqualTo(48.dp)
            .performClick()
        assertThat(next).isEqualTo(1)
    }
}
