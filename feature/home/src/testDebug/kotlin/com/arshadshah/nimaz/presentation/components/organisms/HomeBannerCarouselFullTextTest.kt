package com.arshadshah.nimaz.presentation.components.organisms

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.text.TextLayoutResult
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Home's banner carousel takes the height of its tallest page (U6), so nothing in it needs a line
 * cap — and the 4-line one it kept cut a long message short with an "…". Real text measurement
 * (`GraphicsMode.NATIVE`) on a small phone at 130% text; the legacy shadow lays every string out
 * on one line and never reaches a cap.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp", fontScale = 1.3f)
class HomeBannerCarouselFullTextTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val longMessage =
        "Battery optimisation is on for Nimaz. Android may hold back or skip prayer reminders " +
            "while the phone is idle, so the adhan can arrive late or not at all. Turn it off for " +
            "Nimaz so every prayer time, the reminder before it and the Jumu'ah reminder on " +
            "Fridays reach you on time, even overnight."

    private fun long(id: String = "battery") = HomeBannerItem(
        id = id,
        icon = Icons.Default.BatteryAlert,
        title = "Battery optimisation is on",
        variant = HomeBannerVariant.WARNING,
        subtitle = longMessage,
        actionLabel = "Fix",
        onAction = {},
    )

    @Test
    fun `one long banner shows its whole message`() {
        composeRule.setThemedContent { HomeBannerCarousel(banners = listOf(long())) }

        val node = composeRule.onNodeWithText(longMessage, useUnmergedTree = true)
        val layouts = mutableListOf<TextLayoutResult>()
        node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.single()
        val last = layout.lineCount - 1

        assertWithMessage("lines=${layout.lineCount}; ends at ${layout.getLineEnd(last, true)} of ${longMessage.length}")
            .that(layout.isLineEllipsized(last)).isFalse()
        assertWithMessage("didOverflowHeight").that(layout.didOverflowHeight).isFalse()
        assertWithMessage("didOverflowWidth").that(layout.didOverflowWidth).isFalse()
        // And the carousel does not clip the banner around it.
        assertThat(node.getBoundsInRoot().bottom.value)
            .isWithin(0.5f).of(node.getUnclippedBoundsInRoot().bottom.value)
    }

    @Test
    fun `with a long banner first the pages still swipe`() {
        composeRule.setThemedContent {
            HomeBannerCarousel(
                banners = listOf(
                    long(),
                    HomeBannerItem(
                        id = "notifications",
                        icon = Icons.Default.Notifications,
                        title = "Notifications are off",
                        variant = HomeBannerVariant.WARNING,
                        subtitle = "Short.",
                        actionLabel = "Enable",
                        onAction = {},
                    ),
                )
            )
        }

        composeRule.onRoot().performTouchInput { swipeLeft() }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Notifications are off").assertIsDisplayed()
    }
}
