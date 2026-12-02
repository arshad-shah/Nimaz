package com.arshadshah.nimaz.presentation.components.organisms

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.domain.model.MakhrajArea
import com.arshadshah.nimaz.domain.model.QaidaCell
import com.arshadshah.nimaz.domain.model.QaidaLetter
import com.arshadshah.nimaz.domain.model.TokenType
import com.arshadshah.nimaz.feature.content.R
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** One sound, big: what it says, its letter, and the controls a child needs. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h1200dp")
class QaidaCellSheetTest {
    @get:Rule val rule = createComponentComposeRule()
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val cell = QaidaCell(1, 1, 4, 1, "تَ", "ta", TokenType.HARAKAH, "k", "", "fatha", 3, "A note")
    private val taa = QaidaLetter(3, "ت", "تاء", "taa", "ت", "تـ", "ـتـ", "ـت", true, MakhrajArea.LISAN, "Tip", null, "taa", "", 3)
    private val calls = mutableListOf<String>()

    private fun show(letter: QaidaLetter? = taa, audio: Boolean = false, playing: Boolean = false, first: Boolean = false, last: Boolean = false) =
        rule.setThemedContent {
            QaidaCellSheet(
                cell = cell, letter = letter, showTransliteration = true, audioReady = audio, isPlaying = playing,
                isRead = false, hasPrevious = !first, hasNext = !last,
                onPrevious = { calls += "previous" }, onNext = { calls += "next" }, onPlay = { calls += "play" },
                onStop = { calls += "stop" }, onReadIt = { calls += "read" }, onOpenLetter = { calls += "letter:${it.id}" },
            )
        }

    @Test fun `shows the sound, its letter and where it is said, and counts it`() {
        show()
        rule.onNodeWithText("ta").assertExists()
        rule.onNodeWithText("A note").assertExists()
        rule.onNodeWithText(context.getString(com.arshadshah.nimaz.core.ui.R.string.qaida_made_with_format,
            context.getString(com.arshadshah.nimaz.core.ui.R.string.makhraj_lisan))).assertExists()
        rule.onNodeWithText(context.getString(R.string.qaida_letter_chip, "taa")).performClick()
        rule.onNodeWithText(context.getString(R.string.qaida_i_read_it)).performClick()
        assertThat(calls).containsExactly("letter:3", "read").inOrder()
    }

    @Test fun `a word with no letter shows no letter link`() {
        show(letter = null)
        rule.onNodeWithText(context.getString(R.string.qaida_letter_chip, "taa")).assertDoesNotExist()
    }

    @Test fun `the speaker appears only with recordings, and stops while playing`() {
        show(audio = true, playing = true)
        rule.onNodeWithContentDescription(context.getString(R.string.qaida_stop_sound)).performClick()
        assertThat(calls).containsExactly("stop")
    }

    @Test fun `the speaker plays when recordings exist`() {
        show(audio = true)
        rule.onNodeWithContentDescription(context.getString(R.string.qaida_play_sound)).performClick()
        rule.onNodeWithContentDescription(context.getString(R.string.qaida_next_sound)).performClick()
        rule.onNodeWithContentDescription(context.getString(R.string.qaida_previous_sound)).performClick()
        assertThat(calls).containsExactly("play", "next", "previous").inOrder()
    }

    @Test fun `no recordings, no speaker, and the ends of the lesson stop the arrows`() {
        show(first = true, last = true)
        rule.onNodeWithContentDescription(context.getString(R.string.qaida_play_sound)).assertDoesNotExist()
        rule.onNodeWithContentDescription(context.getString(R.string.qaida_previous_sound)).assertIsNotEnabled()
        rule.onNodeWithContentDescription(context.getString(R.string.qaida_next_sound)).assertIsNotEnabled()
    }
}
