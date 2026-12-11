package com.arshadshah.nimaz.presentation.screens.qaida

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.presentation.components.molecules.QaidaCopy
import com.google.common.truth.Truth.assertThat
import java.util.Locale
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The Qaida's lesson titles and line instructions are English-only in the content, so the app
 * carries them, keyed by the content's stable ids. Every lesson of data-v11 and every line with
 * an instruction has a string, in every shipped language, and an id this build does not know has
 * none (the screen then shows the data's English).
 */
@RunWith(RobolectricTestRunner::class)
class QaidaCopyTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    /** The ids of every `qaida_lines` row with an `instruction_english` in data-v11. */
    private val instructedLines = listOf(106, 111, 184, 195, 196, 203, 204, 208, 211, 214, 217, 220, 223, 231, 238, 261, 268, 269, 270)

    private fun inLocale(tag: String): Context =
        context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) })

    @Test
    fun `all seventeen lessons and every instructed line have a string, unknown ids none`() {
        val titles = (1..17).map { QaidaCopy.lessonTitleRes(it) }
        assertThat(titles).doesNotContain(null)
        assertThat(titles.toSet()).hasSize(17)
        assertThat(QaidaCopy.lessonTitleRes(18)).isNull()
        assertThat(QaidaCopy.lessonTitleRes(0)).isNull()
        val lines = instructedLines.map { QaidaCopy.lineInstructionRes(it) }
        assertThat(lines).doesNotContain(null)
        assertThat(lines.toSet()).hasSize(instructedLines.size)
        assertThat(QaidaCopy.lineInstructionRes(107)).isNull()
    }

    @Test
    fun `each shipped language has its own words for them`() {
        val english = inLocale("en")
        listOf("de", "fr", "in", "ms", "tr").forEach { tag ->
            val local = inLocale(tag)
            // Lesson 4 and line 106 read differently from English in every language.
            assertThat(local.getString(QaidaCopy.lessonTitleRes(4)!!)).isNotEqualTo(english.getString(QaidaCopy.lessonTitleRes(4)!!))
            assertThat(local.getString(QaidaCopy.lineInstructionRes(106)!!)).isNotEqualTo(english.getString(QaidaCopy.lineInstructionRes(106)!!))
        }
    }
}
