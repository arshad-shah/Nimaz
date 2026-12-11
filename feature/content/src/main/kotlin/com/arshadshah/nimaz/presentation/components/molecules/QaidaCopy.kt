package com.arshadshah.nimaz.presentation.components.molecules

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.arshadshah.nimaz.domain.model.QaidaLesson
import com.arshadshah.nimaz.domain.model.QaidaLine
import com.arshadshah.nimaz.domain.model.QaidaMark
import com.arshadshah.nimaz.feature.content.R

/**
 * The Qaida's words in the reader's language.
 *
 * The content ships lesson titles and line instructions in English only, and its tables have no
 * translation mechanism (nimaz-data `docs/QAIDA_AUDIT_AND_AUDIO.md`, "Translations"). So they are
 * app strings here, keyed by the **stable ids** the content uses — a lesson's id, a line's id —
 * in `qaida_journey.xml` and its five translations. An id the table does not know (content added
 * after this build) falls back to the data's own English, so a new lesson still reads.
 */
object QaidaCopy {

    @StringRes
    fun lessonTitleRes(lessonId: Int): Int? = when (lessonId) {
        1 -> R.string.qaida_lesson_title_1
        2 -> R.string.qaida_lesson_title_2
        3 -> R.string.qaida_lesson_title_3
        4 -> R.string.qaida_lesson_title_4
        5 -> R.string.qaida_lesson_title_5
        6 -> R.string.qaida_lesson_title_6
        7 -> R.string.qaida_lesson_title_7
        8 -> R.string.qaida_lesson_title_8
        9 -> R.string.qaida_lesson_title_9
        10 -> R.string.qaida_lesson_title_10
        11 -> R.string.qaida_lesson_title_11
        12 -> R.string.qaida_lesson_title_12
        13 -> R.string.qaida_lesson_title_13
        14 -> R.string.qaida_lesson_title_14
        15 -> R.string.qaida_lesson_title_15
        16 -> R.string.qaida_lesson_title_16
        17 -> R.string.qaida_lesson_title_17
        else -> null
    }

    /** Line ids are stable in the content (data-v11 adds lines 238–270 after the old ones). */
    @StringRes
    fun lineInstructionRes(lineId: Int): Int? = when (lineId) {
        106 -> R.string.qaida_line_106
        111 -> R.string.qaida_line_111
        184 -> R.string.qaida_line_184
        195 -> R.string.qaida_line_195
        196 -> R.string.qaida_line_196
        203 -> R.string.qaida_line_203
        204 -> R.string.qaida_line_204
        208 -> R.string.qaida_line_208
        211 -> R.string.qaida_line_211
        214 -> R.string.qaida_line_214
        217 -> R.string.qaida_line_217
        220 -> R.string.qaida_line_220
        223 -> R.string.qaida_line_223
        231 -> R.string.qaida_line_231
        238 -> R.string.qaida_line_238
        261 -> R.string.qaida_line_261
        268 -> R.string.qaida_line_268
        269 -> R.string.qaida_line_269
        270 -> R.string.qaida_line_270
        else -> null
    }

    @StringRes
    fun markNameRes(mark: QaidaMark): Int = when (mark) {
        QaidaMark.FATHA -> R.string.qaida_mark_fatha
        QaidaMark.KASRA -> R.string.qaida_mark_kasra
        QaidaMark.DAMMA -> R.string.qaida_mark_damma
        QaidaMark.FATHATAYN -> R.string.qaida_mark_fathatayn
        QaidaMark.KASRATAYN -> R.string.qaida_mark_kasratayn
        QaidaMark.DAMMATAYN -> R.string.qaida_mark_dammatayn
        QaidaMark.STANDING_FATHA -> R.string.qaida_mark_standing_fatha
        QaidaMark.STANDING_KASRA -> R.string.qaida_mark_standing_kasra
        QaidaMark.INVERTED_DAMMA -> R.string.qaida_mark_inverted_damma
        QaidaMark.MADD -> R.string.qaida_mark_madd
        QaidaMark.LEEN -> R.string.qaida_mark_leen
        QaidaMark.SUKOON -> R.string.qaida_mark_sukoon
        QaidaMark.SHADDA -> R.string.qaida_mark_shadda
    }

    /** The short sound a vowel mark makes, shown in the colour key; null for the others. */
    @StringRes
    fun markSoundRes(mark: QaidaMark): Int? = when (mark) {
        QaidaMark.FATHA -> R.string.qaida_mark_sound_a
        QaidaMark.KASRA -> R.string.qaida_mark_sound_i
        QaidaMark.DAMMA -> R.string.qaida_mark_sound_u
        QaidaMark.FATHATAYN -> R.string.qaida_mark_sound_an
        QaidaMark.KASRATAYN -> R.string.qaida_mark_sound_in
        QaidaMark.DAMMATAYN -> R.string.qaida_mark_sound_un
        QaidaMark.STANDING_FATHA -> R.string.qaida_mark_sound_aa
        QaidaMark.STANDING_KASRA -> R.string.qaida_mark_sound_ee
        QaidaMark.INVERTED_DAMMA -> R.string.qaida_mark_sound_oo
        else -> null
    }

    /**
     * A sample of the mark on a dotted circle (U+25CC), the way printed qaidas show a mark on its
     * own; the highlight group makes [com.arshadshah.nimaz.presentation.components.atoms.HarakatArabicText]
     * colour it. Madd and leen are shown on a real syllable, since they are letters.
     */
    fun markSample(mark: QaidaMark): Pair<String, String> = when (mark) {
        QaidaMark.FATHA -> "◌َ" to "fatha"
        QaidaMark.KASRA -> "◌ِ" to "kasra"
        QaidaMark.DAMMA -> "◌ُ" to "damma"
        QaidaMark.FATHATAYN -> "◌ً" to "tanween_fath"
        QaidaMark.KASRATAYN -> "◌ٍ" to "tanween_kasr"
        QaidaMark.DAMMATAYN -> "◌ٌ" to "tanween_damm"
        QaidaMark.STANDING_FATHA -> "◌ٰ" to "standing_fatha"
        QaidaMark.STANDING_KASRA -> "◌ٖ" to "standing_kasra"
        QaidaMark.INVERTED_DAMMA -> "◌ٗ" to "inverted_damma"
        QaidaMark.MADD -> "بَا" to "madd"
        QaidaMark.LEEN -> "بَوْ" to "leen"
        QaidaMark.SUKOON -> "◌ْ" to "sukoon"
        QaidaMark.SHADDA -> "◌ّ" to "shadda"
    }
}

/** A lesson's title in the reader's language, or the data's English for a lesson this build does not know. */
@Composable
fun qaidaLessonTitle(lesson: QaidaLesson): String =
    QaidaCopy.lessonTitleRes(lesson.id)?.let { stringResource(it) } ?: lesson.titleEnglish

/** A line's instruction in the reader's language, the data's English as a fallback, or null. */
@Composable
fun qaidaLineInstruction(line: QaidaLine): String? =
    QaidaCopy.lineInstructionRes(line.id)?.let { stringResource(it) }
        ?: line.instructionEnglish?.takeIf { it.isNotBlank() }
