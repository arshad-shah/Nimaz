package com.arshadshah.nimaz.presentation.components.organisms

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.PrayerStatus
import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazButtonSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazButtonVariant
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButtonSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcons
import com.arshadshah.nimaz.presentation.components.atoms.PrayerStatusBadge
import com.arshadshah.nimaz.presentation.components.atoms.clockTimeText
import com.arshadshah.nimaz.presentation.foundation.tokens.getPrayerColor
import com.arshadshah.nimaz.presentation.foundation.tokens.localizedPrayerName
import com.arshadshah.nimaz.presentation.model.PrayerTimeDisplay
import com.arshadshah.nimaz.presentation.model.isDone
import com.arshadshah.nimaz.presentation.model.toDisplayStatus
import com.arshadshah.nimaz.presentation.components.atoms.NimazDivider

/**
 * Prayer section for the home compact layout.
 *
 * Shows a section header (title + done-count + settings icon) above a card that contains
 * expandable prayer rows with an inline status picker and an "Open the tracker" button.
 */
@Composable
fun HomePrayerCard(
    prayers: List<PrayerTimeDisplay>,
    onSettingsClick: () -> Unit,
    onTrackerClick: () -> Unit,
    onTogglePrayer: (PrayerType) -> Unit,
    onSetPrayerStatus: (PrayerType, PrayerStatus) -> Unit,
    modifier: Modifier = Modifier,
) {
    val doneCount = prayers.count { it.prayerStatus.toDisplayStatus(it.isPassed).isDone() }

    var expandedId by remember { mutableStateOf<PrayerType?>(null) }

    // NimazDivider's alpha replaces the colour's own, so the 40% strength travels as `alpha`.
    val dividerAlpha = 0.4f

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.home_todays_prayers).uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.07.sp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.home_prayers_done_of_five, doneCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 4.dp),
            )
            NimazIconButton(
                icon = Icons.Default.Tune,
                onClick = onSettingsClick,
                contentDescription = stringResource(R.string.home_prayer_settings_cd),
                size = NimazIconButtonSize.SMALL,
            )
        }

        NimazCard(
            style = NimazCardStyle.ELEVATED,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                prayers.forEachIndexed { index, prayer ->
                    val isExpanded = expandedId == prayer.type
                    val canExpand = prayer.type != PrayerType.SUNRISE && prayer.isPassed

                    if (index > 0) {
                        NimazDivider(alpha = dividerAlpha)
                    }

                    PrayerRow(
                        prayer = prayer,
                        isExpanded = isExpanded,
                        canExpand = canExpand,
                        onToggleExpand = { expandedId = if (isExpanded) null else prayer.type },
                    )

                    if (isExpanded && canExpand) {
                        StatusPicker(
                            prayer = prayer,
                            onSetPrayerStatus = onSetPrayerStatus,
                        )
                    }
                }

                NimazDivider(alpha = dividerAlpha)

                NimazButton(
                    text = stringResource(R.string.home_open_tracker),
                    onClick = onTrackerClick,
                    variant = NimazButtonVariant.TEXT,
                    size = NimazButtonSize.SMALL,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun PrayerRow(
    prayer: PrayerTimeDisplay,
    isExpanded: Boolean,
    canExpand: Boolean,
    onToggleExpand: () -> Unit,
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 90f else 0f,
        label = "chevron_rotate",
    )
    val bgColor = if (prayer.isNext) MaterialTheme.colorScheme.primary.copy(alpha = 0.07f)
                  else Color.Transparent

    // A screen reader heard a bare "double-tap to activate" on a row that opens a status picker,
    // and nothing said whether it was open. Say what the tap does, and which state the row is in.
    val toggleLabel = stringResource(if (isExpanded) R.string.cd_collapse else R.string.cd_expand)
    val expansionState =
        stringResource(if (isExpanded) R.string.cd_state_expanded else R.string.cd_state_collapsed)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor)
            .then(
                if (canExpand) {
                    Modifier
                        .clickable(onClickLabel = toggleLabel, onClick = onToggleExpand)
                        .semantics { stateDescription = expansionState }
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 15.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(getPrayerColor(prayer.type))
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = localizedPrayerName(prayer.type),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.widthIn(min = 62.dp),
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = clockTimeText(prayer.timeAt),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // Sunrise is not a prayer and cannot be recorded, so it has no status to show. Given
        // one, a passed Sunrise read "Not recorded" all day — a warning nothing could clear (P8).
        if (prayer.type != PrayerType.SUNRISE) {
            Spacer(Modifier.width(8.dp))
            PrayerStatusBadge(
                status = prayer.prayerStatus.toDisplayStatus(prayer.isPassed),
                size = NimazBadgeSize.SMALL,
            )
        }
        if (canExpand) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = NimazIcons.Forward,
                contentDescription = null,
                modifier = Modifier
                    .size(16.dp)
                    .rotate(chevronRotation),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatusPicker(
    prayer: PrayerTimeDisplay,
    onSetPrayerStatus: (PrayerType, PrayerStatus) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 15.dp)
            .padding(top = 4.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val options = listOf(
            StatusOption(R.string.on_time, PrayerStatus.PRAYED, NimazColors.StatusColors.PrayedInk, NimazColors.StatusColors.Prayed),
            StatusOption(R.string.late, PrayerStatus.LATE, NimazColors.StatusColors.JamaahInk, NimazColors.StatusColors.Jamaah),
            StatusOption(R.string.missed, PrayerStatus.MISSED, NimazColors.StatusColors.MissedInk, NimazColors.StatusColors.Missed),
            StatusOption(R.string.made_up, PrayerStatus.QADA, NimazColors.StatusColors.QadaInk, NimazColors.StatusColors.Qada),
        )
        // Four in a row left each option ~75dp on a 360dp phone, and "Made up" became "Made u…"
        // at larger text (P15). Two by two whenever a row of four would be that tight.
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val fontScale = LocalDensity.current.fontScale
            val perRow = if (maxWidth / 4 * (1f / fontScale) < MinOptionWidth) 2 else 4
            Column(
                modifier = Modifier.fillMaxWidth().selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                options.chunked(perRow).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        row.forEach { option ->
                            StatusChip(
                                label = stringResource(option.label),
                                status = option.status,
                                current = prayer.prayerStatus,
                                selectedColor = option.ink,
                                selectedBg = option.tint.copy(alpha = StatusTintAlpha),
                                modifier = Modifier.weight(1f),
                                onClick = { onSetPrayerStatus(prayer.type, option.status) },
                            )
                        }
                    }
                }
            }
        }
        if (prayer.prayerStatus == PrayerStatus.NOT_PRAYED) {
            Text(
                text = stringResource(R.string.prayer_not_recorded_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatusChip(
    label: String,
    status: PrayerStatus,
    current: PrayerStatus,
    selectedColor: Color,
    selectedBg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val isSelected = current == status
    val bgColor = if (isSelected) selectedBg else MaterialTheme.colorScheme.surface
    val textColor = if (isSelected) selectedColor else MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = if (isSelected) selectedColor
                      else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)

    // A radio button, so TalkBack says "On time, selected" — the colour alone told nobody which
    // status was chosen (P15). 48dp tall, and the label may wrap rather than be cut.
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(11.dp))
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = textColor,
            textAlign = TextAlign.Center,
        )
    }
}

private data class StatusOption(
    @StringRes val label: Int,
    val status: PrayerStatus,
    val ink: Color,
    val tint: Color,
)

/**
 * The narrowest an option may be, measured at 1× text, before the four go two by two. "Made up"
 * in label-medium needs about this much with its padding.
 */
private val MinOptionWidth = 84.dp

/** How strongly a status chip's own colour tints its background behind the ink. */
private const val StatusTintAlpha = 0.1f
