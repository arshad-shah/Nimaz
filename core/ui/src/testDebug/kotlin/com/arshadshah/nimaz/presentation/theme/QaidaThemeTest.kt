package com.arshadshah.nimaz.presentation.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.onRoot
import com.arshadshah.nimaz.domain.model.QaidaMarkFamily
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class QaidaThemeTest {
    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `medallion state has three entries`() {
        assertThat(QaidaMedallionState.entries).hasSize(3)
        assertThat(QaidaMedallionState.entries).containsExactly(
            QaidaMedallionState.DONE,
            QaidaMedallionState.CURRENT,
            QaidaMedallionState.LOCKED,
        )
    }

    @Test
    fun `rememberQaidaPalette derives colours from material scheme`() {
        var captured: QaidaPalette? = null
        var scheme: ColorScheme? = null
        composeRule.setThemedContent {
            scheme = MaterialTheme.colorScheme
            captured = rememberQaidaPalette()
        }
        composeRule.waitForIdle()
        composeRule.onRoot().assertExists()

        val palette = captured!!
        val c = scheme!!
        assertThat(palette.done).isEqualTo(c.secondary)
        assertThat(palette.current).isEqualTo(c.primary)
        assertThat(palette.locked).isEqualTo(c.surfaceVariant)
        assertThat(palette.trailLocked).isEqualTo(c.outline)
    }

    @Test
    fun `each mark family has its own colour, a step lighter in dark theme`() {
        val light = mutableMapOf<QaidaMarkFamily, Color>()
        val dark = mutableMapOf<QaidaMarkFamily, Color>()
        composeRule.setContent {
            CompositionLocalProvider(LocalIsDarkTheme provides false) {
                QaidaMarkFamily.entries.forEach { light[it] = QaidaMarkColors.of(it) }
            }
            CompositionLocalProvider(LocalIsDarkTheme provides true) {
                QaidaMarkFamily.entries.forEach { dark[it] = QaidaMarkColors.of(it) }
            }
        }
        composeRule.waitForIdle()

        // One colour, one meaning: six families, six colours, in both themes.
        assertThat(light.values.toSet()).hasSize(QaidaMarkFamily.entries.size)
        assertThat(dark.values.toSet()).hasSize(QaidaMarkFamily.entries.size)
        // Red says "a", blue "i", green "u".
        assertThat(light.getValue(QaidaMarkFamily.A)).isEqualTo(NimazPalette.Red600)
        assertThat(light.getValue(QaidaMarkFamily.I)).isEqualTo(NimazPalette.Blue600)
        assertThat(light.getValue(QaidaMarkFamily.U)).isEqualTo(NimazPalette.Green600)
        QaidaMarkFamily.entries.forEach { family ->
            assertThat(dark.getValue(family).luminance()).isGreaterThan(light.getValue(family).luminance())
        }
    }
}
