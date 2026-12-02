package com.arshadshah.nimaz.presentation.components.organisms

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * U6. Home's warning banners sat in a pager pinned at 72dp. A banner with a title, a two-line
 * message and an action needs more than that at 1.0x text, so its message lost its second line
 * — and at 1.5x most of it. The carousel now takes the height of its tallest banner.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp", fontScale = 1.5f)
class HomeBannerCarouselLargeTextTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val message =
        "Turn on notifications so Nimaz can remind you at each prayer time and before it."

    @Test
    fun `at large text the whole message is inside the banner`() {
        composeRule.setThemedContent {
            HomeBannerCarousel(
                banners = listOf(
                    HomeBannerItem(
                        id = "notifications",
                        icon = Icons.Default.Notifications,
                        title = "Notifications are off",
                        variant = HomeBannerVariant.WARNING,
                        subtitle = message,
                        actionLabel = "Enable",
                        onAction = {},
                    ),
                    HomeBannerItem(
                        id = "location",
                        icon = Icons.Default.LocationOn,
                        title = "Location permission needed",
                        variant = HomeBannerVariant.WARNING,
                        subtitle = "Short.",
                        actionLabel = "Grant",
                        onAction = {},
                    ),
                )
            )
        }

        val node = composeRule.onNodeWithText(message, useUnmergedTree = true)
        val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        node.fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult]
            .action?.invoke(layouts)
        val layout = layouts.single()

        // Not squeezed vertically, and not cut short with an ellipsis.
        assertThat(layout.didOverflowHeight).isFalse()
        assertThat(layout.isLineEllipsized(layout.lineCount - 1)).isFalse()
        // And the banner around it is not clipped by the carousel.
        val drawn = node.getBoundsInRoot()
        val full = node.getUnclippedBoundsInRoot()
        assertThat(drawn.bottom.value).isWithin(0.5f).of(full.bottom.value)
    }
}
