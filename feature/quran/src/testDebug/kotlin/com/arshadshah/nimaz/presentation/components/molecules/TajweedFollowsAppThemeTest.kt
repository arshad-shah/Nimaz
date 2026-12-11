package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasText
import com.arshadshah.nimaz.core.util.TajweedParser
import com.arshadshah.nimaz.domain.model.Ayah
import com.arshadshah.nimaz.presentation.components.organisms.AyahItem
import com.arshadshah.nimaz.presentation.theme.LocalIsDarkTheme
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Q10: tajweed colours follow the app's theme, not the phone's.
 *
 * The app can be dark while the phone is light (Robolectric's default here is light). The light
 * tajweed palette on a dark page is hard to read, which is exactly what the reader showed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2200dp-notnight")
class TajweedFollowsAppThemeTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val ghunnah = TajweedParser.ruleInfo.getValue("g")

    private val ayah = Ayah(
        id = 2,
        surahNumber = 2,
        ayahNumber = 5,
        textArabic = "نص عربي",
        textSimple = "nass",
        juzNumber = 1,
        hizbNumber = 1,
        rubNumber = 0,
        pageNumber = 1,
        sajdaType = null,
        sajdaNumber = null,
        textTajweed = """[{"t":"نص","r":"g"},{"t":" عربي"}]""",
    )

    private fun renderInDarkApp(content: @Composable () -> Unit) {
        composeRule.setContent {
            CompositionLocalProvider(LocalIsDarkTheme provides true) {
                MaterialTheme { content() }
            }
        }
    }

    /** Every span colour on the text node(s) that carry the verse. */
    private fun spanColours(): List<Color> =
        composeRule.onAllNodes(hasText("نص", substring = true), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .flatMap { node ->
                node.config.getOrNull(SemanticsProperties.Text).orEmpty()
                    .flatMap { text -> text.spanStyles.map { it.item.color } }
            }

    @Test
    fun `the mushaf page uses the dark tajweed colours when the app is dark`() {
        renderInDarkApp {
            MushafContinuousText(
                ayahs = listOf(ayah),
                onAyahClick = { _, _ -> },
                showTajweed = true,
            )
        }

        assertThat(spanColours()).contains(ghunnah.dark)
        assertThat(spanColours()).doesNotContain(ghunnah.light)
    }

    @Test
    fun `the verse list uses the dark tajweed colours when the app is dark`() {
        renderInDarkApp {
            AyahItem(
                ayah = ayah,
                showTranslation = false,
                arabicFontSize = 28f,
                fontSize = 16f,
                showTajweed = true,
            )
        }

        assertThat(spanColours()).contains(ghunnah.dark)
        assertThat(spanColours()).doesNotContain(ghunnah.light)
    }
}
