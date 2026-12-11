package com.arshadshah.nimaz.presentation.screens.tasbih

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardLevel
import com.arshadshah.nimaz.presentation.components.molecules.NimazChoiceDefaults
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihPresetsUiState
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Choose dhikr sheet's cards stand out from the sheet.
 *
 * A bottom sheet is itself `surface`, so a BASE choice card on one fills with the sheet's own
 * colour and only its edge shows. The sheet passes [NimazCardLevel.RAISED]; the full screen keeps
 * BASE. Read from drawn pixels (mdpi, so 1dp is 1px) just inside the "Count anything" card's left
 * edge — past its border, before its icon. One draw per test, so the two levels are two tests.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-mdpi")
class ChooseDhikrCardLevelTest {

    // The v1 rule: drawing into a bitmap needs the activity's own view.
    @Suppress("DEPRECATION")
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private var base = Color.Unspecified
    private var raised = Color.Unspecified

    /** The colour drawn inside the free-count card. */
    private fun drawn(level: NimazCardLevel): Color {
        composeRule.setContent {
            NimazTheme(themeMode = ThemeMode.LIGHT) {
                base = NimazChoiceDefaults.containerColor(NimazCardLevel.BASE)
                raised = NimazChoiceDefaults.containerColor(NimazCardLevel.RAISED)
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                    ChooseDhikrContent(
                        presetsState = TasbihPresetsUiState(isLoading = false),
                        // A dhikr is chosen, so the free-count card is unselected: its plain fill.
                        selectedPresetId = 1L,
                        onSelectPreset = {},
                        onSelectFreeCount = {},
                        onToggleFavorite = {},
                        onDeletePreset = {},
                        onEditPreset = {},
                        onNewTasbih = {},
                        modifier = Modifier.fillMaxSize(),
                        cardLevel = level,
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val card = composeRule.onNodeWithText(context.getString(R.string.free_count_label)).getBoundsInRoot()
        val bitmap = snapshot()
        val x = (card.left + 8.dp).value.toInt()
        val y = ((card.top + card.bottom) / 2).value.toInt()
        return Color(bitmap.getPixel(x, y))
    }

    private fun snapshot(): Bitmap {
        val root: View = composeRule.activity
            .findViewById<ViewGroup>(android.R.id.content)
            .getChildAt(0)
        val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bitmap))
        return bitmap
    }

    @Test
    fun `on the sheet the cards are filled with the raised colour, not the sheet's own`() {
        val fill = drawn(NimazCardLevel.RAISED)
        // The two rungs must differ, or this test could not tell them apart.
        assertWithMessage("raised vs base").that(raised.toArgb()).isNotEqualTo(base.toArgb())
        assertWithMessage("card fill").that(fill.toArgb()).isEqualTo(raised.toArgb())
    }

    @Test
    fun `on the full screen the cards keep the base fill`() {
        val fill = drawn(NimazCardLevel.BASE)
        assertWithMessage("card fill").that(fill.toArgb()).isEqualTo(base.toArgb())
    }
}
