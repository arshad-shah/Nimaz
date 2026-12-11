package com.arshadshah.nimaz.presentation.components.atoms

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * A selected [NimazFilterChip] in the dark theme drew light amber text (#FFECB3) on amber
 * (#FFA000), about 1.6:1 — every filter chip in the app, the stepper's preset chips and the
 * Tasbih dhikr filters among them. [NimazFilterChipDefaults.colors] is what the chip draws (the
 * selected label also tints its check mark), so this holds it to WCAG's 4.5:1, selected and
 * unselected, in both themes.
 */
@RunWith(RobolectricTestRunner::class)
class NimazFilterChipContrastTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private class Resolved(val mode: ThemeMode, val chip: NimazFilterChipColors, val surface: Color)

    private fun resolve(): List<Resolved> {
        val out = mutableListOf<Resolved>()
        composeRule.setContent {
            listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { mode ->
                NimazTheme(themeMode = mode) {
                    out += Resolved(mode, NimazFilterChipDefaults.colors(), MaterialTheme.colorScheme.surface)
                }
            }
        }
        composeRule.waitForIdle()
        return out
    }

    private fun contrast(a: Color, b: Color): Double {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    @Test
    fun `a selected chip's label and check reach 4·5 to 1 in both themes`() {
        val resolved = resolve()
        assertWithMessage("both themes resolved").that(resolved.map { it.mode })
            .containsExactly(ThemeMode.LIGHT, ThemeMode.DARK)
        resolved.forEach { r ->
            val fill = r.chip.selectedContainer.compositeOver(r.surface)
            assertWithMessage("${r.mode} selected label").that(contrast(fill, r.chip.selectedLabel))
                .isAtLeast(4.5)
        }
    }

    @Test
    fun `an unselected chip's label reaches 4·5 to 1 in both themes`() {
        resolve().forEach { r ->
            val fill = r.chip.container.compositeOver(r.surface)
            assertWithMessage("${r.mode} unselected label").that(contrast(fill, r.chip.label))
                .isAtLeast(4.5)
        }
    }

    /** Fixing the text must not flatten the chip: selected still has a fill the unselected lacks. */
    @Test
    fun `a selected chip still reads as selected`() {
        resolve().forEach { r ->
            val selected = r.chip.selectedContainer.compositeOver(r.surface)
            val unselected = r.chip.container.compositeOver(r.surface)
            assertWithMessage("${r.mode} selected fill against the unselected one")
                .that(contrast(selected, unselected)).isAtLeast(1.1)
        }
    }
}
