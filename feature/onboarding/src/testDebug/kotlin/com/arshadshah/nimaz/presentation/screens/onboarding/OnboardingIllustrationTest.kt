package com.arshadshah.nimaz.presentation.screens.onboarding

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The onboarding pages' illustrations, drawn for real and read back off a bitmap: the first
 * pixels anyone sees of the app. A drawable that fails to decode composes fine and ships a blank
 * page, so only a draw pass settles it.
 *
 * The draw pass asks the `ComposeView` to draw itself into a software `android.graphics.Canvas`.
 * `NATIVE` graphics because the assertion is about pixels: under Robolectric's legacy shadow
 * canvas every draw is a no-op. `captureToImage()` is not used: it goes through `PixelCopy` on a
 * real window and hangs under Robolectric (see #604).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp")
class OnboardingIllustrationTest {

    // The v1 rule: these tests need the activity's view to draw.
    @Suppress("DEPRECATION")
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `every illustrated background decodes and paints`() {
        val kinds = OnboardingIllustration.entries
        composeRule.setContent {
            MaterialTheme {
                Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        kinds.forEach { kind ->
                            Image(
                                painter = painterResource(kind.resource),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().weight(1f),
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val root: View = composeRule.activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
        val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bitmap))

        val band = bitmap.height / kinds.size
        kinds.indices.forEach { index ->
            val pixels = IntArray(bitmap.width * band)
                .also { bitmap.getPixels(it, 0, bitmap.width, 0, index * band, bitmap.width, band) }
            assertThat(pixels.count { it != android.graphics.Color.BLACK }).isGreaterThan(0)
        }
        assertThat(kinds.map { it.resource }.distinct()).hasSize(kinds.size)
    }
}
