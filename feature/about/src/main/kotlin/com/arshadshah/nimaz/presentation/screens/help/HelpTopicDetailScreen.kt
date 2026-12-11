package com.arshadshah.nimaz.presentation.screens.help

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.HelpTopic
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazDivider
import com.arshadshah.nimaz.presentation.components.atoms.NimazSectionTitle
import com.arshadshah.nimaz.presentation.viewmodel.help.HelpDocumentEvent
import com.arshadshah.nimaz.presentation.viewmodel.help.HelpTopicViewModel

/**
 * One help topic: its questions and its step-by-step guides. The topic id is the route's, and
 * [HelpTopicViewModel] reads it from the destination itself.
 *
 * @param expandedItemId the question a link sent the reader about; it opens answered and is
 *   scrolled into view.
 */
@Composable
fun HelpTopicDetailScreen(
    onNavigateBack: () -> Unit,
    onOpenGuide: (String) -> Unit,
    expandedItemId: String? = null,
    viewModel: HelpTopicViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    HelpDocumentScaffold(
        title = state.content?.topic?.title ?: stringResource(R.string.help_title),
        state = state,
        unavailable = R.string.help_topic_unavailable,
        onNavigateBack = onNavigateBack,
        onRetry = { viewModel.onEvent(HelpDocumentEvent.Retry) },
    ) { detail ->
        item { HelpTopicHero(detail.topic) }

        if (detail.questions.isNotEmpty()) {
            item { NimazSectionTitle(text = stringResource(R.string.help_common_questions)) }
            item {
                NimazCard(style = NimazCardStyle.OUTLINED) {
                    detail.questions.forEachIndexed { index, q ->
                        val opened = q.id == expandedItemId
                        val requester = remember { BringIntoViewRequester() }
                        if (opened) {
                            LaunchedEffect(Unit) { requester.bringIntoView() }
                        }
                        HelpQuestionRow(
                            question = q,
                            initiallyExpanded = opened,
                            modifier = Modifier.bringIntoViewRequester(requester),
                        )
                        if (index != detail.questions.lastIndex) {
                            NimazDivider()
                        }
                    }
                }
            }
        }

        if (detail.guides.isNotEmpty()) {
            item { NimazSectionTitle(text = stringResource(R.string.help_step_by_step)) }
            items(detail.guides, key = { it.id }) { guide ->
                HelpGuideRow(
                    guide = guide,
                    tint = helpColor(detail.topic.colorKey),
                    onClick = { onOpenGuide(guide.id) }
                )
            }
        }
    }
}

@Composable
private fun HelpTopicHero(topic: HelpTopic) {
    val tint = helpColor(topic.colorKey)
    NimazCard(style = NimazCardStyle.OUTLINED) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            HelpIconBox(helpIcon(topic.iconKey), tint, boxSize = 52.dp)
            Column {
                Text(
                    text = topic.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (topic.subtitle.isNotBlank()) {
                    Text(
                        text = topic.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
