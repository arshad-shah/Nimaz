package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.core.common.formatLongDate
import com.arshadshah.nimaz.presentation.components.atoms.GradientCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardDefaults
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazProgressSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazProgressTrack
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import java.time.LocalDate

/**
 * The three Ramadan cards.
 *
 * They were private composables inside `FastTrackerScreen.kt` (issue #492). A Ramadan
 * countdown is not fasting-tab-specific — the home screen and the calendar have as much claim
 * on one — so the only thing keeping them there was the file they happened to be written in.
 *
 * **They were also not pure, and moving them is what made that matter.** The countdown called
 * `HijriDateCalculator.daysUntilNextRamadan()` and `today()` at composition, and the tracker
 * called `LocalDate.now()` and did its own arithmetic. A composable that reads the clock is a
 * screen open across midnight showing yesterday's answer; shared, it is that defect in every
 * future caller. So the values arrive as parameters now, from
 * `GetRamadanCountdownUseCase` and `CountUnloggedRamadanDaysUseCase`, which take the
 * `TodayProvider` seam and can be tested.
 */

/**
 * Progress through Ramadan: which day it is, how many have been fasted, and what is outstanding.
 *
 * The three counts used to sit in a separate `NimazStatsGrid` item below this banner, with a
 * missed-fasts alert under that — three components down the screen all answering "how is Ramadan
 * going". They read as one fact, so they are one card.
 */
@Composable
fun RamadanBanner(
    fastedDays: Int,
    totalDays: Int,
    currentDay: Int,
    modifier: Modifier = Modifier,
    missedDays: Int? = null,
    remainingDays: Int? = null,
) {
    GradientCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        gradientColors = listOf(
            NimazColors.FastingColors.Ramadan,
            NimazColors.FastingColors.Ramadan.copy(alpha = 0.85f)
        )
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = stringResource(R.string.fasting_current),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.8f),
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.fasting_ramadan_day, currentDay),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NimazProgressTrack(
                    // Guarded here as well as inside the atom: a caller should not lean on a
                    // primitive to rescue its own zero denominator.
                    progress = if (totalDays > 0) fastedDays.toFloat() / totalDays else 0f,
                    modifier = Modifier.weight(1f),
                    size = NimazProgressSize.THICK,
                    fillColor = Color.White,
                    trackColor = Color.White.copy(alpha = 0.2f),
                )
                Text(
                    text = "$fastedDays/$totalDays",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }

            if (missedDays != null || remainingDays != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    RamadanStat(fastedDays, stringResource(R.string.fasting_fasted))
                    missedDays?.let { RamadanStat(it, stringResource(R.string.fasting_missed)) }
                    remainingDays?.let {
                        RamadanStat(it, stringResource(R.string.fasting_remaining))
                    }
                }
            }
        }
    }
}

/** One count in the banner's stat row. White because it sits on the gradient. */
@Composable
private fun RamadanStat(value: Int, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White,
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.75f),
        )
    }
}

/**
 * How long until Ramadan begins — a compact banner, one row high.
 *
 * Was a centred hero: label, a `displayLarge` number, "days", the date, all stacked on a 24 dp
 * padded gradient. Shown for thirty days before Ramadan at the head of the fasting tracker, it
 * pushed the day being logged off the top of the screen for a month. It now sits under the day
 * card as a row: what and when on the left, the count on the right.
 *
 * @param daysAway from `GetRamadanCountdownUseCase`, not from the clock at composition.
 */
@Composable
fun RamadanCountdownCard(
    daysAway: Int,
    startsOn: LocalDate,
    modifier: Modifier = Modifier,
) {
    GradientCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        gradientColors = listOf(
            NimazColors.FastingColors.Ramadan,
            NimazColors.FastingColors.Ramadan.copy(alpha = 0.8f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.fasting_ramadan_starts_in),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.8f),
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = startsOn.formatLongDate(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = Color.White
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "$daysAway",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.alignByBaseline(),
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = if (daysAway == 1) {
                        stringResource(R.string.fasting_day)
                    } else {
                        stringResource(R.string.fasting_days)
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.alignByBaseline(),
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RamadanBannerPreview() {
    NimazTheme {
        RamadanBanner(fastedDays = 15, totalDays = 30, currentDay = 16)
    }
}

@Preview(showBackground = true)
@Composable
private fun RamadanCountdownCardPreview() {
    NimazTheme {
        // A fixed date, because a preview that reads the clock renders differently every day.
        RamadanCountdownCard(daysAway = 42, startsOn = LocalDate.of(2027, 2, 8))
    }
}
