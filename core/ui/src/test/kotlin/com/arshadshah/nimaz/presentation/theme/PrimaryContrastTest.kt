package com.arshadshah.nimaz.presentation.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Filled buttons are `onPrimary` text on `primary` (U1). In the light theme that was white on
 * Teal 500, 2.49:1 — under WCAG's 4.5:1 for body text, so every Save, Enable and Try again was
 * hard to read outdoors. The dark theme's pair already passed and must not move.
 */
class PrimaryContrastTest {

    private fun contrast(a: Color, b: Color): Double {
        val la = a.luminance() + 0.05
        val lb = b.luminance() + 0.05
        return maxOf(la, lb).toDouble() / minOf(la, lb)
    }

    @Test
    fun `light theme primary carries its onPrimary text at 4_5 to 1 or better`() {
        assertThat(contrast(md_theme_light_primary, md_theme_light_onPrimary)).isAtLeast(4.5)
    }

    @Test
    fun `dark theme primary is unchanged and still passes`() {
        assertThat(md_theme_dark_primary).isEqualTo(NimazColors.PrimaryLight)
        assertThat(contrast(md_theme_dark_primary, md_theme_dark_onPrimary)).isAtLeast(4.5)
    }
}
