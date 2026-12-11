package com.arshadshah.nimaz.presentation.theme

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.arshadshah.nimaz.domain.model.TranslationLanguage
import com.arshadshah.nimaz.presentation.components.molecules.CitationRow
import com.arshadshah.nimaz.presentation.components.molecules.NimazTreeRow
import com.arshadshah.nimaz.presentation.components.organisms.NimazBackTopAppBar
import com.arshadshah.nimaz.presentation.components.organisms.NimazTopAppBar
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Short Arabic labels inside Latin chrome, and the style slots that carry them.
 *
 * Outfit and Plus Jakarta Sans have no Arabic-script glyphs, so an Arabic subtitle, tree-row name
 * or Arabic-Indic numeral set in the body style falls back to whatever Naskh the device has, at a
 * Latin line height that clips harakat. `asArabicLabel` keeps the caller's size and swaps in only
 * what the body faces lack: Amiri, a taller leading, and a direction resolved from the text.
 *
 * The components half pins that each slot added for this — `subtitleStyle`, `secondaryLabelStyle`,
 * and `previewStyle` — actually draws its text when a caller passes a style, rather than only on
 * the default path.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
class ArabicLabelStylingTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `an Arabic label keeps its size and takes Amiri, a taller leading and content direction`() {
        val label = TextStyle(fontSize = 14.sp, lineHeight = 20.sp).asArabicLabel()

        assertThat(label.fontSize).isEqualTo(14.sp)
        assertThat(label.fontFamily).isEqualTo(AmiriFontFamily)
        assertThat(label.lineHeight.value).isWithin(0.01f).of(14f * 1.8f)
        assertThat(label.textDirection).isEqualTo(TextDirection.Content)
    }

    @Test
    fun `a style with no size keeps its own leading`() {
        // There is no size to scale from, so the leading is left as the caller set it rather than
        // computed from an unspecified value.
        val label = TextStyle(lineHeight = 22.sp).asArabicLabel()

        assertThat(label.fontSize).isEqualTo(TextUnit.Unspecified)
        assertThat(label.lineHeight).isEqualTo(22.sp)
        assertThat(label.fontFamily).isEqualTo(AmiriFontFamily)
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun `a top bar draws an Arabic subtitle in the style it is given`() {
        composeRule.setThemedContent {
            Column {
                NimazTopAppBar(
                    title = "Al-Baqarah",
                    subtitle = "البقرة",
                    subtitleStyle = MaterialTheme.typography.bodySmall.asArabicLabel(),
                )
                NimazBackTopAppBar(
                    title = "Al-Fatihah",
                    onBackClick = {},
                    subtitle = "الفاتحة",
                    subtitleStyle = MaterialTheme.typography.bodySmall.asArabicLabel(),
                )
            }
        }

        composeRule.onNodeWithText("البقرة").assertExists()
        composeRule.onNodeWithText("الفاتحة").assertExists()
    }

    @Test
    fun `a tree row draws an Arabic secondary name in the style it is given`() {
        composeRule.setThemedContent {
            NimazTreeRow(
                label = "God",
                secondaryLabel = "الله",
                secondaryLabelStyle = MaterialTheme.typography.bodyMedium.asArabicLabel(),
                onClick = {},
            )
        }

        composeRule.onNodeWithText("God").assertExists()
        composeRule.onNodeWithText("الله").assertExists()
    }

    @Test
    fun `a citation draws an Urdu preview in the translation style it is given`() {
        composeRule.setThemedContent {
            CitationRow(
                reference = "2:153",
                preview = "اے ایمان والو صبر اور نماز سے مدد لو",
                previewStyle = MaterialTheme.typography.bodyMedium
                    .asTranslationText(TranslationLanguage.URDU),
                onClick = {},
            )
        }

        composeRule.onNodeWithText("2:153").assertExists()
        composeRule.onNodeWithText("اے ایمان والو صبر اور نماز سے مدد لو").assertExists()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun `every slot of the top bars can be set at once`() {
        // Every parameter passed, so none of them is only ever exercised on its default.
        var backs = 0
        composeRule.setThemedContent {
            Column {
                NimazTopAppBar(
                    title = "An-Nisa",
                    modifier = Modifier,
                    subtitle = "النساء",
                    navigationIcon = { Text("nav") },
                    actions = { Text("act") },
                    scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(),
                    titleLoading = false,
                    subtitleStyle = MaterialTheme.typography.labelSmall.asArabicLabel(),
                )
                NimazBackTopAppBar(
                    title = "Al-Ma'idah",
                    onBackClick = { backs++ },
                    modifier = Modifier,
                    subtitle = "المائدة",
                    actions = { Text("more") },
                    scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(),
                    titleLoading = false,
                    subtitleStyle = MaterialTheme.typography.labelSmall.asArabicLabel(),
                )
            }
        }

        composeRule.onNodeWithText("النساء").assertExists()
        composeRule.onNodeWithText("act").assertExists()
        composeRule.onNodeWithText("المائدة").assertExists()
        composeRule.onNodeWithContentDescription("Back").performClick()
        assertThat(backs).isEqualTo(1)
    }

    @Test
    fun `every slot of a tree row and a citation row can be set at once`() {
        var opens = 0
        composeRule.setThemedContent {
            Column {
                NimazTreeRow(
                    label = "Doctrine",
                    onClick = { opens++ },
                    modifier = Modifier,
                    depth = 1,
                    secondaryLabel = "العقيدة",
                    supportingText = "States of the heart",
                    badgeText = "412",
                    expandable = true,
                    expanded = true,
                    onToggleExpanded = {},
                    trailingContent = { Text("focus") },
                    secondaryLabelStyle = MaterialTheme.typography.bodySmall.asArabicLabel(),
                )
                CitationRow(
                    reference = "4:1",
                    onClick = { opens++ },
                    modifier = Modifier,
                    preview = "O mankind, fear your Lord.",
                    previewStyle = MaterialTheme.typography.bodySmall,
                )
            }
        }

        composeRule.onNodeWithText("العقيدة").assertExists()
        composeRule.onNodeWithText("focus").assertExists()
        composeRule.onNodeWithText("Doctrine").performClick()
        composeRule.onNodeWithText("4:1").performClick()
        assertThat(opens).isEqualTo(2)
    }
}
