package com.arshadshah.nimaz.presentation.components.molecules

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.arshadshah.nimaz.testing.drawToBitmap
import com.arshadshah.nimaz.testing.region
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The two list-row types — [NimazSettingsItem] and [NimazMenuItem] — share one card in Settings
 * and More, so they have to read as one row type (D3, D4, D5).
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
class NimazRowGeometryTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `a settings row and a menu row with the same content are the same height and align their text`() {
        composeRule.setThemedContent {
            NimazMenuGroup {
                NimazSettingsItem(
                    title = "Haptic feedback",
                    subtitle = "Vibration on taps",
                    icon = Icons.Filled.Vibration,
                    checked = true,
                    onCheckedChange = {},
                    modifier = Modifier.testTag("settings"),
                )
                NimazMenuDivider()
                NimazMenuItem(
                    title = "Theme",
                    subtitle = "Dark",
                    icon = Icons.Filled.Palette,
                    onClick = {},
                    modifier = Modifier.testTag("menu"),
                )
            }
        }

        val settings = composeRule.onNodeWithTag("settings").getUnclippedBoundsInRoot()
        val menu = composeRule.onNodeWithTag("menu").getUnclippedBoundsInRoot()
        assertThat(settings.height).isEqualTo(menu.height)

        val settingsTitle = composeRule.onNodeWithText("Haptic feedback", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val menuTitle = composeRule.onNodeWithText("Theme", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        assertThat(settingsTitle.left).isEqualTo(menuTitle.left)

        // The divider's start inset is where the text begins, not under the icon.
        assertThat(NimazMenuDefaults.RowDividerInset).isEqualTo(menuTitle.left)
    }

    @Test
    fun `a plain navigation row says nothing about selection`() {
        composeRule.setThemedContent {
            NimazMenuItem(title = "About", onClick = {})
        }

        composeRule.onNodeWithText("About").assert(
            SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected)
        )
    }

    @Test
    fun `a selected row still says selected`() {
        composeRule.setThemedContent {
            NimazMenuItem(title = "Current", onClick = {}, selected = true)
        }

        composeRule.onNodeWithText("Current").assertIsSelected()
    }

    @Test
    fun `a radio row reports its role and both selection states`() {
        composeRule.setThemedContent {
            Column {
                NimazMenuItem(
                    title = "English",
                    onClick = {},
                    selected = true,
                    selectionRole = Role.RadioButton,
                )
                NimazMenuItem(
                    title = "Türkçe",
                    onClick = {},
                    selected = false,
                    selectionRole = Role.RadioButton,
                )
            }
        }

        composeRule.onNodeWithText("English").assertIsSelected()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
        composeRule.onNodeWithText("Türkçe").assertIsNotSelected()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
    }

    @Test
    fun `a disabled menu row dims its text instead of keeping it at full strength`() {
        composeRule.setThemedContent {
            Column {
                NimazMenuItem(title = "Usable", onClick = {})
                NimazMenuItem(title = "Qibla", subtitle = "Shortcut list is full", onClick = {}, enabled = false)
            }
        }

        composeRule.onNodeWithText("Qibla").assertIsNotEnabled()
        val enabledColour = textColour("Usable")
        val disabledColour = textColour("Qibla")
        assertThat(enabledColour.alpha).isWithin(0.01f).of(1f)
        assertThat(disabledColour.alpha).isLessThan(0.5f)
    }

    @Test
    fun `a disabled picker row keeps its radio semantics and cannot be chosen`() {
        var picked = 0
        composeRule.setThemedContent {
            Column {
                NimazMenuItem(
                    title = "On",
                    onClick = { picked++ },
                    selected = true,
                    enabled = false,
                    selectionRole = Role.RadioButton,
                    icon = Icons.Filled.Palette,
                )
                NimazMenuItem(
                    title = "Off",
                    onClick = { picked++ },
                    enabled = false,
                    selectionRole = Role.RadioButton,
                    leadingContent = { androidx.compose.material3.Text("TR") },
                )
            }
        }

        composeRule.onNodeWithText("On").assertIsSelected().assertIsNotEnabled()
        composeRule.onNodeWithText("Off").assertIsNotSelected().performClick()
        assertThat(picked).isEqualTo(0)
    }

    private fun textColour(text: String): Color {
        val node = composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
        return results.first().layoutInput.style.color
    }
}

/** The disabled row's *container* — it used to fill with a grey block (D4). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp")
class NimazDisabledMenuRowArtTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `a disabled menu row paints no container of its own`() {
        val bitmap = composeRule.drawToBitmap {
            NimazMenuItem(
                title = "Qibla",
                onClick = {},
                enabled = false,
                trailingIcon = null,
                modifier = Modifier.width(300.dp),
            )
        }

        // The row's right half carries no text or icon; over the black backdrop it must stay
        // black. The old disabled Card filled it with surfaceVariant.
        val density = composeRule.activity.resources.displayMetrics.density
        val sample = bitmap.region(
            left = (200 * density).toInt(),
            top = (8 * density).toInt(),
            w = (60 * density).toInt(),
            h = (8 * density).toInt(),
        )
        assertThat(sample.distinct()).containsExactly(android.graphics.Color.BLACK)
    }
}
