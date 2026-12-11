package com.arshadshah.nimaz.presentation.components.molecules

import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** U12: an empty detail pane says what to choose, as a heading, with the shared message. */
@RunWith(RobolectricTestRunner::class)
class NimazDetailPlaceholderTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `it names what to choose as a heading and says where it opens`() {
        composeRule.setThemedContent { NimazDetailPlaceholder(title = "Choose a surah") }

        composeRule.onNodeWithText("Choose a surah")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        val context = ApplicationProvider.getApplicationContext<Context>()
        composeRule.onNodeWithText(context.getString(R.string.detail_placeholder_message))
            .assertIsDisplayed()
    }
}
