package com.arshadshah.nimaz.presentation.components.atoms

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.sp
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The String [ArabicText] delegates to the [AnnotatedString] one (#742). These pin the style
 * each overload lays out with, so the delegation is held to the String overload's old result —
 * including that a supplied `style` replaces `size`, `fontWeight` and `textAlign` outright.
 */
@RunWith(RobolectricTestRunner::class)
class ArabicTextOverloadParityTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private fun laidOutStyle(text: String): TextStyle {
        val results = mutableListOf<TextLayoutResult>()
        val action = composeRule.onNodeWithText(text).fetchSemanticsNode()
            .config.getOrNull(SemanticsActions.GetTextLayoutResult)
        checkNotNull(action).action!!.invoke(results)
        return results.single().layoutInput.style
    }

    @Test
    fun `without a style both overloads build the Amiri style from size, weight and alignment`() {
        composeRule.setThemedContent {
            ArabicText(
                text = "plain",
                size = ArabicTextSize.LARGE,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Start,
            )
            ArabicText(
                text = AnnotatedString("annotated"),
                size = ArabicTextSize.LARGE,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Start,
            )
        }
        listOf("plain", "annotated").forEach { text ->
            val style = laidOutStyle(text)
            assertThat(style.fontSize).isEqualTo(ArabicTextSize.LARGE.fontSize)
            assertThat(style.lineHeight).isEqualTo(ArabicTextSize.LARGE.lineHeight)
            assertThat(style.fontWeight).isEqualTo(FontWeight.Bold)
            assertThat(style.textAlign).isEqualTo(TextAlign.Start)
            assertThat(style.textDirection).isEqualTo(TextDirection.Rtl)
        }
    }

    @Test
    fun `a supplied style replaces size, weight and alignment in both overloads`() {
        val supplied = TextStyle(fontSize = 13.sp)
        composeRule.setThemedContent {
            ArabicText(
                text = "plain-styled",
                size = ArabicTextSize.DISPLAY,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Start,
                style = supplied,
            )
            ArabicText(
                text = AnnotatedString("annotated-styled"),
                size = ArabicTextSize.DISPLAY,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Start,
                style = supplied,
            )
        }
        listOf("plain-styled", "annotated-styled").forEach { text ->
            val style = laidOutStyle(text)
            assertThat(style.fontSize).isEqualTo(13.sp)
            assertThat(style.fontWeight).isNotEqualTo(FontWeight.Bold)
            assertThat(style.textAlign).isNotEqualTo(TextAlign.Start)
        }
    }
}
