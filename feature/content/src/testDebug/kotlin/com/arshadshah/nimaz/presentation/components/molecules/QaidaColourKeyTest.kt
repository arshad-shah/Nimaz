package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.domain.model.QaidaMark
import com.arshadshah.nimaz.feature.content.R
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The colour key: every mark has a name, a sample and (for the vowels) the sound it makes. */
@RunWith(RobolectricTestRunner::class)
class QaidaColourKeyTest {
    @get:Rule val rule = createComponentComposeRule()
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test fun `every mark renders a chip announced by its name, and its sound where it has one`() {
        rule.setThemedContent { QaidaColourKey(QaidaMark.entries) }
        QaidaMark.entries.forEach { mark ->
            val name = context.getString(QaidaCopy.markNameRes(mark))
            val label = QaidaCopy.markSoundRes(mark)?.let { context.getString(R.string.qaida_colour_key_item, name, context.getString(it)) } ?: name
            rule.onNodeWithContentDescription(label).assertHeightIsAtLeast(48.dp)
        }
    }

    @Test fun `no marks, no key`() {
        rule.setThemedContent { QaidaColourKey(emptyList()) }
        rule.onNodeWithContentDescription(context.getString(R.string.qaida_colour_key)).assertDoesNotExist()
    }
}
