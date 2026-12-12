package com.arshadshah.nimaz.presentation.screens.settings

import android.content.Context
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.Role
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.viewmodel.settings.AppLanguage
import com.arshadshah.nimaz.presentation.viewmodel.settings.GeneralSettingsUiState
import com.arshadshah.nimaz.presentation.viewmodel.settings.SettingsEvent
import com.arshadshah.nimaz.testing.FakeSettingsScreenViewModel
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The language picker — six rows built from `AppLanguage.entries`.
 *
 * The list being enum-driven is what makes it worth testing: a seventh language is added by
 * appending an enum constant, and the only thing standing between that and a row that never
 * appears is that the screen iterates the entries rather than listing them. Asserting against
 * `entries` rather than against six hardcoded names is the whole point — a test that named the
 * six would pass forever while the seventh was invisible.
 *
 * The native name is the second half. A picker that shows only English names is unusable by
 * exactly the people who need it: someone looking for Türkçe is not searching for "Turkish".
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2200dp")
class LanguageScreenTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val viewModel = FakeSettingsScreenViewModel()
    private var backs = 0

    private var languageApplied = 0

    private fun setContent(language: AppLanguage = AppLanguage.ENGLISH) {
        viewModel.generalState.value = GeneralSettingsUiState(language = language)
        composeRule.setThemedContent {
            LanguageScreen(
                onNavigateBack = { backs++ },
                onLanguageApplied = { languageApplied++ },
                viewModel = viewModel.mock,
            )
        }
    }

    private fun string(@StringRes res: Int, vararg args: Any): String =
        context.getString(res, *args)

    @Test
    fun `every declared language is offered`() {
        setContent()

        AppLanguage.entries.forEach { language ->
            composeRule.onNodeWithText(language.displayName).assertExists()
        }
    }

    @Test
    fun `each language shows its own name in its own script`() {
        // "Türkçe" and "Bahasa Indonesia" are what someone who does not read English will
        // recognise. A row showing only the English name is a picker they cannot use.
        setContent()

        AppLanguage.entries
            .filter { it.nativeName != it.displayName }
            .forEach { composeRule.onNodeWithText(it.nativeName).assertExists() }
    }

    @Test
    fun `each language is badged with its language code, not a country's`() {
        setContent()

        AppLanguage.entries.forEach {
            composeRule.onNodeWithText(it.badge, useUnmergedTree = true).assertExists()
        }
        // English and Malay were "GB" and "MY" — countries, not languages (#792).
        composeRule.onNodeWithText("EN", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("MS", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("GB", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("MY", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `picking a language sends that language, not its neighbour in the list`() {
        // Six identical rows in an indexed loop. Capturing the loop's `index` instead of its
        // `language` — or reusing a variable across the iteration — sends the wrong one, and the
        // app restarts into a language nobody chose.
        setContent(AppLanguage.ENGLISH)

        composeRule.onNodeWithText(AppLanguage.MALAY.displayName).performClick()

        assertThat(viewModel.only<SettingsEvent.SetLanguage>().language)
            .isEqualTo(AppLanguage.MALAY)
    }

    @Test
    fun `picking the last language in the list works too`() {
        // The loop skips the divider after the final row (`index < size - 1`), which is exactly
        // the kind of index arithmetic that gets applied to the row itself by mistake.
        setContent()

        composeRule.onNodeWithText(AppLanguage.entries.last().displayName).performClick()

        assertThat(viewModel.only<SettingsEvent.SetLanguage>().language)
            .isEqualTo(AppLanguage.entries.last())
    }

    @Test
    fun `re-picking the language already in use still dispatches`() {
        // The row is not disabled when selected, and it should not be: tapping your current
        // language is how someone confirms it is applied after a failed restart.
        setContent(AppLanguage.GERMAN)

        composeRule.onNodeWithText(AppLanguage.GERMAN.displayName).performClick()

        assertThat(viewModel.only<SettingsEvent.SetLanguage>().language)
            .isEqualTo(AppLanguage.GERMAN)
    }

    @Test
    fun `the screen warns that changing the language restarts the app`() {
        // A restart with no warning reads as a crash.
        setContent()

        composeRule.onNodeWithText(string(R.string.language_change_info)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.app_language_section)).assertIsDisplayed()
    }

    @Test
    fun `the rows are one radio group that says which language is selected, and where`() {
        // S14: TalkBack should say "Türkçe, selected, 2 of 6".
        setContent(AppLanguage.TURKISH)

        val turkish = composeRule.onNodeWithText(AppLanguage.TURKISH.nativeName)
        turkish.assertIsSelected()
        turkish.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
        turkish.assert(
            SemanticsMatcher("is item 2") {
                it.config.getOrNull(SemanticsProperties.CollectionItemInfo)?.rowIndex ==
                    AppLanguage.entries.indexOf(AppLanguage.TURKISH)
            }
        )
        composeRule.onNodeWithText(AppLanguage.GERMAN.nativeName).assertIsNotSelected()
        composeRule.onNode(
            SemanticsMatcher("a 6-row collection") {
                it.config.getOrNull(SemanticsProperties.CollectionInfo)?.rowCount ==
                    AppLanguage.entries.size
            }
        ).assertExists()
    }

    @Test
    fun `the back button navigates back`() {
        setContent()

        composeRule.onNodeWithContentDescription(string(R.string.cd_back)).performClick()

        assertThat(backs).isEqualTo(1)
    }

    /**
     * S10: the screen promises a restart, and the restart flag was only ever observed by the
     * Settings list — a different ViewModel instance, not even composed while this screen is up.
     * On Android 10–12 nothing changed until the user closed the app. The language screen now
     * reacts to its own ViewModel's flag.
     */
    @Test
    fun `once the language is applied, the screen asks its host to show it`() {
        setContent()
        assertThat(languageApplied).isEqualTo(0)

        viewModel.languageApplied.value = true
        composeRule.waitForIdle()

        assertThat(languageApplied).isEqualTo(1)
    }

    /**
     * #694: the flag was never reset, and the ViewModel survives the `Activity.recreate()` the host
     * does below API 33 — so the recreated screen saw `true` again and recreated again, forever.
     * The screen now consumes the one-shot before it calls the host.
     */
    @Test
    fun `the applied language is consumed, so a recreated screen does not show it again`() {
        var composed by mutableStateOf(true)
        composeRule.setThemedContent {
            // Disposing and composing the screen again is what a recreated Activity does to it,
            // with the same (retained) ViewModel.
            if (composed) {
                LanguageScreen(
                    onNavigateBack = { backs++ },
                    onLanguageApplied = { languageApplied++ },
                    viewModel = viewModel.mock,
                )
            }
        }

        viewModel.languageApplied.value = true
        composeRule.waitForIdle()

        assertThat(viewModel.only<SettingsEvent.LanguageAppliedHandled>())
            .isEqualTo(SettingsEvent.LanguageAppliedHandled)
        assertThat(viewModel.languageApplied.value).isFalse()

        composed = false
        composeRule.waitForIdle()
        composed = true
        composeRule.waitForIdle()

        assertThat(languageApplied).isEqualTo(1)
    }

    /**
     * #694, tablet: the Settings list and the language pane share one ViewModel, and the list
     * answers the reset/delete flag with a process restart. A language change must not raise it.
     */
    @Test
    fun `the language screen does not react to the reset-and-delete restart flag`() {
        setContent()

        viewModel.shouldRestart.value = true
        composeRule.waitForIdle()

        assertThat(languageApplied).isEqualTo(0)
    }
}
