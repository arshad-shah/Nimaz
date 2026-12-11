package com.arshadshah.nimaz.presentation.screens.help

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Timelapse
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.HelpGuideDetail
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadge
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeEmphasis
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.viewmodel.help.HelpDocumentEvent
import com.arshadshah.nimaz.presentation.viewmodel.help.HelpGuideViewModel

/**
 * One step-by-step guide. The guide id is the route's, and [HelpGuideViewModel] reads it from the
 * destination itself.
 *
 * @param onDeepLink a step's breadcrumb key, for the host to resolve into a route.
 */
@Composable
fun HelpGuideScreen(
    onNavigateBack: () -> Unit,
    onDeepLink: (String) -> Unit,
    viewModel: HelpGuideViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    HelpDocumentScaffold(
        title = stringResource(R.string.help_guide_title),
        state = state,
        unavailable = R.string.help_guide_unavailable,
        onNavigateBack = onNavigateBack,
        onRetry = { viewModel.onEvent(HelpDocumentEvent.Retry) },
    ) { guide ->
        item { HelpGuideHero(guide) }
        item {
            HelpStepTimeline(
                steps = guide.steps,
                onPathChipClick = { step -> step.deeplinkRoute?.let(onDeepLink) }
            )
        }
        item { HelpGuideDone() }
    }
}

@Composable
private fun HelpGuideHero(guide: HelpGuideDetail) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HelpIconBox(icon = Icons.Filled.Tune, tint = MaterialTheme.colorScheme.primary, boxSize = 52.dp)
        Text(
            text = guide.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        val steps = guide.steps.size
        val mins = guide.estimatedMinutes
        val stepsLabel = pluralStringResource(R.plurals.help_guide_steps_format, steps, steps)
        val meta = if (mins != null) {
            stepsLabel + " · " + stringResource(
                R.string.help_guide_about_minutes_lower_format,
                mins
            )
        } else {
            stepsLabel
        }
        NimazBadge(
            text = meta,
            tone = NimazTone.ACCENT,
            emphasis = NimazBadgeEmphasis.SOFT,
            size = NimazBadgeSize.MEDIUM,
            icon = Icons.Filled.Timelapse
        )
    }
}

@Composable
private fun HelpGuideDone() {
    val green = NimazColors.Success
    NimazCard(style = NimazCardStyle.OUTLINED) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            NimazIcon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = green,
                iconSize = 22.dp
            )
            Column {
                Text(
                    text = stringResource(R.string.help_thats_it),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.help_still_stuck),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
