package com.arshadshah.nimaz.presentation.components.atoms

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NimazProgressPillTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var scheme: ColorScheme
    private var clicks = 0

    private fun show(progress: Float, theme: ThemeMode = ThemeMode.DARK) {
        composeRule.setContent {
            NimazTheme(themeMode = theme) {
                scheme = MaterialTheme.colorScheme
                Box(Modifier.padding(16.dp)) {
                    NimazProgressPill(
                        progress = progress,
                        label = "${(progress * 100).toInt()}%",
                        onClick = { clicks++ },
                        contentDescription = "Khatam ${(progress * 100).toInt()}% complete",
                        modifier = Modifier.testTag(PILL),
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun pillBounds() = composeRule.onNodeWithTag(PILL).fetchSemanticsNode().boundsInRoot
    private fun fillBounds() = composeRule.onNode(hasTestTag(NimazProgressPillFillTag), useUnmergedTree = true)
        .fetchSemanticsNode().boundsInRoot
    private fun Float.dp() = this / composeRule.density.density

    private fun fillMatches(fraction: Float) {
        show(fraction)
        val pill = pillBounds()
        val fill = fillBounds()
        assertThat(fill.left.dp()).isWithin(1f).of(pill.left.dp())
        assertThat(fill.width.dp()).isWithin(1f).of(pill.width.dp() * fraction)
        // The fill spans the visible pill top to bottom; the node itself is padded to 48dp tall.
        assertThat(fill.height.dp()).isWithin(0.5f).of(32f)
    }

    @Test fun `fill is 3 percent of the pill`() = fillMatches(0.03f)
    @Test fun `fill is 31 percent of the pill`() = fillMatches(0.31f)
    @Test fun `fill is 74 percent of the pill`() = fillMatches(0.74f)

    @Test
    fun `the pill is 32dp tall, at least 72dp wide, and a 48dp touch target`() {
        show(0.03f)
        val pill = pillBounds()
        assertThat(fillBounds().height.dp()).isWithin(0.5f).of(32f)
        assertThat(pill.width.dp()).isAtLeast(72f - 0.5f)
        val touch = composeRule.onNodeWithTag(PILL).fetchSemanticsNode().touchBoundsInRoot
        assertThat(touch.height.dp()).isAtLeast(48f)
    }

    @Test
    fun `done shows the localised word over a solid primary fill`() {
        show(1f)
        val done = composeRule.activity.getString(R.string.done)
        composeRule.onNodeWithText(done, useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("100%", useUnmergedTree = true).assertDoesNotExist()
        assertThat(fillBounds().width).isWithin(1f).of(pillBounds().width)

        // A pixel along the pill's top edge, mid-width: above the text, inside the rounding.
        val pill = fillBounds()
        val bitmap = drawRoot()
        val x = pill.center.x.toInt()
        val y = (pill.top + 3 * composeRule.density.density).toInt()
        assertThat(bitmap.getPixel(x, y)).isEqualTo(scheme.primary.toArgb())
    }

    @Test
    fun `part-filled pill paints fill left of the edge and track right of it`() {
        show(0.31f)
        val fill = fillBounds()
        val bitmap = drawRoot()
        val y = (fill.top + 3 * composeRule.density.density).toInt()
        assertThat(bitmap.getPixel((fill.right - 6 * composeRule.density.density).toInt(), y))
            .isEqualTo(scheme.primaryContainer.toArgb())
        assertThat(bitmap.getPixel((fill.right + 4 * composeRule.density.density).toInt(), y))
            .isEqualTo(scheme.surfaceContainerHighest.toArgb())
    }

    @Test
    fun `no icon is drawn`() {
        show(0.31f)
        // Inside the pill: the fill block and the label, and nothing else — no icon node.
        val children = composeRule.onNodeWithTag(PILL, useUnmergedTree = true)
            .fetchSemanticsNode().children
        assertThat(children).hasSize(2)
        assertThat(children.map { it.config.getOrNull(SemanticsProperties.TestTag) })
            .contains(NimazProgressPillFillTag)
        assertThat(children.mapNotNull { it.config.getOrNull(SemanticsProperties.Text) }.flatten()
            .map { it.text }).containsExactly("31%")
        composeRule.onNode(hasTestTag(NimazAssistChipLeadingIconTag), useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `is read as one sentence and clicks through`() {
        show(0.31f)
        assertThat(
            composeRule.onNodeWithTag(PILL).fetchSemanticsNode()
                .config[SemanticsProperties.ContentDescription]
        ).containsExactly("Khatam 31% complete")
        composeRule.onNodeWithTag(PILL).assertHasClickAction().performClick()
        assertThat(clicks).isEqualTo(1)
    }

    private fun contrastHolds(theme: ThemeMode) {
        show(0.31f, theme)
        val c = NimazProgressPillDefaults.colors(scheme)
        assertThat(NimazPillDefaults.contrastRatio(c.content, c.fill)).isAtLeast(4.5f)
        assertThat(NimazPillDefaults.contrastRatio(c.content, c.track)).isAtLeast(4.5f)
        assertThat(NimazPillDefaults.contrastRatio(c.doneContent, c.doneFill)).isAtLeast(4.5f)
    }

    @Test fun `label contrast is at least 4_5 to 1 on fill, track and done in the dark theme`() =
        contrastHolds(ThemeMode.DARK)

    @Test fun `label contrast is at least 4_5 to 1 on fill, track and done in the light theme`() =
        contrastHolds(ThemeMode.LIGHT)

    private fun drawRoot(): android.graphics.Bitmap {
        val root = composeRule.activity.findViewById<android.view.ViewGroup>(android.R.id.content)
            .getChildAt(0)
        val bitmap = android.graphics.Bitmap.createBitmap(
            root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888
        )
        root.draw(android.graphics.Canvas(bitmap))
        return bitmap
    }

    private companion object {
        const val PILL = "pill"
    }
}
