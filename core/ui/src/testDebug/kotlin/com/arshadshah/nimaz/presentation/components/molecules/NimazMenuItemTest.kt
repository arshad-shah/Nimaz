package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.test.performClick
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NimazMenuItemTest {
    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `renders title only and triggers click`() {
        var clicked = false
        composeRule.setThemedContent {
            NimazMenuItem(
                title = "Prayer Tracker",
                onClick = { clicked = true }
            )
        }
        composeRule.onNodeWithText("Prayer Tracker").assertExists()
        composeRule.onNodeWithText("Prayer Tracker").performClick()
        assertThat(clicked).isTrue()
    }

    @Test
    fun `renders subtitle and icon when provided`() {
        composeRule.setThemedContent {
            NimazMenuItem(
                title = "Prayer Tracker",
                subtitle = "Track your daily prayers",
                icon = Icons.Default.Schedule,
                onClick = {}
            )
        }
        composeRule.onNodeWithText("Prayer Tracker").assertExists()
        composeRule.onNodeWithText("Track your daily prayers").assertExists()
    }

    @Test
    fun `does not render subtitle when null`() {
        composeRule.setThemedContent {
            NimazMenuItem(
                title = "Settings",
                subtitle = null,
                onClick = {}
            )
        }
        composeRule.onNodeWithText("Settings").assertExists()
    }

    @Test
    fun `disabled item does not invoke click`() {
        var clicked = false
        composeRule.setThemedContent {
            NimazMenuItem(
                title = "Disabled Item",
                onClick = { clicked = true },
                enabled = false
            )
        }
        composeRule.onNodeWithText("Disabled Item").assertExists()
        composeRule.onNodeWithText("Disabled Item").performClick()
        assertThat(clicked).isFalse()
    }

    @Test
    fun `a display row can still carry trailing content`() {
        composeRule.setThemedContent {
            NimazMenuItem(
                title = "Thursday",
                onClick = null,
                trailing = { androidx.compose.material3.Text("Logged") },
            )
        }
        composeRule.onNodeWithText("Logged").assertExists()
    }

    @Test
    fun `a row with no onClick is a display row, with no click action`() {
        composeRule.setThemedContent {
            NimazMenuItem(title = "Next Monday", subtitle = "Weekly sunnah", onClick = null)
        }
        composeRule.onNodeWithText("Next Monday").assertHasNoClickAction()
    }

    @Test
    fun `menu group renders its content`() {
        composeRule.setThemedContent {
            NimazMenuGroup {
                NimazMenuItem(
                    title = "Grouped Item",
                    onClick = {}
                )
            }
        }
        composeRule.onNodeWithText("Grouped Item").assertExists()
    }

    @Test
    fun `an annotated title keeps its spans, so a search can mark the letters typed`() {
        var clicked = false
        val title = buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.Red)) { append("Dub") }
            append("lin")
        }
        composeRule.setThemedContent {
            NimazMenuItem(title = title, subtitle = "Ireland", onClick = { clicked = true })
        }

        val shown = composeRule.onNodeWithText("Dublin", useUnmergedTree = true)
            .fetchSemanticsNode().config[SemanticsProperties.Text].single()
        assertThat(shown.spanStyles.map { Triple(it.start, it.end, it.item.fontWeight) })
            .containsExactly(Triple(0, 3, FontWeight.Bold))
        composeRule.onNodeWithText("Dublin").performClick()
        assertThat(clicked).isTrue()
    }
}
