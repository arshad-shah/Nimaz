package com.arshadshah.nimaz.presentation.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * U2. The fasting make-up and qada summary cards set white text on an Orange 500 -> 600
 * gradient: 2.9:1 at the bright end, 3.6:1 at the dark one, both under WCAG's 4.5:1. The
 * gradient they share now passes at every stop, in both themes (the card is the same in each).
 */
class WarningCardContrastTest {

    private fun contrast(a: Color, b: Color): Double {
        val la = a.luminance() + 0.05
        val lb = b.luminance() + 0.05
        return maxOf(la, lb).toDouble() / minOf(la, lb)
    }

    @Test
    fun `white text reads at 4_5 to 1 on every stop of the warning card gradient`() {
        NimazColors.WarningCardGradient.forEach { stop ->
            assertThat(contrast(Color.White, stop)).isAtLeast(4.5)
        }
    }

    @Test
    fun `the old orange pair did not`() {
        // Kept to show what was wrong: Asr orange and OrangeDark under white text.
        assertThat(contrast(Color.White, NimazColors.PrayerColors.Asr)).isLessThan(4.5)
        assertThat(contrast(Color.White, NimazColors.OrangeDark)).isLessThan(4.5)
    }
}
