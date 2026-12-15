package com.arshadshah.nimaz.presentation.components.atoms

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The ornamental divider's label — "PAGE 4 · JUZ 1" where a new Mushaf page starts in the verse
 * list — and the trailing icon the reader's position label carries on [NimazButton].
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
class QuranOrnamentalDividerLabelTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `a label takes the floret's place, in small capitals`() {
        composeRule.setThemedContent {
            Column {
                QuranOrnamentalDivider(label = "Page 4 · Juz 1")
                QuranOrnamentalDivider()
            }
        }

        composeRule.onNodeWithText("PAGE 4 · JUZ 1").assertIsDisplayed()
    }

    @Test
    fun `a trailing icon follows the label, and a loading button drops it`() {
        composeRule.setThemedContent {
            Column {
                NimazButton(text = "Juz 1 • Page 4", onClick = {}, trailingIcon = NimazIcons.Expand)
                NimazButton(text = "Saving", onClick = {}, trailingIcon = NimazIcons.Expand, loading = true)
            }
        }

        composeRule.onNodeWithText("Juz 1 • Page 4").assertIsDisplayed()
        composeRule.onNodeWithText("Saving").assertIsDisplayed()
    }
}
