package com.arshadshah.nimaz.presentation.screens.adaptive

import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.navigation.Route
import com.arshadshah.nimaz.core.ui.R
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
 * U3: the tablet Quran tab. Its list pane is the Browse screen, and on a tablet the surah info
 * sheet's Background, Passages and Subjects did nothing, because nobody passed them on.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w840dp-h1200dp")
class AdaptiveQuranScreenTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val navigated = mutableListOf<Route>()
    private var pane: QuranBrowsePane? = null

    private fun render() {
        composeRule.setThemedContent {
            AdaptiveQuranScreen(
                onNavigate = { navigated += it },
                onBack = {},
                onNavigateToSearch = {},
                onNavigateToTopics = {},
                onNavigateToBrowse = {},
                onNavigateToSaved = {},
                onNavigateToSettings = {},
                onNavigateToKhatam = {},
                browsePane = { pane = it },
            )
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `surah info's Background, Passages and Subjects open their screens on a tablet`() {
        render()
        val listPane = checkNotNull(pane)

        listPane.onOpenBackground(2)
        listPane.onOpenPassages(2)
        listPane.onOpenSubjects(2)

        assertThat(navigated).containsExactly(
            Route.SurahBackground(2),
            Route.SurahPassages(2),
            Route.SurahSubjects(2),
        ).inOrder()
    }

    @Test
    fun `the tablet list pane reaches search, saved verses, khatam, subjects and settings`() {
        val opened = mutableListOf<String>()
        composeRule.setThemedContent {
            androidx.compose.foundation.layout.Row {
                QuranTabletShortcuts(
                    onSearch = { opened += "search" },
                    onSaved = { opened += "saved" },
                    onKhatam = { opened += "khatam" },
                    onTopics = { opened += "topics" },
                    onSettings = { opened += "settings" },
                )
            }
        }

        composeRule.onNodeWithContentDescription(str(R.string.quran_home_search)).performClick()
        listOf(
            R.string.saved,
            R.string.khatam,
            R.string.quran_home_browse_subjects,
            R.string.quran_home_quran_settings,
        ).forEach { label ->
            composeRule.onNodeWithContentDescription(str(R.string.cd_more_options)).performClick()
            composeRule.onNodeWithText(str(label)).performClick()
        }

        assertThat(opened).containsExactly("search", "saved", "khatam", "topics", "settings")
            .inOrder()
        composeRule.onNodeWithContentDescription(str(R.string.quran_home_search))
            .assertTouchHeightIsEqualTo(48.dp)
    }
}
