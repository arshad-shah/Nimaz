package com.arshadshah.nimaz.presentation.components.atoms

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.NimazToneColors
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NimazOptionGroupTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val purple = Color(0xFF6A1B9A)

    private val options = listOf(
        NimazOption("Fasted", Icons.Default.Check, NimazTone.SUCCESS),
        NimazOption("Not fasting", selectedTone = NimazTone.NEUTRAL),
        NimazOption("Exempt", selectedTone = NimazTone.WARNING),
        NimazOption("Made up", selectedColor = purple),
    )

    @Test
    fun `an option defaults to teal and no colour or description of its own`() {
        val option = NimazOption("Any")
        assertThat(option.selectedTone).isEqualTo(NimazTone.ACCENT)
        assertThat(option.selectedColor).isNull()
        assertThat(option.icon).isNull()
        assertThat(option.contentDescription).isNull()
    }

    @Test
    fun `sizes and widths are complete`() {
        assertThat(NimazOptionGroupSize.entries).hasSize(2)
        assertThat(NimazOptionGroupWidth.entries).hasSize(2)
        assertThat(NimazOptionGroupDefaults.MinButtonHeight).isEqualTo(48.dp)
    }

    @Test
    fun `the selected option reports itself as selected and the others do not`() {
        composeRule.setThemedContent {
            NimazOptionGroup(options = options, selectedIndex = 3, onSelect = {})
        }
        composeRule.onNodeWithText("Made up").assertIsSelected()
        composeRule.onNodeWithText("Fasted").assertIsNotSelected()
        composeRule.onNodeWithText("Exempt").assertIsNotSelected()
    }

    @Test
    fun `a null or out-of-range selection selects nothing`() {
        composeRule.setThemedContent {
            Row {
                NimazOptionGroup(options = options.take(2), selectedIndex = null, onSelect = {})
            }
        }
        composeRule.onNodeWithText("Fasted").assertIsNotSelected()
        composeRule.onNodeWithText("Not fasting").assertIsNotSelected()
    }

    @Test
    fun `an index past the end selects nothing and does not crash`() {
        composeRule.setThemedContent {
            NimazOptionGroup(options = options.take(2), selectedIndex = 9, onSelect = {})
        }
        composeRule.onNodeWithText("Fasted").assertIsNotSelected()
    }

    @Test
    fun `each button is a radio button, not a checkbox`() {
        composeRule.setThemedContent {
            NimazOptionGroup(options = options, selectedIndex = 0, onSelect = {})
        }
        composeRule.onNodeWithText("Fasted")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            // The ToggleButton's own "checked" state would make TalkBack say "checked", which
            // describes a switch; it must be gone.
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ToggleableState))
    }

    @Test
    fun `the group is a selectable group`() {
        composeRule.setThemedContent {
            NimazOptionGroup(options = options, selectedIndex = 0, onSelect = {})
        }
        composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup))
            .assertExists()
    }

    @Test
    fun `tapping an option emits its index`() {
        var observed: Int? = null
        composeRule.setThemedContent {
            NimazOptionGroup(options = options, selectedIndex = null, onSelect = { observed = it })
        }
        composeRule.onNodeWithText("Exempt").performClick()
        assertThat(observed).isEqualTo(2)
    }

    @Test
    fun `tapping the selected option still emits, so a caller can clear it`() {
        var observed: Int? = null
        composeRule.setThemedContent {
            NimazOptionGroup(options = options, selectedIndex = 0, onSelect = { observed = it })
        }
        composeRule.onNodeWithText("Fasted").performClick()
        assertThat(observed).isEqualTo(0)
    }

    @Test
    fun `the accessibility click action selects too`() {
        var observed: Int? = null
        composeRule.setThemedContent {
            NimazOptionGroup(options = options, selectedIndex = null, onSelect = { observed = it })
        }
        composeRule.onNodeWithText("Not fasting").performSemanticsAction(SemanticsActions.OnClick)
        assertThat(observed).isEqualTo(1)
    }

    @Test
    fun `a disabled group is announced disabled and does not emit`() {
        var observed: Int? = null
        composeRule.setThemedContent {
            NimazOptionGroup(
                options = options,
                selectedIndex = 1,
                onSelect = { observed = it },
                enabled = false,
            )
        }
        composeRule.onNodeWithText("Fasted").assertIsNotEnabled().assertHasNoClickAction()
        // The choice stays readable while inert.
        composeRule.onNodeWithText("Not fasting").assertIsSelected()
        composeRule.onNodeWithText("Fasted").performClick()
        assertThat(observed).isNull()
    }

    @Test
    fun `a content description replaces the label for TalkBack`() {
        composeRule.setThemedContent {
            NimazOptionGroup(
                options = listOf(NimazOption("1×", contentDescription = "Normal speed")),
                selectedIndex = 0,
                onSelect = {},
            )
        }
        composeRule.onNodeWithContentDescription("Normal speed").assertIsSelected()
    }

    @Test
    fun `every button is at least 48 dp tall, in both sizes and widths`() {
        composeRule.setThemedContent {
            Row {
                NimazOptionGroup(
                    options = listOf(NimazOption("Small")),
                    selectedIndex = 0,
                    onSelect = {},
                    size = NimazOptionGroupSize.SMALL,
                    width = NimazOptionGroupWidth.WRAP,
                )
                NimazOptionGroup(
                    options = listOf(NimazOption("Medium"), NimazOption("Fill")),
                    selectedIndex = 0,
                    onSelect = {},
                    modifier = Modifier.width(200.dp),
                )
            }
        }
        composeRule.onNodeWithText("Small").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Medium").assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `a long label in a narrow button is still shown whole, on two lines`() {
        composeRule.setThemedContent {
            NimazOptionGroup(
                options = listOf(
                    NimazOption("Tepat pada masa"),
                    NimazOption("Lewat"),
                    NimazOption("Terlepas"),
                    NimazOption("Diganti"),
                ),
                selectedIndex = 0,
                onSelect = {},
                modifier = Modifier.width(296.dp),
            )
        }
        composeRule.onNodeWithText("Tepat pada masa").assertExists()
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `a selected option fills with its tone, or its own colour, and an unselected one is neutral`() {
        lateinit var success: NimazOptionColors
        lateinit var accent: NimazOptionColors
        lateinit var custom: NimazOptionColors
        lateinit var unselected: NimazOptionColors
        var expectedSuccess = Color.Unspecified
        var expectedAccent = Color.Unspecified
        var bed = Color.Unspecified
        composeRule.setContent {
            NimazTheme(themeMode = ThemeMode.LIGHT) {
                success = optionColors(options[0], selected = true)
                accent = optionColors(NimazOption("Teal"), selected = true)
                custom = optionColors(options[3], selected = true)
                unselected = optionColors(options[0], selected = false)
                expectedSuccess = NimazToneColors.foreground(NimazTone.SUCCESS)
                expectedAccent = MaterialTheme.colorScheme.primary
                bed = MaterialTheme.colorScheme.surfaceContainerHigh
            }
        }
        composeRule.waitForIdle()
        assertThat(success.container).isEqualTo(expectedSuccess)
        assertThat(accent.container).isEqualTo(expectedAccent)
        assertThat(custom.container).isEqualTo(purple)
        assertThat(unselected.container).isEqualTo(bed)
        // Disabled: the selected fill fades, the neutral bed does not.
        assertThat(success.disabledContainer.alpha).isLessThan(1f)
        assertThat(unselected.disabledContainer).isEqualTo(bed)
        assertThat(unselected.disabledContent.alpha).isLessThan(1f)
    }

    @Test
    fun `the label on every selected fill is readable, light and dark`() {
        val tones = listOf(
            NimazOption("a", selectedTone = NimazTone.ACCENT),
            NimazOption("b", selectedTone = NimazTone.SUCCESS),
            NimazOption("c", selectedTone = NimazTone.WARNING),
            NimazOption("d", selectedTone = NimazTone.ERROR),
            NimazOption("e", selectedTone = NimazTone.NEUTRAL),
            NimazOption("f", selectedColor = purple),
        )
        val resolved = mutableListOf<NimazOptionColors>()
        composeRule.setContent {
            NimazTheme(themeMode = ThemeMode.LIGHT) { tones.forEach { resolved += optionColors(it, true) } }
            NimazTheme(themeMode = ThemeMode.DARK) { tones.forEach { resolved += optionColors(it, true) } }
        }
        composeRule.waitForIdle()
        assertThat(resolved).isNotEmpty()
        resolved.forEach { colors ->
            val fill = colors.container.compositeOver(Color.White)
            assertThat(NimazPillDefaults.contrastRatio(colors.content, fill)).isAtLeast(4.5f)
        }
    }

    /** Lays [label] out [widthDp] wide, two lines at most, and returns the size it settled on. */
    private fun autoSized(label: String, widthDp: Int, auto: WholeWordAutoSize = WholeWordAutoSize(10.sp, 14.sp)): TextUnit {
        var result = TextUnit.Unspecified
        composeRule.setContent {
            androidx.compose.foundation.text.BasicText(
                text = label,
                modifier = Modifier.width(widthDp.dp),
                style = TextStyle(fontSize = 14.sp),
                maxLines = 2,
                autoSize = auto,
                onTextLayout = { result = it.layoutInput.style.fontSize },
            )
        }
        composeRule.waitForIdle()
        return result
    }

    @Test
    fun `a label that fits keeps its full size`() {
        assertThat(autoSized("Late", widthDp = 200)).isEqualTo(14.sp)
    }

    @Test
    fun `a label that wraps at a space keeps its full size`() {
        assertThat(autoSized("Nicht gefastet", widthDp = 70)).isEqualTo(14.sp)
    }

    @Test
    fun `a word wider than its button shrinks instead of breaking`() {
        val size = autoSized("Pünktlich", widthDp = 52)
        assertThat(size.value).isLessThan(14f)
        assertThat(size.value).isAtLeast(10f)
    }

    @Test
    fun `a word that fits at no size gets the floor`() {
        assertThat(autoSized("Donaudampfschifffahrt", widthDp = 20)).isEqualTo(10.sp)
    }

    @Test
    fun `two auto-sizes with the same bounds are equal, so the text does not re-measure`() {
        assertThat(WholeWordAutoSize(10.sp, 14.sp)).isEqualTo(WholeWordAutoSize(10.sp, 14.sp))
        assertThat(WholeWordAutoSize(10.sp, 14.sp).hashCode()).isEqualTo(WholeWordAutoSize(10.sp, 14.sp).hashCode())
    }

    @Test
    fun `a break inside a word is caught, a break at a space is not`() {
        var spaced = false
        var midWord = true
        composeRule.setContent {
            val measurer = rememberTextMeasurer()
            val px = with(LocalDensity.current) { 50.dp.roundToPx() }
            val style = TextStyle(fontSize = 14.sp)
            spaced = measurer.measure("Abc defg", style, constraints = Constraints(maxWidth = px)).keepsWordsWhole("Abc defg")
            midWord = measurer.measure("Abcdefghijkl", style, constraints = Constraints(maxWidth = px)).keepsWordsWhole("Abcdefghijkl")
        }
        composeRule.waitForIdle()
        assertThat(spaced).isTrue()
        assertThat(midWord).isFalse()
    }
}
