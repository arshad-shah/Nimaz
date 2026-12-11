package com.arshadshah.nimaz.presentation.components.molecules

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.testing.compose.edgeToEdge
import com.arshadshah.nimaz.testing.compose.sendInsets
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A focused field keeps ALL of itself above the keyboard, not just its caret.
 *
 * Compose scrolls a focused text field's *text* into view when the keyboard shrinks the list
 * around it, and stops there: the field's own box — its bottom padding, the outline, the empty
 * lines a note field reserves — stayed under the keyboard. On the khatam form (3.0.160) that
 * left the note looking cut in half. The field asks its scroll container for the whole box.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
class NimazTextFieldKeyboardTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `a focused field is wholly above the keyboard once it opens`() {
        composeRule.edgeToEdge()
        composeRule.setContent {
            MaterialTheme {
                Column(Modifier.fillMaxSize().imePadding()) {
                    LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                        item { Spacer(Modifier.height(640.dp)) }
                        item {
                            NimazTextField(
                                value = "Read after Fajr",
                                onValueChange = {},
                                label = "Notes",
                                variant = NimazFieldVariant.NOTE,
                                modifier = Modifier.fillMaxWidth().testTag(FIELD),
                            )
                        }
                        item { Spacer(Modifier.height(600.dp)) }
                    }
                }
            }
        }
        composeRule.onNode(hasSetTextAction()).performClick()

        val insets = composeRule.sendInsets(statusBarDp = 0, navigationBarDp = 0, imeDp = 320)

        val field = composeRule.onNodeWithTag(FIELD).fetchSemanticsNode()
        assertThat(field.positionInRoot.y).isAtLeast(0f)
        assertThat(field.positionInRoot.y + field.size.height).isAtMost(insets.imeTop.toFloat())
    }

    private companion object {
        const val FIELD = "field"
    }
}
