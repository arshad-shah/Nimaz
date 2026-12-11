package com.arshadshah.nimaz.presentation.screens.qaida

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R as CoreR
import com.arshadshah.nimaz.feature.content.R
import com.arshadshah.nimaz.presentation.components.molecules.NimazBottomSheet
import com.arshadshah.nimaz.presentation.components.molecules.NimazConfirmDialog
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuDivider
import com.arshadshah.nimaz.presentation.components.molecules.NimazSettingsItem
import com.arshadshah.nimaz.presentation.components.molecules.NimazSettingsSection
import com.arshadshah.nimaz.presentation.viewmodel.content.QaidaReaderEvent
import com.arshadshah.nimaz.presentation.viewmodel.content.QaidaReaderViewModel

/**
 * The Qaida's settings, as a real sheet over whatever Qaida screen opened it (journey, lesson or
 * letters) rather than a screen that replaced it: transliteration, slower audio, the saved audio,
 * and starting the journey over. Preferences stay on this device.
 *
 * [onJourneyReset] runs after a confirmed reset, so a lesson screen can leave a lesson that no
 * longer has progress.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QaidaSettingsSheet(
    onDismiss: () -> Unit,
    viewModel: QaidaReaderViewModel,
    onJourneyReset: () -> Unit = {},
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val cacheBytes by viewModel.cacheBytes.collectAsStateWithLifecycle()
    var confirmation by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { viewModel.onEvent(QaidaReaderEvent.RefreshCacheSize) }
    NimazBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        title = stringResource(R.string.qaida_settings),
        icon = Icons.Default.Settings,
        onClose = onDismiss,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            NimazSettingsSection(stringResource(R.string.qaida_settings_learning)) {
                NimazSettingsItem(title = stringResource(R.string.qaida_settings_transliteration),
                    subtitle = stringResource(R.string.qaida_settings_transliteration_hint), icon = Icons.Default.Translate,
                    checked = settings.showTransliteration,
                    modifier = Modifier.semantics {
                        role = Role.Switch
                        toggleableState = ToggleableState(settings.showTransliteration)
                    },
                    onCheckedChange = { viewModel.onEvent(QaidaReaderEvent.SetTransliteration(it)) })
                NimazMenuDivider()
                NimazSettingsItem(title = stringResource(R.string.qaida_settings_slow),
                    subtitle = stringResource(R.string.qaida_settings_slow_hint), icon = Icons.Default.Speed,
                    checked = settings.slowPlayback,
                    modifier = Modifier.semantics {
                        role = Role.Switch
                        toggleableState = ToggleableState(settings.slowPlayback)
                    },
                    onCheckedChange = { viewModel.onEvent(QaidaReaderEvent.SetSlow(it)) })
            }
            NimazSettingsSection(stringResource(R.string.qaida_settings_storage)) {
                NimazSettingsItem(title = stringResource(R.string.qaida_clear_audio),
                    subtitle = stringResource(R.string.qaida_cache_size, "%.1f".format(cacheBytes / 1048576.0)),
                    icon = Icons.Default.DeleteOutline, enabled = cacheBytes > 0, onClick = { confirmation = 1 })
            }
            NimazSettingsSection(stringResource(R.string.qaida_settings_progress)) {
                NimazSettingsItem(title = stringResource(CoreR.string.qaida_reset_journey),
                    subtitle = stringResource(R.string.qaida_settings_reset_hint), icon = Icons.Default.RestartAlt,
                    onClick = { confirmation = 2 })
            }
            Text(stringResource(R.string.qaida_settings_local), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (confirmation != 0) {
        val reset = confirmation == 2
        NimazConfirmDialog(
            title = stringResource(if (reset) CoreR.string.qaida_reset_title else R.string.qaida_clear_audio),
            message = stringResource(if (reset) CoreR.string.qaida_reset_message else R.string.qaida_clear_audio_message),
            confirmText = stringResource(if (reset) CoreR.string.reset else R.string.qaida_clear_audio),
            cancelText = stringResource(CoreR.string.cancel), titleIcon = if (reset) Icons.Default.RestartAlt else Icons.Default.DeleteOutline,
            isDestructive = true, onDismiss = { confirmation = 0 },
            onConfirm = {
                viewModel.onEvent(if (reset) QaidaReaderEvent.ResetJourney else QaidaReaderEvent.ClearAudio)
                confirmation = 0
                if (reset) {
                    onDismiss()
                    onJourneyReset()
                }
            })
    }
}
