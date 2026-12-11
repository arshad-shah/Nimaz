package com.arshadshah.nimaz.presentation.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import com.arshadshah.nimaz.presentation.components.molecules.NimazDetailPlaceholder
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** U9: the content-width helper caps and centres on a tablet and leaves a phone alone. */
@RunWith(RobolectricTestRunner::class)
class NimazLayoutTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land")
    fun `on a tablet the content is capped and centred`() {
        composeRule.setThemedContent {
            Box(Modifier.fillMaxSize().nimazContentWidth(AdaptiveSpacing.maxContentWidth()).testTag("c"))
        }

        val bounds = composeRule.onNodeWithTag("c").getUnclippedBoundsInRoot()
        assertThat(bounds.width).isEqualTo(800.dp)
        assertThat(bounds.left).isEqualTo(240.dp)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `on a phone it fills the width`() {
        composeRule.setThemedContent {
            Box(Modifier.fillMaxSize().nimazContentWidth(AdaptiveSpacing.maxFormWidth()).testTag("c"))
        }

        assertThat(composeRule.onNodeWithTag("c").getUnclippedBoundsInRoot().width).isEqualTo(411.dp)
    }

    @Test
    fun `an unspecified cap is no cap`() {
        composeRule.setThemedContent {
            Box(Modifier.fillMaxSize().nimazContentWidth(Dp.Unspecified).testTag("c"))
        }

        assertThat(composeRule.onNodeWithTag("c").getUnclippedBoundsInRoot().left).isEqualTo(0.dp)
    }

    @Test
    fun `the placeholder takes its own icon and message`() {
        composeRule.setThemedContent {
            NimazDetailPlaceholder(
                title = "Choose a setting",
                icon = Icons.Default.Settings,
                message = "Pick one on the left.",
            )
        }

        composeRule.onNodeWithText("Pick one on the left.").assertExists()
    }

    @Test
    fun `grid cells compare by their parameters`() {
        assertThat(NimazGridCells(2, 200.dp)).isEqualTo(NimazGridCells(2, 200.dp))
        assertThat(NimazGridCells(2, 200.dp).hashCode()).isEqualTo(NimazGridCells(2, 200.dp).hashCode())
        assertThat(NimazGridCells(2, 200.dp)).isNotEqualTo(NimazGridCells(3, 200.dp))
        assertThat(NimazGridCells(2, 200.dp)).isNotEqualTo(NimazGridCells(2, 100.dp))
        assertThat(NimazGridCells(2, 200.dp)).isNotEqualTo("2")
    }
}
