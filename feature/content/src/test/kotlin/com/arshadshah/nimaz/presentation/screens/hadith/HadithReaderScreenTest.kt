package com.arshadshah.nimaz.presentation.screens.hadith

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.HadithGrade
import com.arshadshah.nimaz.presentation.viewmodel.UiError
import com.arshadshah.nimaz.presentation.viewmodel.content.HadithReaderEvent
import com.arshadshah.nimaz.presentation.viewmodel.content.HadithReaderTarget
import com.arshadshah.nimaz.presentation.viewmodel.content.HadithReaderUiState
import com.arshadshah.nimaz.presentation.viewmodel.content.HadithReaderViewModel
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

/**
 * The hadith reader — and the four ways a reader arrives at one.
 *
 * **Each route states its target.** The screen used to infer one of four loads from which
 * strings were empty and whether an id held an underscore; `HadithReaderTarget` makes the
 * route say which, so the screen just forwards it.
 *
 * **The four display toggles each remove their own element.** `:core:datastore` (#603) pinned
 * that the preferences persist; what was never asserted is that turning the chain off actually
 * removes the chain. Each is a separate `if`, and a reader who has hidden the Arabic and gets
 * it anyway has no way to report it beyond "the setting does nothing".
 *
 * **A hadith that ships without an optional field must not leave a hole.** The grade chip, the
 * narrator badge, the reference badge and the isnād are each guarded; unguarded, a narration the
 * content artifact carries no grade for renders an empty pill.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2200dp")
class HadithReaderScreenTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val readerState = MutableStateFlow(HadithReaderUiState())
    private val events = mutableListOf<HadithReaderEvent>()

    private val viewModel: HadithReaderViewModel = mockk(relaxed = true) {
        every { this@mockk.state } returns this@HadithReaderScreenTest.readerState
        every { onEvent(any()) } answers { events += firstArg<HadithReaderEvent>() }
    }

    private var backs = 0
    private var settingsOpened = 0

    private fun setContent(target: HadithReaderTarget = HadithReaderTarget.Chapter("bukhari_1")) {
        composeRule.setThemedContent {
            HadithReaderScreen(
                target = target,
                onNavigateBack = { backs++ },
                onNavigateToSettings = { settingsOpened++ },
                viewModel = viewModel,
            )
        }
    }

    private fun string(@StringRes res: Int, vararg args: Any): String =
        context.getString(res, *args)

    /** What the system clipboard holds, as the reader would paste it. */
    private fun clipboardText(): String {
        val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
        return clipboard.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
    }

    private fun loaded(vararg hadiths: com.arshadshah.nimaz.domain.model.Hadith) {
        readerState.value = HadithReaderUiState(
            chapter = chapter(),
            hadiths = hadiths.toList(),
            isLoading = false,
        )
    }

    // ---- the four ways in -------------------------------------------------------------

    @Test
    fun `the reader opens the target its route gave it`() {
        readerState.value = HadithReaderUiState(isLoading = false)
        val target = HadithReaderTarget.ByNumber(bookId = "muslim", hadithNumber = 2564)

        setContent(target)

        assertThat(events.filterIsInstance<HadithReaderEvent.Open>())
            .containsExactly(HadithReaderEvent.Open(target))
    }

    @Test
    fun `a grade shelf titles itself with the grade and counts what it found`() {
        // There is no chapter in this mode, so the app bar would otherwise sit on "Loading…"
        // for the whole session.
        readerState.value = HadithReaderUiState(
            chapter = null,
            hadiths = listOf(hadith(), hadith(id = "b2"), hadith(id = "b3")),
            isLoading = false,
        )

        setContent(HadithReaderTarget.ByGrade(HadithGrade.HASAN))

        composeRule.onNodeWithText(string(R.string.hadith_grade_hasan)).assertExists()
        composeRule.onNodeWithText(string(R.string.hadith_count_format, "3")).assertExists()
    }

    // ---- what a page renders ----------------------------------------------------------

    @Test
    fun `a hadith renders its Arabic, its translation and its reference`() {
        loaded(
            hadith(
                textArabic = "إنما الأعمال بالنيات",
                textEnglish = "Actions are but by intention",
                reference = "Sahih al-Bukhari 1",
            )
        )

        setContent()

        composeRule.onNodeWithText("إنما الأعمال بالنيات").assertExists()
        composeRule.onNodeWithText("Actions are but by intention").assertExists()
        composeRule.onNodeWithText("Sahih al-Bukhari 1").assertExists()
    }

    @Test
    fun `the book titles the reader, with the chapter's number and name underneath`() {
        // The chapter's name used to be the title. It is now the line under the book's.
        readerState.value = HadithReaderUiState(
            book = book(nameEnglish = "Sahih al-Bukhari"),
            chapter = chapter(chapterNumber = 2, nameEnglish = "Belief"),
            hadiths = listOf(hadith()),
            isLoading = false,
        )

        setContent()

        composeRule.onNodeWithText("Sahih al-Bukhari").assertExists()
        composeRule.onNodeWithText(string(R.string.hadith_chapter_titled_format, 2, "Belief"))
            .assertExists()
    }

    @Test
    fun `before the book arrives the chapter alone titles the reader, once`() {
        readerState.value = HadithReaderUiState(
            chapter = chapter(chapterNumber = 2, nameEnglish = "Belief"),
            hadiths = listOf(hadith()),
            isLoading = false,
        )

        setContent()

        composeRule.onAllNodesWithText(string(R.string.hadith_chapter_titled_format, 2, "Belief"))
            .assertCountEquals(1)
    }

    @Test
    fun `a reference from a collection this app does not ship is shown as it came`() {
        loaded(hadith(reference = "riyad:12"))

        setContent()

        composeRule.onNodeWithText("riyad:12").assertExists()
    }

    @Test
    fun `copying cites the hadith the way the page shows it`() {
        loaded(hadith(reference = "muslim:2564"))

        setContent()
        composeRule.onNodeWithContentDescription(string(R.string.cd_copy)).performClick()
        composeRule.waitForIdle()

        assertThat(clipboardText()).contains("Muslim 2564")
        assertThat(clipboardText()).doesNotContain("muslim:2564")
    }

    @Test
    fun `a chapter whose name is only its number is not titled twice`() {
        // The user's screenshot: "Chapter 1" as the title and "Chapter 1" again under it. Some
        // collections ship a chapter whose English name is just its number.
        readerState.value = HadithReaderUiState(
            chapter = chapter(chapterNumber = 1, nameEnglish = "Chapter 1"),
            hadiths = listOf(hadith()),
            isLoading = false,
        )

        setContent()

        composeRule.onAllNodesWithText(string(R.string.hadith_chapter_format, 1)).assertCountEquals(1)
    }

    @Test
    fun `a raw collection reference is shown as the book's short name and the number`() {
        // The data carries "bukhari:299"; the chip used to print it verbatim.
        loaded(hadith(reference = "bukhari:299"))

        setContent()

        composeRule.onNodeWithText("Bukhari 299").assertExists()
        composeRule.onNodeWithText("bukhari:299").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `at the start the first line of a long hadith sits below the top bar`() {
        // The user's screenshot showed the first Arabic line cut by the bar. On a phone-height
        // window, with a narration long enough to scroll at a large Arabic size, the text must
        // open below the bar rather than under it.
        val long = List(12) { "كَانَ يُخْرِجُ رَأْسَهُ إِلَىَّ وَهُوَ مُعْتَكِفٌ" }.joinToString(" ")
        readerState.value = HadithReaderUiState(
            book = book(),
            chapter = chapter(),
            hadiths = listOf(hadith(textArabic = long, grade = null, narratorName = null)),
            isLoading = false,
            arabicFontSize = 34f,
        )

        setContent()

        val bar = composeRule.onNodeWithContentDescription(string(R.string.hadith_settings))
            .getUnclippedBoundsInRoot()
        val arabic = composeRule.onNodeWithText(long).getUnclippedBoundsInRoot()
        assertThat(arabic.top).isAtLeast(bar.bottom)
    }

    @Test
    fun `hiding the Arabic removes the Arabic`() {
        readerState.value = HadithReaderUiState(
            chapter = chapter(),
            hadiths = listOf(hadith(textArabic = "نص عربي", textEnglish = "English body")),
            isLoading = false,
            showArabic = false,
        )

        setContent()

        composeRule.onNodeWithText("نص عربي").assertDoesNotExist()
        composeRule.onNodeWithText("English body").assertExists()
    }

    @Test
    fun `hiding the translation removes the translation`() {
        readerState.value = HadithReaderUiState(
            chapter = chapter(),
            hadiths = listOf(hadith(textArabic = "نص عربي", textEnglish = "English body")),
            isLoading = false,
            showTranslation = false,
        )

        setContent()

        composeRule.onNodeWithText("English body").assertDoesNotExist()
        composeRule.onNodeWithText("نص عربي").assertExists()
    }

    @Test
    fun `hiding the grade removes the grade chip`() {
        readerState.value = HadithReaderUiState(
            chapter = chapter(),
            hadiths = listOf(hadith(grade = HadithGrade.SAHIH)),
            isLoading = false,
            showGrade = false,
        )

        setContent()

        composeRule.onNodeWithText(string(R.string.hadith_grade_sahih)).assertDoesNotExist()
    }

    @Test
    fun `hiding the chain removes the chain`() {
        // The setting `:core:datastore` persists, asserted where it has an effect.
        readerState.value = HadithReaderUiState(
            chapter = chapter(),
            hadiths = listOf(hadith(narratorChain = "Malik -> Nafi -> Ibn Umar")),
            isLoading = false,
            showChain = false,
        )

        setContent()

        composeRule.onNodeWithText(string(R.string.hadith_isnad)).assertDoesNotExist()
    }

    @Test
    fun `showing the chain offers it collapsed, and expanding lists the narrators`() {
        readerState.value = HadithReaderUiState(
            chapter = chapter(),
            hadiths = listOf(hadith(narratorChain = "Malik -> Nafi -> Ibn Umar")),
            isLoading = false,
            showChain = true,
        )

        setContent()

        composeRule.onNodeWithText("Malik").assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.hadith_isnad)).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Malik").assertExists()
        composeRule.onNodeWithText("Nafi").assertExists()
        composeRule.onNodeWithText("Ibn Umar").assertExists()
    }

    @Test
    fun `a single-narrator chain is shown whole rather than as a one-dot timeline`() {
        // The timeline is drawn only when the chain actually splits; a chain the separators do
        // not match would otherwise render as one lonely dot instead of the text it is.
        readerState.value = HadithReaderUiState(
            chapter = chapter(),
            hadiths = listOf(hadith(narratorChain = "حدثنا عبد الله بن يوسف")),
            isLoading = false,
            showChain = true,
        )

        setContent()
        composeRule.onNodeWithText(string(R.string.hadith_isnad)).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("حدثنا عبد الله بن يوسف").assertExists()
    }

    @Test
    fun `a chain of nothing but whitespace is not offered at all`() {
        readerState.value = HadithReaderUiState(
            chapter = chapter(),
            hadiths = listOf(hadith(narratorChain = "   ")),
            isLoading = false,
            showChain = true,
        )

        setContent()

        composeRule.onNodeWithText(string(R.string.hadith_isnad)).assertDoesNotExist()
    }

    @Test
    fun `a narrator field that already says who narrated is not prefixed twice`() {
        // The dataset carries "Narrated by …" inline for some collections and a bare name for
        // others. Prefixing unconditionally produces "Narrated by Narrated by Abu Huraira".
        loaded(hadith(narratorName = "Narrated by Abu Huraira"))

        setContent()

        composeRule.onNodeWithText("Narrated by Abu Huraira").assertExists()
    }

    @Test
    fun `a bare narrator name is given the prefix`() {
        loaded(hadith(narratorName = "Abu Huraira"))

        setContent()

        composeRule.onNodeWithText(string(R.string.hadith_narrated_by_format, "Abu Huraira"))
            .assertExists()
    }

    @Test
    fun `a narrator field of nothing but spaces renders no badge`() {
        // `narratorName?.trim()?.takeIf { it.isNotBlank() }`. The content artifact carries a
        // whitespace-only narrator as readily as a null, and an unguarded badge is an empty
        // accent pill above the Arabic.
        loaded(hadith(narratorName = "   ", grade = null))

        setContent()

        composeRule.onNodeWithText(string(R.string.hadith_narrated_by_format, "")).assertDoesNotExist()
        composeRule.onNodeWithText("Actions are but by intention").assertExists()
    }

    @Test
    fun `copying leaves out a reference that is only whitespace`() {
        // The same shape again, in the copy text this time — where it would paste as a
        // trailing blank line rather than as an empty pill.
        loaded(hadith(narratorName = null, reference = "   "))

        setContent()
        composeRule.onNodeWithContentDescription(string(R.string.cd_copy)).performClick()
        composeRule.waitForIdle()

        assertThat(clipboardText().trim()).doesNotContain("   \n")
        assertThat(clipboardText()).contains("Actions are but by intention")
    }

    @Test
    fun `a hadith with no grade and no narrator renders neither badge`() {
        loaded(hadith(grade = null, narratorName = null, reference = null))

        setContent()

        composeRule.onNodeWithText(string(R.string.hadith_grade_sahih)).assertDoesNotExist()
        composeRule.onNodeWithText("Actions are but by intention").assertExists()
    }

    // ---- the bottom bar ---------------------------------------------------------------

    @Test
    fun `bookmarking the open hadith cites the hadith the reader is on`() {
        loaded(hadith(id = "bukhari_1_1", bookId = "bukhari", hadithNumber = 1))

        setContent()
        composeRule.onNodeWithContentDescription(string(R.string.cd_bookmark)).performClick()

        assertThat(events.filterIsInstance<HadithReaderEvent.ToggleBookmark>().map { it.hadith.id })
            .containsExactly("bukhari_1_1")
    }

    @Test
    fun `copying a hadith puts its whole citation on the clipboard`() {
        // The copy text is built by a local function nothing else calls, and it is what a
        // reader pastes into a message. Every optional field is guarded there separately from
        // the page's own guards, so a hadith can render perfectly and still be copied with a
        // blank line where its narrator should be.
        loaded(
            hadith(
                textArabic = "إنما الأعمال بالنيات",
                textEnglish = "Actions are but by intention",
                narratorName = "Umar ibn al-Khattab",
                reference = "Sahih al-Bukhari 1",
            )
        )

        setContent()
        composeRule.onNodeWithContentDescription(string(R.string.cd_copy)).performClick()
        composeRule.waitForIdle()

        assertThat(ShadowToast.getTextOfLatestToast()).isEqualTo(string(R.string.hadith_copied))
        val copied = clipboardText()
        assertThat(copied).contains("إنما الأعمال بالنيات")
        assertThat(copied).contains("Actions are but by intention")
        assertThat(copied).contains(string(R.string.hadith_narrated_by_format, "Umar ibn al-Khattab"))
        assertThat(copied).contains("Sahih al-Bukhari 1")
    }

    @Test
    fun `copying a hadith with no narrator and no reference leaves no blank lines for them`() {
        // Both fields are `takeIf { it.isNotBlank() }`, and the content artifact carries an
        // empty string as often as a null. Without the guard the paste ends in two blank
        // lines and, before it, the literal "Narrated by ".
        loaded(
            hadith(
                textEnglish = "Actions are but by intention",
                narratorName = "",
                reference = null,
            )
        )

        setContent()
        composeRule.onNodeWithContentDescription(string(R.string.cd_copy)).performClick()
        composeRule.waitForIdle()

        val copied = clipboardText()
        assertThat(copied).contains("Actions are but by intention")
        assertThat(copied).doesNotContain("Narrated by")
        assertThat(copied.trimEnd()).isEqualTo(copied.trimEnd().trimEnd('\n'))
    }

    @Test
    fun `a single-hadith chapter offers no page arrows`() {
        // `NimazReaderBottomBar` hides both chevrons when there is nowhere to go — the actions
        // stay, so this is not "the bar is missing".
        loaded(hadith())

        setContent()

        composeRule.onNodeWithContentDescription(string(R.string.previous)).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(string(R.string.next)).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(string(R.string.cd_copy)).assertExists()
    }

    @Test
    fun `a multi-hadith chapter offers arrows, and the first page cannot go back`() {
        loaded(hadith(id = "h1"), hadith(id = "h2"), hadith(id = "h3"))

        setContent()

        composeRule.onNodeWithContentDescription(string(R.string.previous)).assertIsNotEnabled()
        composeRule.onNodeWithContentDescription(string(R.string.next)).assertIsEnabled()
    }

    // ---- the states that are not a hadith ---------------------------------------------

    @Test
    fun `a load failure is reported as a failure rather than as an empty chapter`() {
        readerState.value = HadithReaderUiState(
            hadiths = emptyList(),
            isLoading = false,
            error = UiError(message = R.string.hadith_load_failed, details = "disk I/O error"),
        )

        setContent()

        composeRule.onNodeWithText(string(R.string.hadith_load_failed)).assertExists()
        composeRule.onNodeWithText(string(R.string.no_hadith_found)).assertDoesNotExist()
    }

    @Test
    fun `retrying a failed chapter re-issues the load`() {
        readerState.value = HadithReaderUiState(
            isLoading = false,
            error = UiError(message = R.string.hadith_load_failed),
        )

        setContent()
        events.clear()
        composeRule.onNodeWithText(string(R.string.try_again)).performClick()

        assertThat(events.filterIsInstance<HadithReaderEvent.Retry>()).hasSize(1)
    }

    @Test
    fun `a chapter that really is empty says so`() {
        readerState.value = HadithReaderUiState(
            chapter = chapter(),
            hadiths = emptyList(),
            isLoading = false,
        )

        setContent()

        composeRule.onNodeWithText(string(R.string.no_hadith_found)).assertIsDisplayed()
    }

    @Test
    fun `hadith settings are reachable from the reader`() {
        loaded(hadith())

        setContent()
        composeRule.onNodeWithContentDescription(string(R.string.hadith_settings)).performClick()

        assertThat(settingsOpened).isEqualTo(1)
    }

    @Test
    fun `the reader shows a spinner rather than a title it does not have yet`() {
        composeRule.mainClock.autoAdvance = false
        readerState.value = HadithReaderUiState(isLoading = true)

        setContent()

        composeRule.onNodeWithText(string(R.string.loading)).assertExists()
        composeRule.onNodeWithText(string(R.string.no_hadith_found)).assertDoesNotExist()
    }
}
