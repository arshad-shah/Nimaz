package com.arshadshah.nimaz.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeDefaults
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeEmphasis
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.model.PrayerDisplayStatus
import com.arshadshah.nimaz.presentation.model.featureColor
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Text drawn in a tone has to be readable — WCAG's 4.5:1 for normal text.
 *
 * The SUCCESS and WARNING foregrounds were `Green 500` and `Amber 500` in both themes: 2.3:1 and
 * 2.2:1 on white, under 2:1 on their own SOFT tint. "On time", the outlined "Not recorded" badge,
 * a selected "Fasted" segment and the streak badge all drew in them. Light mode now resolves the
 * ink shades; dark mode, which already passed, is pinned unchanged.
 */
@RunWith(RobolectricTestRunner::class)
class NimazToneColorsContrastTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private fun contrast(a: Color, b: Color): Double {
        val la = a.luminance() + 0.05
        val lb = b.luminance() + 0.05
        return (maxOf(la, lb) / minOf(la, lb)).toDouble()
    }

    private val textTones = listOf(NimazTone.SUCCESS, NimazTone.WARNING, NimazTone.ERROR)

    @Test
    fun `light-mode tone text reads at 4_5 to 1 on the surface and on its own tint`() {
        val results = mutableMapOf<String, Double>()
        composeRule.setContent {
            NimazTheme(themeMode = ThemeMode.LIGHT) {
                val surfaces = mapOf(
                    "surface" to MaterialTheme.colorScheme.surface,
                    "surfaceContainer" to MaterialTheme.colorScheme.surfaceContainer,
                )
                textTones.forEach { tone ->
                    val fg = NimazToneColors.foreground(tone)
                    surfaces.forEach { (name, bg) -> results["$tone on $name"] = contrast(fg, bg) }
                    results["$tone on its container"] = contrast(fg, NimazToneColors.container(tone))
                    val soft = NimazBadgeDefaults.colors(tone, NimazBadgeEmphasis.SOFT)
                    results["$tone SOFT badge"] = contrast(soft.contentColor, soft.containerColor)
                    val outlined = NimazBadgeDefaults.colors(tone, NimazBadgeEmphasis.OUTLINED)
                    results["$tone OUTLINED badge"] =
                        contrast(outlined.contentColor, MaterialTheme.colorScheme.surface)
                }
            }
        }
        composeRule.waitForIdle()

        results.forEach { (what, ratio) ->
            assertWithMessage(what).that(ratio).isAtLeast(4.5)
        }
    }

    @Test
    fun `light-mode dot fills clear the 3 to 1 non-text bar`() {
        val results = mutableMapOf<String, Double>()
        composeRule.setContent {
            NimazTheme(themeMode = ThemeMode.LIGHT) {
                listOf(NimazTone.SUCCESS, NimazTone.WARNING).forEach { tone ->
                    results["$tone"] = contrast(NimazToneColors.fill(tone), MaterialTheme.colorScheme.surface)
                }
            }
        }
        composeRule.waitForIdle()

        results.forEach { (what, ratio) -> assertWithMessage(what).that(ratio).isAtLeast(3.0) }
    }

    @Test
    fun `dark mode keeps the bright success and warning`() {
        var success: Color? = null
        var warning: Color? = null
        composeRule.setContent {
            NimazTheme(themeMode = ThemeMode.DARK) {
                success = NimazToneColors.foreground(NimazTone.SUCCESS)
                warning = NimazToneColors.foreground(NimazTone.WARNING)
            }
        }
        composeRule.waitForIdle()

        assertThat(success).isEqualTo(NimazColors.Success)
        assertThat(warning).isEqualTo(NimazColors.Warning)
    }

    /**
     * "Late" and "Made up" both resolved to the primary colour, so the two pills were the same
     * teal. Made up is the qada purple, as it is everywhere else, and readable in both themes.
     */
    @Test
    fun `made up is painted apart from late, legibly, in both themes`() {
        val checks = mutableMapOf<String, Double>()
        var lightQada: Color? = null
        var lightLate: Color? = null
        composeRule.setContent {
            NimazTheme(themeMode = ThemeMode.LIGHT) {
                val qada = PrayerDisplayStatus.QADA.featureColor()!!
                lightQada = qada
                lightLate = NimazToneColors.foreground(NimazTone.ACCENT)
                val bed = qada.copy(alpha = 0.15f).compositeOver(MaterialTheme.colorScheme.surface)
                checks["light"] = contrast(qada, bed)
            }
            NimazTheme(themeMode = ThemeMode.DARK) {
                val qada = PrayerDisplayStatus.QADA.featureColor()!!
                val bed = qada.copy(alpha = 0.15f).compositeOver(MaterialTheme.colorScheme.surface)
                checks["dark"] = contrast(qada, bed)
            }
        }
        composeRule.waitForIdle()

        assertThat(lightQada).isNotEqualTo(lightLate)
        checks.forEach { (theme, ratio) -> assertWithMessage(theme).that(ratio).isAtLeast(4.5) }
    }

    @Test
    fun `only made up carries a feature colour`() {
        val painted = mutableListOf<PrayerDisplayStatus>()
        composeRule.setContent {
            NimazTheme(themeMode = ThemeMode.LIGHT) {
                PrayerDisplayStatus.entries.forEach { if (it.featureColor() != null) painted += it }
            }
        }
        composeRule.waitForIdle()

        assertThat(painted).containsExactly(PrayerDisplayStatus.QADA)
    }
}
