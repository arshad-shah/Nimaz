package com.arshadshah.nimaz.presentation.components.organisms

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.PrayerStatus
import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazButtonSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazButtonVariant
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButtonSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcons
import com.arshadshah.nimaz.presentation.components.atoms.NimazOption
import com.arshadshah.nimaz.presentation.components.atoms.NimazOptionGroup
import com.arshadshah.nimaz.presentation.components.atoms.PrayerStatusBadge
import com.arshadshah.nimaz.presentation.components.atoms.clockTimeText
import com.arshadshah.nimaz.presentation.foundation.tokens.getPrayerColor
import com.arshadshah.nimaz.presentation.foundation.tokens.localizedPrayerName
import com.arshadshah.nimaz.presentation.model.PrayerTimeDisplay
import com.arshadshah.nimaz.presentation.model.featureColor
import com.arshadshah.nimaz.presentation.model.isDone
import com.arshadshah.nimaz.presentation.model.tone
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
    // On the card's own surface, as the tracker's picker is: the option group's unselected
    // buttons are a surface-container grey, and the surfaceVariant panel this used to sit on
    // was the same grey, so they vanished into it.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 15.dp)
            .padding(top = 4.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // The same picker as the prayer tracker's day card — the same option group, the same
        // short labels and the same status colours — so recording a prayer from Home and from
        // the tracker looks like one action. Its labels wrap and then shrink rather than being
        // cut, which is what the old two-by-two fallback here was for (P15).
        NimazOptionGroup(
            options = PickerStatuses.map { candidate ->
                val shown = candidate.toDisplayStatus(isPassed = true)
                NimazOption(
                    label = stringResource(candidate.pickerLabel()),
                    selectedTone = shown.tone(),
                    selectedColor = shown.featureColor(),
                )
            },
            selectedIndex = PickerStatuses.indexOf(prayer.prayerStatus).takeIf { it >= 0 },
            onSelect = { index -> onSetPrayerStatus(prayer.type, PickerStatuses[index]) },
        )
        if (prayer.prayerStatus == PrayerStatus.NOT_PRAYED) {
            Text(
                text = stringResource(R.string.prayer_not_recorded_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The four statuses a user can record, in the tracker's picker order. */
private val PickerStatuses = listOf(
    PrayerStatus.PRAYED,
    PrayerStatus.LATE,
    PrayerStatus.MISSED,
    PrayerStatus.QADA,
)

/** The tracker picker's labels: its short "On time", since the row above names the prayer. */
private fun PrayerStatus.pickerLabel(): Int = when (this) {
    PrayerStatus.LATE -> R.string.late
    PrayerStatus.MISSED -> R.string.missed
    PrayerStatus.QADA -> R.string.made_up
    else -> R.string.prayer_picker_on_time
}
