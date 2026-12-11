package com.arshadshah.nimaz.presentation.screens.help

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MoreTime
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import com.arshadshah.nimaz.presentation.components.molecules.NimazAccordion
import com.arshadshah.nimaz.presentation.components.molecules.NimazAccordionStyle
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.HelpItem
import com.arshadshah.nimaz.domain.model.HelpStep
import com.arshadshah.nimaz.domain.model.HelpTopic
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconVariant
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcons
import com.arshadshah.nimaz.presentation.theme.NimazColors

fun helpIcon(key: String?): ImageVector = when (key) {
    "schedule" -> Icons.Filled.Schedule
    "notifications_active" -> Icons.Filled.NotificationsActive
    "explore" -> Icons.Filled.Explore
    "menu_book" -> Icons.AutoMirrored.Filled.MenuBook
    "task_alt" -> Icons.Filled.TaskAlt
    "build" -> Icons.Filled.Build
    "tune" -> Icons.Filled.Tune
    "more_time" -> Icons.Filled.MoreTime
    "rocket_launch" -> Icons.Filled.RocketLaunch
    "calculate" -> Icons.Filled.Calculate
    "favorite" -> Icons.Filled.Favorite
    "auto_stories" -> Icons.Filled.AutoStories
    "widgets" -> Icons.Filled.Widgets
    "language" -> Icons.Filled.Language
    "dark_mode" -> Icons.Filled.DarkMode
    "import_contacts" -> Icons.AutoMirrored.Filled.MenuBook
    else -> Icons.AutoMirrored.Filled.HelpOutline
}

@Composable
fun helpColor(key: String): Color = when (key) {
    "indigo" -> NimazColors.PrayerColors.Fajr
    "gold" -> NimazColors.Gold500
    "teal" -> NimazColors.Primary
    "green" -> NimazColors.Success
    "violet" -> NimazColors.PrayerColors.Isha
    "orange" -> NimazColors.PrayerColors.Asr
    "sky" -> NimazColors.Sky
    else -> MaterialTheme.colorScheme.primary
}

@Composable
fun HelpIconBox(iconKey: String?, tint: Color, boxSize: Dp = 38.dp) {
    Box(
        modifier = Modifier
            .size(boxSize)
            .clip(RoundedCornerShape(11.dp))
            .background(tint.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        NimazIcon(
            imageVector = helpIcon(iconKey),
            contentDescription = null,
            tint = tint,
            iconSize = boxSize * 0.55f
        )
    }
}

@Composable
fun HelpTopicTile(topic: HelpTopic, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val tint = helpColor(topic.colorKey)
    NimazCard(modifier = modifier, style = NimazCardStyle.OUTLINED, onClick = onClick) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HelpIconBox(topic.iconKey, tint)
            Text(
                text = topic.title,
                style = MaterialTheme.typography.titleSmall,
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

/**
 * One question and its answer, on the design-system accordion (U28): the hand-built row never
 * said whether it was open or closed, and its whole area was one click target.
 */
@Composable
fun HelpQuestionRow(
    question: HelpItem.HelpQuestion,
    modifier: Modifier = Modifier,
    initiallyExpanded: Boolean = false,
) {
    var expanded by rememberSaveable(question.id) { mutableStateOf(initiallyExpanded) }
    NimazAccordion(
        title = question.question,
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier.fillMaxWidth(),
        style = NimazAccordionStyle.FLAT,
    ) {
        Text(
            text = question.answer,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun HelpGuideRow(
    guide: HelpItem.HelpGuide,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    NimazCard(modifier = modifier, style = NimazCardStyle.OUTLINED, onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HelpIconBox(guide.iconKey, tint, boxSize = 38.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = guide.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
                val meta = guide.estimatedMinutes
                    ?.let { stringResource(R.string.help_guide_about_minutes_format, it) }
                    ?: stringResource(R.string.help_guide_step_by_step)
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            NimazIcon(
                imageVector = NimazIcons.Forward,
                contentDescription = null,
                variant = NimazIconVariant.MUTED
            )
        }
    }
}

@Composable
fun HelpStepTimeline(
    steps: List<HelpStep>,
    modifier: Modifier = Modifier,
    onPathChipClick: (HelpStep) -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Column(modifier = modifier.fillMaxWidth()) {
        steps.forEachIndexed { index, step ->
            val isLast = index == steps.lastIndex
            Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                // Rail: numbered node + connecting line
                Column(
                    modifier = Modifier.fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(50))
                            .background(accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = (index + 1).toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    if (!isLast) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .weight(1f)
                                .background(accent.copy(alpha = 0.25f))
                        )
                    }
                }
                Spacer(Modifier.width(13.dp))
                // Step card
                NimazCard(
                    modifier = Modifier
                        .weight(1f)
                        .padding(bottom = if (isLast) 0.dp else 14.dp),
                    style = NimazCardStyle.OUTLINED
                ) {
                    Column(modifier = Modifier.padding(13.dp)) {
                        Text(
                            text = step.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (step.body.isNotBlank()) {
                            Text(
                                text = step.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 5.dp)
                            )
                        }
                        if (step.pathLabels.isNotEmpty()) {
                            HelpPathChip(
                                labels = step.pathLabels,
                                enabled = step.deeplinkRoute != null,
                                onClick = { onPathChipClick(step) },
                                modifier = Modifier.padding(top = 9.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HelpPathChip(
    labels: List<String>,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            // A 30dp-tall tap target that announced itself as plain text: TalkBack gave no hint it
            // could be activated, and it fell short of the 48dp minimum. The chip draws at its
            // own size; the touch target around it is padded out to 48dp.
            .then(if (enabled) Modifier.minimumInteractiveComponentSize() else Modifier)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .then(if (enabled) Modifier.clickable(role = Role.Button) { onClick() } else Modifier)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        labels.forEachIndexed { i, label ->
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            if (i != labels.lastIndex) {
                NimazIcon(
                    imageVector = NimazIcons.Forward,
                    contentDescription = null,
                    variant = NimazIconVariant.MUTED,
                    iconSize = 14.dp
                )
            }
        }
    }
}
