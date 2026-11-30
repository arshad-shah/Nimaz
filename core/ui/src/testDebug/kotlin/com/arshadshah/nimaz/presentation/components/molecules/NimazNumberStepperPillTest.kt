package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The stepper's pill: one rounded container, a filled 48dp button at each end, the value between.
 *
 * What this pins is what the restyle could quietly lose. The buttons are the whole control, so
 * they must stay real buttons — 48dp, a button role, a click action — and must stop at the
 * bounds. TalkBack has to hear *which* value a button moves ("Increase Fajr", not six identical
 * "Increase"s on the prayer offsets sheet). And the pill is wider than the old controls (two 48dp
 * buttons instead of two 32dp ones), so the case it can break is the narrowest one: a 360dp phone
 * at font scale 1.3, where it must leave the label its room and still show every digit.
 */
@RunWith(RobolectricTestRunner::class)
// Native graphics, because the 360dp test is about real text widths: under the legacy shadow
// canvas a glyph measures about a pixel, and every label "fits" anywhere.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp")
class NimazNumberStepperPillTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    @After
    fun resetFontScale() = RuntimeEnvironment.setFontScale(1f)

    private fun SemanticsNodeInteraction.widthDp(): Float =
        getUnclippedBoundsInRoot().let { (it.right - it.left).value }

    private fun SemanticsNodeInteraction.heightDp(): Float =
        getUnclippedBoundsInRoot().let { (it.bottom - it.top).value }

    private fun SemanticsNodeInteraction.textLayout(): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        val action = fetchSemanticsNode().config.getOrNull(SemanticsActions.GetTextLayoutResult)
        checkNotNull(action) { "node has no text layout" }.action?.invoke(results)
        return results.first()
    }

    /** Every glyph of the text is drawn inside the node that holds it. */
    private fun SemanticsNodeInteraction.assertShowsAllOfItsText() {
        val layout = textLayout()
        assertThat(layout.lineCount).isEqualTo(1)
        assertThat(layout.hasVisualOverflow).isFalse()
        val drawn = layout.getLineRight(0) - layout.getLineLeft(0)
        assertThat(drawn).isAtMost(fetchSemanticsNode().size.width.toFloat())
    }

    /**
     * A wrapped label breaks only between words, and every line is drawn inside its node. (Not
     * `hasVisualOverflow`: a `Text` narrower than its maximum reports its paragraph's width as
     * overflow even when every glyph is inside.)
     */
    private fun SemanticsNodeInteraction.assertWrapsOnlyBetweenWords() {
        val layout = textLayout()
        val text = layout.layoutInput.text.text
        for (line in 0 until layout.lineCount) {
            assertThat(layout.getLineRight(line)).isAtMost(fetchSemanticsNode().size.width.toFloat() + 0.5f)
            if (line < layout.lineCount - 1) {
                val end = layout.getLineEnd(line)
                assertWithMessage("line $line of \"$text\" ends inside a word")
                    .that(text[end - 1].isWhitespace() || text.getOrNull(end)?.isWhitespace() == true)
                    .isTrue()
            }
        }
    }

    @Test
    fun `both buttons are at least 48dp, are buttons, and can be clicked`() {
        composeRule.setThemedContent {
            Column {
                NimazNumberStepper(value = 3, onValueChange = {}, label = "Inline", minValue = 0, maxValue = 9)
                NimazNumberStepper(
                    value = 3, onValueChange = {}, label = "Spread", minValue = 0, maxValue = 9,
                    variant = NimazNumberStepperVariant.SPREAD,
                )
            }
        }

        listOf("Decrease Inline", "Increase Inline", "Decrease Spread", "Increase Spread").forEach { name ->
            val button = composeRule.onNodeWithContentDescription(name)
            assertThat(button.widthDp()).isAtLeast(48f)
            assertThat(button.heightDp()).isAtLeast(48f)
            assertThat(button.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Role))
                .isEqualTo(Role.Button)
            button.assertHasClickAction()
        }
    }

    @Test
    fun `the buttons name the value they move`() {
        // A labelContent row has no label string, so it says what to announce.
        composeRule.setThemedContent {
            Column {
                NimazNumberStepper(value = 0, onValueChange = {}, label = "Fajr", minValue = -30, maxValue = 30)
                NimazNumberStepper(
                    value = 0, onValueChange = {}, minValue = -30, maxValue = 30,
                    labelContent = { Text("Dhuhr, 1:17 PM") }, accessibilityLabel = "Dhuhr",
                )
            }
        }

        composeRule.onNodeWithContentDescription("Decrease Fajr").assertExists()
        composeRule.onNodeWithContentDescription("Increase Fajr").assertExists()
        composeRule.onNodeWithContentDescription("Decrease Dhuhr").assertExists()
        composeRule.onNodeWithContentDescription("Increase Dhuhr").assertExists()
    }

    @Test
    fun `the buttons are disabled at min and at max, and enabled between`() {
        composeRule.setThemedContent {
            Column {
                NimazNumberStepper(value = 0, onValueChange = {}, label = "Floor", minValue = 0, maxValue = 5)
                NimazNumberStepper(value = 5, onValueChange = {}, label = "Ceiling", minValue = 0, maxValue = 5)
            }
        }

        composeRule.onNodeWithContentDescription("Decrease Floor").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Increase Floor").assertIsEnabled()
        composeRule.onNodeWithContentDescription("Decrease Ceiling").assertIsEnabled()
        composeRule.onNodeWithContentDescription("Increase Ceiling").assertIsNotEnabled()
    }

    @Test
    fun `holding a button keeps stepping, and a tap steps once`() {
        var v = 10
        composeRule.setThemedContent {
            var state by remember { mutableStateOf(10) }
            NimazNumberStepper(
                value = state, onValueChange = { state = it; v = it },
                label = "Count", minValue = 0, maxValue = 100,
            )
        }

        composeRule.onNodeWithContentDescription("Increase Count").performClick()
        composeRule.waitForIdle()
        assertThat(v).isEqualTo(11)

        val increase = composeRule.onNodeWithContentDescription("Increase Count")
        increase.performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(1_500)
        increase.performTouchInput { up() }
        composeRule.waitForIdle()

        // 400ms before the first repeat, then faster each time: several steps in 1.5s.
        assertThat(v).isAtLeast(14)
        val held = v
        // The release that ends a hold is not one more step.
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()
        assertThat(v).isEqualTo(held)
    }

    @Test
    fun `the preset matching the value is selected, and a preset sets the value`() {
        val reported = mutableListOf<Int>()
        composeRule.setThemedContent {
            NimazNumberStepper(
                value = 100, onValueChange = { reported += it },
                variant = NimazNumberStepperVariant.SPREAD,
                minValue = 1, maxValue = 500,
                presets = listOf(33, 99, 100, 1000),
            )
        }

        composeRule.onNode(hasText("100") and isSelectable()).assertIsSelected()
        composeRule.onNode(hasText("33") and isSelectable()).assertIsNotSelected()

        composeRule.onNode(hasText("33") and isSelectable()).performClick()
        // A preset past the bound is clamped like any other value.
        composeRule.onNode(hasText("1000") and isSelectable()).performClick()

        assertThat(reported).containsExactly(33, 500).inOrder()
    }

    @Test
    fun `no presets draws no chips`() {
        composeRule.setThemedContent {
            NimazNumberStepper(value = 33, onValueChange = {}, variant = NimazNumberStepperVariant.SPREAD)
        }

        composeRule.onNode(isSelectable()).assertDoesNotExist()
    }

    @Test
    fun `the value box shows all of +200 and of 1000`() {
        composeRule.setThemedContent {
            Column {
                NimazNumberStepper(value = 200, onValueChange = {}, label = "Signed", minValue = -200, maxValue = 200)
                NimazNumberStepper(
                    value = 1000, onValueChange = {}, minValue = 1, maxValue = 1000,
                    variant = NimazNumberStepperVariant.SPREAD, size = NimazNumberStepperSize.MEDIUM,
                )
                NimazNumberStepper(value = 1000, onValueChange = {}, editable = false, label = "Fixed", minValue = 0, maxValue = 1000)
            }
        }

        composeRule.onNode(hasText("+200") and hasSetTextAction()).assertShowsAllOfItsText()
        composeRule.onNode(hasText("1000") and hasSetTextAction()).assertShowsAllOfItsText()
        composeRule.onNode(hasText("1000") and !hasSetTextAction()).assertShowsAllOfItsText()
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun `at 360dp and font scale 1·3 an inline row clips neither its label nor its pill`() {
        RuntimeEnvironment.setFontScale(1.3f)
        var fontScale = 0f
        composeRule.setThemedContent {
            fontScale = LocalDensity.current.fontScale
            // A settings page's own 16dp gutter, then the row's 16dp inset inside its card.
            Column(Modifier.padding(horizontal = 16.dp)) {
                NimazNumberStepper(
                    value = 120, onValueChange = {}, label = "Lead time",
                    formatValue = { "$it min" }, minValue = 15, maxValue = 120, step = 15,
                )
                NimazNumberStepper(
                    value = 200, onValueChange = {}, label = "Results per source",
                    minValue = 10, maxValue = 200, step = 10,
                )
                NimazNumberStepper(value = -2, onValueChange = {}, label = "Adjust Hijri date", minValue = -2, maxValue = 2)
            }
        }
        assertThat(fontScale).isWithin(0.001f).of(1.3f)

        val screen = composeRule.onRoot().getUnclippedBoundsInRoot().right.value
        listOf(
            Triple("Lead time", "120 min", "Increase Lead time"),
            Triple("Results per source", "200", "Increase Results per source"),
            Triple("Adjust Hijri date", "-2", "Increase Adjust Hijri date"),
        ).forEach { (label, value, plus) ->
            val labelNode = composeRule.onNodeWithText(label)
            val minus = composeRule.onNodeWithContentDescription(plus.replace("Increase", "Decrease"))
                .getUnclippedBoundsInRoot()
            val plusBounds = composeRule.onNodeWithContentDescription(plus).getUnclippedBoundsInRoot()

            // The label keeps a readable width and every line of it is drawn.
            assertThat(labelNode.widthDp()).isAtLeast(56f)
            labelNode.assertWrapsOnlyBetweenWords()
            assertThat(labelNode.getUnclippedBoundsInRoot().right.value).isAtMost(minus.left.value)
            // The pill ends inside the screen.
            assertThat(plusBounds.right.value).isAtMost(screen)
            composeRule.onNode(hasText(value) and hasSetTextAction()).assertShowsAllOfItsText()
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun `a label whose longest word will not fit beside the pill goes above it, whole`() {
        // In a Worship reminder's accordion at 360dp and font scale 1.3 the pill left "Timing"
        // less than one word of room, and the label broke inside the word: "Timin / g". A label
        // never breaks a word; when one word will not fit, the pill moves under the label.
        RuntimeEnvironment.setFontScale(1.3f)
        composeRule.setThemedContent {
            Column(Modifier.padding(horizontal = 48.dp)) {
                NimazNumberStepper(
                    value = 60, onValueChange = {}, label = "Benachrichtigungsvorlauf",
                    formatValue = { "$it Min." }, minValue = 0, maxValue = 120, step = 5,
                )
            }
        }

        val label = composeRule.onNodeWithText("Benachrichtigungsvorlauf")
        val minus = composeRule.onNodeWithContentDescription("Decrease Benachrichtigungsvorlauf")
            .getUnclippedBoundsInRoot()
        val plus = composeRule.onNodeWithContentDescription("Increase Benachrichtigungsvorlauf")
            .getUnclippedBoundsInRoot()
        assertThat(label.textLayout().lineCount).isEqualTo(1)
        label.assertWrapsOnlyBetweenWords()
        assertThat(label.getUnclippedBoundsInRoot().bottom.value).isAtMost(minus.top.value)
        assertThat(plus.right.value).isAtMost(composeRule.onRoot().getUnclippedBoundsInRoot().right.value - 48f + 0.5f)
    }

    @Test
    fun `a short label stays beside the pill`() {
        composeRule.setThemedContent {
            NimazNumberStepper(value = 1, onValueChange = {}, label = "Times", minValue = 2, maxValue = 20)
        }

        val label = composeRule.onNodeWithText("Times").getUnclippedBoundsInRoot()
        val minus = composeRule.onNodeWithContentDescription("Decrease Times").getUnclippedBoundsInRoot()
        assertThat(label.right.value).isAtMost(minus.left.value)
        assertThat(label.top.value).isLessThan(minus.bottom.value)
        assertThat(label.bottom.value).isGreaterThan(minus.top.value)
    }

    @Test
    fun `the button fill contrasts with its icon in both themes`() {
        val pairs = mutableListOf<Pair<Color, Color>>()
        composeRule.setContent {
            listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { mode ->
                NimazTheme(themeMode = mode) {
                    pairs += MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                }
            }
        }
        composeRule.waitForIdle()

        assertThat(pairs).hasSize(2)
        pairs.forEach { (fill, icon) ->
            val (hi, lo) = listOf(fill.luminance(), icon.luminance()).sortedDescending()
            assertThat((hi + 0.05f) / (lo + 0.05f)).isAtLeast(4.5f)
        }
    }

    /**
     * The khatam form's daily target passed "Ayahs per day" as its label, and SPREAD never draws
     * a label — the unit was nowhere on the screen. A `unit` is drawn under the value, inside the
     * pill and between the buttons.
     */
    @Test
    fun `a full-width stepper shows its unit under the value`() {
        composeRule.setThemedContent {
            NimazNumberStepper(
                value = 20, onValueChange = {}, variant = NimazNumberStepperVariant.SPREAD,
                label = "Ayahs per day", unit = "Ayahs per day", minValue = 1, maxValue = 1000,
            )
        }

        val unit = composeRule.onNodeWithText("Ayahs per day").getUnclippedBoundsInRoot()
        val value = composeRule.onNode(hasText("20") and hasSetTextAction()).getUnclippedBoundsInRoot()
        val minus = composeRule.onNodeWithContentDescription("Decrease Ayahs per day").getUnclippedBoundsInRoot()
        val plus = composeRule.onNodeWithContentDescription("Increase Ayahs per day").getUnclippedBoundsInRoot()
        assertThat(unit.top.value).isAtLeast(value.bottom.value - 0.5f)
        assertThat(((unit.left + unit.right) / 2).value).isWithin(1f).of(((value.left + value.right) / 2).value)
        assertThat(unit.left.value).isAtLeast(minus.right.value)
        assertThat(unit.right.value).isAtMost(plus.left.value)
    }

    /** The other SPREAD callers pass a label only to name the buttons; it stays undrawn. */
    @Test
    fun `a full-width stepper with only a label draws no text for it`() {
        composeRule.setThemedContent {
            NimazNumberStepper(
                value = 33, onValueChange = {}, variant = NimazNumberStepperVariant.SPREAD,
                label = "Target Count", minValue = 1,
            )
        }

        composeRule.onNodeWithText("Target Count").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Increase Target Count").assertExists()
    }

    /**
     * The accent value (Add preset's "Target count") was Material amber on the light grey pill,
     * about 1.6:1. It holds 4.5:1 against the pill in both themes.
     */
    @Test
    fun `the accent value contrasts with the pill in both themes`() {
        val pairs = mutableListOf<Triple<ThemeMode, Color, Color>>()
        composeRule.setContent {
            listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { mode ->
                NimazTheme(themeMode = mode) {
                    pairs += Triple(
                        mode,
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        NimazNumberStepperDefaults.valueColor(NimazNumberStepperType.ACCENT),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        assertThat(pairs).hasSize(2)
        pairs.forEach { (mode, pill, value) ->
            val (hi, lo) = listOf(pill.luminance(), value.luminance()).sortedDescending()
            assertWithMessage("$mode accent value on the pill")
                .that((hi + 0.05f) / (lo + 0.05f)).isAtLeast(4.5f)
        }
    }
}
