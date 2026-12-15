package com.arshadshah.nimaz.presentation.components.molecules.qibla

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.CompassAccuracy
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButtonStyle
import com.arshadshah.nimaz.presentation.components.atoms.qibla.QiblaGreen
import com.arshadshah.nimaz.presentation.components.organisms.NimazTopAppBar
import com.arshadshah.nimaz.presentation.foundation.tokens.accuracyVisuals
import com.arshadshah.nimaz.presentation.theme.NimazTheme

/**
 * The Qibla tab's header: the glass-pill [NimazTopAppBar] every tab uses (#783), titled
 * "Qibla", with the camera-mode toggle and the calibrate action. The location and compass
 * accuracy are content now — [QiblaLocationLine], under the turn instruction — so the bar
 * carries no subtitle and no divider.
 */
// NimazTopAppBar takes Material3's experimental TopAppBarScrollBehavior.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QiblaTopBar(
    isArMode: Boolean,
    onCameraToggle: () -> Unit,
    onCalibrate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NimazTopAppBar(
        title = stringResource(R.string.nav_tab_qibla),
        modifier = modifier,
        actions = {
            // Camera toggle — tonal while AR mode is on, so the bar says which mode it is in.
            NimazIconButton(
                icon = Icons.Default.CameraAlt,
                contentDescription = stringResource(
                    if (isArMode) R.string.back_to_compass else R.string.point_with_camera
                ),
                onClick = onCameraToggle,
                style = if (isArMode) NimazIconButtonStyle.FILLED_TONAL else NimazIconButtonStyle.STANDARD,
            )
            NimazIconButton(
                // A compass, not the circular arrow, which read as "reload" (#784).
                icon = Icons.Default.Explore,
                contentDescription = stringResource(R.string.calibrate_compass),
                onClick = onCalibrate,
            )
        },
    )
}

/**
 * Where the direction is computed from, and how far to trust the compass: "County Dublin ·
 * Compass: High", with a status dot. Sits under the turn instruction (#783); it used to be the
 * top bar's subtitle.
 */
@Composable
fun QiblaLocationLine(
    locationName: String?,
    accuracy: CompassAccuracy,
    modifier: Modifier = Modifier,
    /** The text's colour: the surface's muted ink by default, white over AR's camera feed. */
    textColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val accuracyDotColor = when (accuracy) {
        CompassAccuracy.UNRELIABLE, CompassAccuracy.LOW -> MaterialTheme.colorScheme.error
        CompassAccuracy.MEDIUM -> MaterialTheme.colorScheme.secondary
        CompassAccuracy.HIGH -> QiblaGreen
    }
    // The translated label, not the enum name: "High" showed on every locale's compass.
    val accuracyLabel = accuracyVisuals(accuracy).label

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (!locationName.isNullOrBlank()) {
            Text(
                text = locationName,
                style = MaterialTheme.typography.bodySmall,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(accuracyDotColor)
        )
        Text(
            // "Compass: High" — a bare "High" beside the place name said nothing
            // about what was high (#784).
            text = stringResource(R.string.compass_accuracy_short, accuracyLabel),
            style = MaterialTheme.typography.bodySmall,
            color = textColor,
        )
    }
}

@Preview(showBackground = true, widthDp = 400, name = "Qibla Top Bar")
@Composable
private fun QiblaTopBarPreview() {
    NimazTheme {
        QiblaTopBar(isArMode = false, onCameraToggle = {}, onCalibrate = {})
    }
}

@Preview(showBackground = true, widthDp = 400, name = "Qibla Top Bar - AR Mode")
@Composable
private fun QiblaTopBarArPreview() {
    NimazTheme {
        QiblaTopBar(isArMode = true, onCameraToggle = {}, onCalibrate = {})
    }
}

@Preview(showBackground = true, widthDp = 400, name = "Qibla Location Line - Low Accuracy")
@Composable
private fun QiblaLocationLinePreview() {
    NimazTheme {
        QiblaLocationLine(locationName = "County Dublin", accuracy = CompassAccuracy.LOW)
    }
}
