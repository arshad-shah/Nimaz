package com.arshadshah.nimaz.presentation.screens.tasbih

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.arshadshah.nimaz.domain.model.TasbihCategory
import com.arshadshah.nimaz.domain.model.TasbihPreset
import androidx.lifecycle.SavedStateHandle
import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.domain.usecase.TasbihUseCases
import com.arshadshah.nimaz.presentation.viewmodel.tracker.AddPresetViewModel
import com.arshadshah.nimaz.testing.compose.edgeToEdge
import com.arshadshah.nimaz.testing.compose.sendInsets
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import org.junit.Test
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Add preset with the keyboard open — the khatam form's bug (3.0.160), checked on its sibling.
 *
 * The window no longer pans for the keyboard (`MainActivity` is `adjustResize`), so a form that
 * does not make room for it itself leaves the field being typed in under the keyboard. The
 * target count is the case that matters: the stepper is low on the page and opens the number pad.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
class AddPresetKeyboardTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val preset = TasbihPreset(
        id = 42L,
        name = "My own dhikr",
        arabicText = "ذِكْر",
        transliteration = "Dhikr",
        translation = "Remembrance",
        targetCount = 100,
        category = TasbihCategory.EVENING,
        reference = null,
        isDefault = false,
        displayOrder = 3,
        createdAt = 1_000L,
        updatedAt = 2_000L,
    )

    private val useCases: TasbihUseCases = mockk(relaxed = true) {
        every { getPresetById } returns mockk {
            coEvery { this@mockk.invoke(42L) } returns preset
        }
    }

    private val viewModel by lazy { AddPresetViewModel(SavedStateHandle(), useCases, RecordingTelemetry()) }

    @Test
    fun `the target count being typed is above the keyboard`() {
        composeRule.edgeToEdge()
        composeRule.setContent {
            MaterialTheme {
                AddPresetScreen(onNavigateBack = {}, presetId = 42L, viewModel = viewModel)
            }
        }
        composeRule.sendInsets()
        val target = composeRule.onNode(hasSetTextAction() and hasText("100"))
        target.performScrollTo().performClick()

        val insets = composeRule.sendInsets(imeDp = 320)

        val node = target.fetchSemanticsNode()
        assertThat(node.positionInRoot.y + node.size.height).isAtMost(insets.imeTop.toFloat())
    }
}
