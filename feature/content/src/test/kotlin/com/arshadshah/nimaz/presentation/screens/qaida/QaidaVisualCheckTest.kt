package com.arshadshah.nimaz.presentation.screens.qaida

import com.arshadshah.nimaz.domain.model.QaidaLearningSettings
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.arshadshah.nimaz.presentation.components.atoms.NimazPatternBackground
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.Gravity
import android.view.WindowManager
import android.graphics.Paint
import android.graphics.Color
import android.view.inspector.WindowInspector
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.*
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import com.arshadshah.nimaz.presentation.viewmodel.content.*
import com.arshadshah.nimaz.domain.model.QaidaAudioState
import com.arshadshah.nimaz.domain.model.*
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h900dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
/** Native previews of every Qaida destination and important state, in both app themes. */
class QaidaVisualCheckTest(private val screen: String, private val theme: ThemeMode, private val locale: String) {
    companion object {
        /** Every flow in six languages and both themes, plus the small phone at 130% text and a tablet, in English. */
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}-{1}-{2}")
        fun screens(): List<Array<Any>> = listOf(
            "journey", "journey-done", "settings", "reset", "lesson", "lesson-read", "cell", "cell-audio",
            "letter-card", "celebration", "celebration-review", "review-tomorrow", "locked", "loading",
            "downloading", "audio-error", "letters", "letter-detail",
        ).flatMap { name -> listOf("en", "tr", "id", "ms", "fr", "de").flatMap { locale ->
            listOf(ThemeMode.LIGHT, ThemeMode.DARK).map { arrayOf<Any>(name, it, locale) }
        } } + listOf("journey", "lesson", "cell", "celebration").map { arrayOf<Any>("$it@small", ThemeMode.LIGHT, "en") } +
            listOf("tablet").flatMap { name -> listOf(ThemeMode.LIGHT, ThemeMode.DARK).map { arrayOf<Any>(name, it, "en") } }
    }

    @get:Rule val rule = createComponentComposeRule()
    private var root: View? = null
    private val lesson = QaidaLessonContent(
        lesson = qaidaLesson(4, "Harakat (Short Vowels)"),
        lines = listOf(2, 3, 20).mapIndexed { index, letterId ->
            val letter = previewLetters().first { it.id == letterId }
            QaidaLineContent(
                QaidaLine(100 + index, 4, index + 1, LineType.PRACTICE, null, null, index + 1),
                listOf("\u064F" to "u" to "damma", "\u0650" to "i" to "kasra", "\u064E" to "a" to "fatha").mapIndexed { n, (mark, group) ->
                    val sound = mapOf(2 to "b", 3 to "t", 20 to "f").getValue(letterId)
                    qaidaCell(id = (index + 1) * 10 + n, lineId = 100 + index, lessonId = 4, textArabic = letter.letterArabic + mark.first,
                        transliteration = sound + mark.second, highlightGroup = group, letterId = letter.id)
                },
            )
        },
    )
    private val preferences = MutableStateFlow(QaidaLearningSettings())
    private val titles = listOf("The Letters", "Joined Letters", "Disjoined Letters", "Harakat (Short Vowels)", "Tanween", "Harakat & Tanween Drills", "Standing Harakat", "Madd & Leen Letters", "Madd, Leen & Tanween Drills", "Sukoon (Jazm)", "Sukoon Drills", "Shadda (Tashdeed)", "Shadda Drills", "Shadda with Sukoon", "Words with Two Shaddas", "Madd, Shadda & Sukoon Together", "Comprehensive Revision")
    private val inProgress = qaidaCourse(titles.mapIndexed { index, title ->
        qaidaLessonState(index + 1, title, if (index < 3) LessonStatus.COMPLETED else if (index == 3) LessonStatus.IN_PROGRESS else LessonStatus.LOCKED,
            if (index == 0) 3 else if (index < 3) 2 else 0, if (index < 3) 20 else if (index == 3) 4 else 0, if (index <= 3) 20 else 0)
    }, 3, 7, 4)
    private val h = QaidaScreenHarness(initialContent = lesson, initialCourse = inProgress).apply {
        letters.value = previewLetters()
    }
    private val vm = h.viewModel
    @Composable
    private fun PreviewTheme(content: @Composable () -> Unit) {
        NimazTheme(themeMode = theme) { NimazPatternBackground(Modifier.fillMaxSize()) { content() } }
    }
    private fun capture() {
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
        rule.runOnIdle {
            val view = root!!.rootView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            view.draw(canvas)
            // Sheets and confirmation dialogs have their own Android window.
            WindowInspector.getGlobalWindowViews().filter { it !== view && it.isShown }.forEach { overlay ->
                val location = IntArray(2)
                overlay.getLocationOnScreen(location)
                val params = overlay.layoutParams as? WindowManager.LayoutParams
                if (params != null && params.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND != 0) {
                    canvas.drawRect(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat(),
                        Paint().apply { color = Color.BLACK; alpha = (params.dimAmount * 255).toInt() })
                }
                // Robolectric does not position separate windows using WindowManager gravity.
                val x = if (params != null && params.gravity and Gravity.HORIZONTAL_GRAVITY_MASK == Gravity.CENTER_HORIZONTAL)
                    (view.width - overlay.width) / 2f else location[0].toFloat()
                val y = if (params != null && params.gravity and Gravity.VERTICAL_GRAVITY_MASK == Gravity.CENTER_VERTICAL)
                    (view.height - overlay.height) / 2f else location[1].toFloat()
                canvas.save()
                canvas.translate(x, y)
                overlay.draw(canvas)
                canvas.restore()
            }
            val directory = File(System.getenv("QAIDA_PREVIEW_DIR") ?: "build/qaida-previews")
            directory.mkdirs()
            val suffix = (if (locale == "en") "" else "-$locale") + (if (theme == ThemeMode.DARK) "-dark" else "")
            bitmap.captureRoboImage(
                file = File(directory, "$screen$suffix.png"),
                roborazziOptions = RoborazziOptions(
                    taskType = RoborazziTaskType.Record,
                    captureType = RoborazziOptions.CaptureType.Screenshot(),
                ),
            )
            check(bitmap.width > 0 && bitmap.height > 0)
            bitmap.recycle()
        }
    }
    private fun local(text: String): String {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val english = context.createConfigurationContext(android.content.res.Configuration(context.resources.configuration).apply {
            setLocale(java.util.Locale.ENGLISH)
        })
        val fields = com.arshadshah.nimaz.feature.content.R.string::class.java.fields.toList() +
            com.arshadshah.nimaz.core.ui.R.string::class.java.fields.toList()
        val id = fields.firstOrNull { runCatching { english.getString(it.getInt(null)) == text }.getOrDefault(false) }?.getInt(null)
        return if (id == null) text else context.getString(id)
    }
    private fun tap(text: String) = rule.onNodeWithText(local(text)).performClick()
    private fun home() {
        rule.setContent { root = LocalView.current; PreviewTheme { QaidaHomeScreen({}, {}, {}, vm) } }
    }
    private fun reader() {
        rule.setContent { root = LocalView.current; PreviewTheme { QaidaReaderScreen(4, {}, vm) } }
    }
    @Test fun render() {
        val small = screen.endsWith("@small")
        val flow = screen.removeSuffix("@small")
        val size = when {
            flow == "tablet" -> "w1280dp-h800dp"
            small -> "w360dp-h740dp"
            else -> "w411dp-h900dp"
        }
        org.robolectric.RuntimeEnvironment.setQualifiers("$locale-$size-mdpi")
        if (small) org.robolectric.RuntimeEnvironment.setFontScale(1.3f)
        when (flow) {
            "journey", "journey-done", "settings", "reset", "tablet" -> {
                if (flow == "journey-done") h.course.value = qaidaCourse(titles.mapIndexed { index, title ->
                    qaidaLessonState(index + 1, title, LessonStatus.COMPLETED, if (index % 3 == 0) 2 else 3, 20, 20)
                }, 17, 46, null)
                home()
                if (flow == "settings" || flow == "reset") {
                    rule.onNodeWithContentDescription(local("Qaida settings")).performClick()
                    if (flow == "reset") tap("Reset journey")
                }
            }
            "letters", "letter-detail" -> {
                rule.setContent { root = LocalView.current; PreviewTheme { QaidaLettersScreen({}, vm) } }
                if (flow == "letter-detail") rule.onNodeWithText("ب").performClick()
            }
            else -> {
                when (flow) {
                    "loading" -> h.content.value = null
                    "lesson-read" -> h.completed.value = setOf(10, 11, 12, 20)
                    "cell-audio" -> h.download.value = QaidaDownloadState(ready = true)
                    "downloading" -> h.download.value = QaidaDownloadState(loading = true, completed = 4, total = 9)
                    "audio-error" -> h.download.value = QaidaDownloadState(failed = true)
                    "celebration" -> h.celebration.value = QaidaCelebration(4, 2, 87, 5, reviewed = false)
                    "celebration-review" -> h.celebration.value = QaidaCelebration(4, 3, 87, 5, reviewed = true)
                    "review-tomorrow" -> {
                        h.completed.value = lesson.lines.flatMap { l -> l.cells.map { it.id } }.toSet()
                        h.review.value = com.arshadshah.nimaz.domain.usecase.QaidaLessonReview(0, 5, open = false, earned = false)
                    }
                    "locked" -> h.course.value = inProgress.copy(lessons = inProgress.lessons.map {
                        if (it.lesson.id == 4) it.copy(status = LessonStatus.LOCKED) else it
                    })
                }
                reader()
                when (flow) {
                    "cell", "cell-audio", "letter-card" -> {
                        rule.onNodeWithText(lesson.lines[1].cells[2].transliteration).performClick()
                        if (flow == "letter-card") rule.onNodeWithText(local("Letter: %1\$s").format("taa"), substring = true).performClick()
                    }
                }
            }
        }
        capture()
    }

    private fun previewLetters(): List<QaidaLetter> = listOf(
        QaidaLetter(id = 1, letterArabic = "ا", nameArabic = "أَلِف", nameTransliteration = "alif", isolatedForm = "ا", initialForm = null, medialForm = null, finalForm = "ـا", isConnecting = false, makhrajArea = MakhrajArea.JAWF, makhrajDetail = "Jawf (the empty space of the mouth and throat); a carrier/elongation with no fixed contact point.", phoneticHint = "like the long 'a' in 'father' (when used for elongation)", audioKey = "letter_alif", audioPath = "", displayOrder = 1),
        QaidaLetter(id = 2, letterArabic = "ب", nameArabic = "بَاء", nameTransliteration = "baa", isolatedForm = "ب", initialForm = "بـ", medialForm = "ـبـ", finalForm = "ـب", isConnecting = true, makhrajArea = MakhrajArea.SHAFATAIN, makhrajDetail = "The inner part of both lips pressed together.", phoneticHint = "like 'b' in 'book'", audioKey = "letter_ba", audioPath = "", displayOrder = 2),
        QaidaLetter(id = 3, letterArabic = "ت", nameArabic = "تَاء", nameTransliteration = "taa", isolatedForm = "ت", initialForm = "تـ", medialForm = "ـتـ", finalForm = "ـت", isConnecting = true, makhrajArea = MakhrajArea.LISAN, makhrajDetail = "Tip of the tongue against the roots (gums) of the upper front teeth.", phoneticHint = "like 't' in 'table'", audioKey = "letter_ta", audioPath = "", displayOrder = 3),
        QaidaLetter(id = 4, letterArabic = "ث", nameArabic = "ثَاء", nameTransliteration = "thaa", isolatedForm = "ث", initialForm = "ثـ", medialForm = "ـثـ", finalForm = "ـث", isConnecting = true, makhrajArea = MakhrajArea.LISAN, makhrajDetail = "Tip of the tongue lightly touching the edges of the upper front teeth.", phoneticHint = "like 'th' in 'think'", audioKey = "letter_tha", audioPath = "", displayOrder = 4),
        QaidaLetter(id = 5, letterArabic = "ج", nameArabic = "جِيم", nameTransliteration = "jeem", isolatedForm = "ج", initialForm = "جـ", medialForm = "ـجـ", finalForm = "ـج", isConnecting = true, makhrajArea = MakhrajArea.LISAN, makhrajDetail = "Middle of the tongue against the roof of the mouth (hard palate).", phoneticHint = "like 'j' in 'jam'", audioKey = "letter_jim", audioPath = "", displayOrder = 5),
        QaidaLetter(id = 6, letterArabic = "ح", nameArabic = "حَاء", nameTransliteration = "Haa", isolatedForm = "ح", initialForm = "حـ", medialForm = "ـحـ", finalForm = "ـح", isConnecting = true, makhrajArea = MakhrajArea.HALQ, makhrajDetail = "Middle of the throat (heavy, whispered).", phoneticHint = "a deep, breathy 'h' from the middle of the throat (no English equivalent)", audioKey = "letter_hha", audioPath = "", displayOrder = 6),
        QaidaLetter(id = 7, letterArabic = "خ", nameArabic = "خَاء", nameTransliteration = "khaa", isolatedForm = "خ", initialForm = "خـ", medialForm = "ـخـ", finalForm = "ـخ", isConnecting = true, makhrajArea = MakhrajArea.HALQ, makhrajDetail = "Nearest (upper) part of the throat.", phoneticHint = "like 'ch' in the Scottish 'loch'", audioKey = "letter_kha", audioPath = "", displayOrder = 7),
        QaidaLetter(id = 8, letterArabic = "د", nameArabic = "دَال", nameTransliteration = "daal", isolatedForm = "د", initialForm = null, medialForm = null, finalForm = "ـد", isConnecting = false, makhrajArea = MakhrajArea.LISAN, makhrajDetail = "Tip of the tongue against the roots of the upper front teeth.", phoneticHint = "like 'd' in 'door'", audioKey = "letter_dal", audioPath = "", displayOrder = 8),
        QaidaLetter(id = 9, letterArabic = "ذ", nameArabic = "ذَال", nameTransliteration = "dhaal", isolatedForm = "ذ", initialForm = null, medialForm = null, finalForm = "ـذ", isConnecting = false, makhrajArea = MakhrajArea.LISAN, makhrajDetail = "Tip of the tongue lightly touching the edges of the upper front teeth.", phoneticHint = "like 'th' in 'this'", audioKey = "letter_dhal", audioPath = "", displayOrder = 9),
        QaidaLetter(id = 10, letterArabic = "ر", nameArabic = "رَاء", nameTransliteration = "raa", isolatedForm = "ر", initialForm = null, medialForm = null, finalForm = "ـر", isConnecting = false, makhrajArea = MakhrajArea.LISAN, makhrajDetail = "Tip of the tongue (slightly back) against the gum, with a light trill.", phoneticHint = "a lightly rolled 'r'", audioKey = "letter_ra", audioPath = "", displayOrder = 10),
        QaidaLetter(id = 11, letterArabic = "ز", nameArabic = "زَاي", nameTransliteration = "zaay", isolatedForm = "ز", initialForm = null, medialForm = null, finalForm = "ـز", isConnecting = false, makhrajArea = MakhrajArea.LISAN, makhrajDetail = "Tip of the tongue near the back of the lower front teeth.", phoneticHint = "like 'z' in 'zebra'", audioKey = "letter_za", audioPath = "", displayOrder = 11),
        QaidaLetter(id = 12, letterArabic = "س", nameArabic = "سِين", nameTransliteration = "seen", isolatedForm = "س", initialForm = "سـ", medialForm = "ـسـ", finalForm = "ـس", isConnecting = true, makhrajArea = MakhrajArea.LISAN, makhrajDetail = "Tip of the tongue near the back of the lower front teeth.", phoneticHint = "like 's' in 'sun'", audioKey = "letter_sin", audioPath = "", displayOrder = 12),
        QaidaLetter(id = 13, letterArabic = "ش", nameArabic = "شِين", nameTransliteration = "sheen", isolatedForm = "ش", initialForm = "شـ", medialForm = "ـشـ", finalForm = "ـش", isConnecting = true, makhrajArea = MakhrajArea.LISAN, makhrajDetail = "Middle of the tongue against the hard palate, with air spread.", phoneticHint = "like 'sh' in 'ship'", audioKey = "letter_shin", audioPath = "", displayOrder = 13),
        QaidaLetter(id = 14, letterArabic = "ص", nameArabic = "صَاد", nameTransliteration = "Saad", isolatedForm = "ص", initialForm = "صـ", medialForm = "ـصـ", finalForm = "ـص", isConnecting = true, makhrajArea = MakhrajArea.LISAN, makhrajDetail = "Tip of the tongue near the back of the lower front teeth (heavy/emphatic).", phoneticHint = "a heavy, emphatic 's'", audioKey = "letter_sad", audioPath = "", displayOrder = 14),
        QaidaLetter(id = 15, letterArabic = "ض", nameArabic = "ضَاد", nameTransliteration = "Daad", isolatedForm = "ض", initialForm = "ضـ", medialForm = "ـضـ", finalForm = "ـض", isConnecting = true, makhrajArea = MakhrajArea.LISAN, makhrajDetail = "One or both sides of the tongue against the upper molars (unique to Arabic).", phoneticHint = "a heavy, emphatic 'd'", audioKey = "letter_dad", audioPath = "", displayOrder = 15),
        QaidaLetter(id = 16, letterArabic = "ط", nameArabic = "طَاء", nameTransliteration = "Taa", isolatedForm = "ط", initialForm = "طـ", medialForm = "ـطـ", finalForm = "ـط", isConnecting = true, makhrajArea = MakhrajArea.LISAN, makhrajDetail = "Tip of the tongue against the roots of the upper front teeth (heavy/emphatic).", phoneticHint = "a heavy, emphatic 't'", audioKey = "letter_tta", audioPath = "", displayOrder = 16),
        QaidaLetter(id = 17, letterArabic = "ظ", nameArabic = "ظَاء", nameTransliteration = "Zaa", isolatedForm = "ظ", initialForm = "ظـ", medialForm = "ـظـ", finalForm = "ـظ", isConnecting = true, makhrajArea = MakhrajArea.LISAN, makhrajDetail = "Tip of the tongue lightly touching the edges of the upper front teeth (heavy/emphatic).", phoneticHint = "a heavy, emphatic 'th'/'dh'", audioKey = "letter_zha", audioPath = "", displayOrder = 17),
        QaidaLetter(id = 18, letterArabic = "ع", nameArabic = "عَيْن", nameTransliteration = "ayn", isolatedForm = "ع", initialForm = "عـ", medialForm = "ـعـ", finalForm = "ـع", isConnecting = true, makhrajArea = MakhrajArea.HALQ, makhrajDetail = "Middle of the throat.", phoneticHint = "a deep throat sound made by tightening the middle of the throat (no English equivalent)", audioKey = "letter_ain", audioPath = "", displayOrder = 18),
        QaidaLetter(id = 19, letterArabic = "غ", nameArabic = "غَيْن", nameTransliteration = "ghayn", isolatedForm = "غ", initialForm = "غـ", medialForm = "ـغـ", finalForm = "ـغ", isConnecting = true, makhrajArea = MakhrajArea.HALQ, makhrajDetail = "Nearest (upper) part of the throat.", phoneticHint = "like a gargled French 'r'", audioKey = "letter_ghain", audioPath = "", displayOrder = 19),
        QaidaLetter(id = 20, letterArabic = "ف", nameArabic = "فَاء", nameTransliteration = "faa", isolatedForm = "ف", initialForm = "فـ", medialForm = "ـفـ", finalForm = "ـف", isConnecting = true, makhrajArea = MakhrajArea.SHAFATAIN, makhrajDetail = "Inner edge of the upper front teeth against the inside of the lower lip.", phoneticHint = "like 'f' in 'fish'", audioKey = "letter_fa", audioPath = "", displayOrder = 20),
        QaidaLetter(id = 21, letterArabic = "ق", nameArabic = "قَاف", nameTransliteration = "qaaf", isolatedForm = "ق", initialForm = "قـ", medialForm = "ـقـ", finalForm = "ـق", isConnecting = true, makhrajArea = MakhrajArea.LISAN, makhrajDetail = "Deepest part of the tongue (its root) against the soft palate.", phoneticHint = "a deep 'k' produced from the back of the throat", audioKey = "letter_qaf", audioPath = "", displayOrder = 21),
        QaidaLetter(id = 22, letterArabic = "ك", nameArabic = "كَاف", nameTransliteration = "kaaf", isolatedForm = "ك", initialForm = "كـ", medialForm = "ـكـ", finalForm = "ـك", isConnecting = true, makhrajArea = MakhrajArea.LISAN, makhrajDetail = "Back of the tongue against the palate, just below the qaaf point.", phoneticHint = "like 'k' in 'kite'", audioKey = "letter_kaf", audioPath = "", displayOrder = 22),
        QaidaLetter(id = 23, letterArabic = "ل", nameArabic = "لَام", nameTransliteration = "laam", isolatedForm = "ل", initialForm = "لـ", medialForm = "ـلـ", finalForm = "ـل", isConnecting = true, makhrajArea = MakhrajArea.LISAN, makhrajDetail = "Tip and sides of the tongue against the gums of the upper front teeth.", phoneticHint = "like 'l' in 'lamp'", audioKey = "letter_lam", audioPath = "", displayOrder = 23),
        QaidaLetter(id = 24, letterArabic = "م", nameArabic = "مِيم", nameTransliteration = "meem", isolatedForm = "م", initialForm = "مـ", medialForm = "ـمـ", finalForm = "ـم", isConnecting = true, makhrajArea = MakhrajArea.SHAFATAIN, makhrajDetail = "Both lips pressed together (with nasal ghunnah from the khayshum).", phoneticHint = "like 'm' in 'moon'", audioKey = "letter_mim", audioPath = "", displayOrder = 24),
        QaidaLetter(id = 25, letterArabic = "ن", nameArabic = "نُون", nameTransliteration = "noon", isolatedForm = "ن", initialForm = "نـ", medialForm = "ـنـ", finalForm = "ـن", isConnecting = true, makhrajArea = MakhrajArea.LISAN, makhrajDetail = "Tip of the tongue against the gum of the upper front teeth (with nasal ghunnah from the khayshum).", phoneticHint = "like 'n' in 'noon'", audioKey = "letter_nun", audioPath = "", displayOrder = 25),
        QaidaLetter(id = 26, letterArabic = "ه", nameArabic = "هَاء", nameTransliteration = "haa", isolatedForm = "ه", initialForm = "هـ", medialForm = "ـهـ", finalForm = "ـه", isConnecting = true, makhrajArea = MakhrajArea.HALQ, makhrajDetail = "Deepest (lowest) part of the throat.", phoneticHint = "like 'h' in 'house'", audioKey = "letter_ha", audioPath = "", displayOrder = 26),
        QaidaLetter(id = 27, letterArabic = "و", nameArabic = "وَاو", nameTransliteration = "waw", isolatedForm = "و", initialForm = null, medialForm = null, finalForm = "ـو", isConnecting = false, makhrajArea = MakhrajArea.SHAFATAIN, makhrajDetail = "Rounding of both lips.", phoneticHint = "like 'w' in 'water' (or long 'oo' when used for elongation)", audioKey = "letter_waw", audioPath = "", displayOrder = 27),
        QaidaLetter(id = 28, letterArabic = "ي", nameArabic = "يَاء", nameTransliteration = "yaa", isolatedForm = "ي", initialForm = "يـ", medialForm = "ـيـ", finalForm = "ـي", isConnecting = true, makhrajArea = MakhrajArea.LISAN, makhrajDetail = "Middle of the tongue against the hard palate.", phoneticHint = "like 'y' in 'yes' (or long 'ee' when used for elongation)", audioKey = "letter_ya", audioPath = "", displayOrder = 28),
        QaidaLetter(id = 29, letterArabic = "ء", nameArabic = "هَمْزَة", nameTransliteration = "hamzah", isolatedForm = "ء", initialForm = null, medialForm = null, finalForm = null, isConnecting = false, makhrajArea = MakhrajArea.HALQ, makhrajDetail = "Deepest (lowest) part of the throat (a glottal stop).", phoneticHint = "a glottal catch, like the break in 'uh-oh'", audioKey = "letter_hamza", audioPath = "", displayOrder = 29),
    )
}
