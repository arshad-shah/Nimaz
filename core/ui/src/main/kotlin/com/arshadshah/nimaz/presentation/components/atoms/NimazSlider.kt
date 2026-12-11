package com.arshadshah.nimaz.presentation.components.atoms

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode

/**
 * The app's slider: a bare track and thumb in Nimaz colours, with no label of its own.
 *
 * Two shapes use it — the labelled settings row (`NimazSettingsSlider`, which adds the title and
 * the live value above it) and the Qur'an player's playback scrubber, which sits between two
 * clock readouts and has no room for a label. Before this existed the scrubber was a raw Material
 * `Slider` in Material's default palette, while the settings rows carried their own
 * `SliderDefaults.colors(…)` triple — two answers to "what colour is a slider".
 *
 * @param onValueChangeFinished called once when a drag or tap ends — where a scrubber commits the
 *   seek, so the player is not asked to seek on every frame of the drag.
 * @param contentDescription names the slider for TalkBack. A slider has no text of its own, so
 *   without this it announces only its percentage. Set as a label rather than with
 *   `clearAndSetSemantics`, which would take the slider's adjust actions with it.
 */
@Composable
fun NimazSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    contentDescription: String? = null,
) {
    Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = if (contentDescription != null) {
            modifier.semantics { this.contentDescription = contentDescription }
        } else {
            modifier
        },
        enabled = enabled,
        valueRange = valueRange,
        steps = steps,
        onValueChangeFinished = onValueChangeFinished,
        colors = NimazSliderDefaults.colors(),
    )
}

/** The colours every [NimazSlider] draws with. */
object NimazSliderDefaults {
    @Composable
    fun colors(): SliderColors = SliderDefaults.colors(
        thumbColor = MaterialTheme.colorScheme.primary,
        activeTrackColor = MaterialTheme.colorScheme.primary,
        inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
    )
}

// ==================== PREVIEWS ====================

@Composable
private fun NimazSliderShowcase() {
    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        NimazSlider(value = 0.3f, onValueChange = {})
        NimazSlider(value = 24f, onValueChange = {}, valueRange = 18f..42f, steps = 5)
        NimazSlider(value = 0.6f, onValueChange = {}, enabled = false)
    }
}

@Preview(showBackground = true, widthDp = 360, name = "NimazSlider — Light")
@Composable
private fun NimazSliderLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) { NimazSliderShowcase() }
}

@Preview(
    showBackground = true, widthDp = 360, name = "NimazSlider — Dark",
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
@Composable
private fun NimazSliderDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) { NimazSliderShowcase() }
}
