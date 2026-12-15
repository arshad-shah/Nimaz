package com.arshadshah.nimaz.presentation.screens.stats

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.common.formatCurrency
import com.arshadshah.nimaz.core.common.formatMediumDate
import com.arshadshah.nimaz.core.navigation.Route
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.ActivitySummary
import com.arshadshah.nimaz.domain.model.FastType
import com.arshadshah.nimaz.domain.model.FastingStatsSummary
import com.arshadshah.nimaz.domain.model.LearningStatsSummary
import com.arshadshah.nimaz.domain.model.PrayerName
import com.arshadshah.nimaz.domain.model.PrayerOutcomeCounts
import com.arshadshah.nimaz.domain.model.PrayerStatsSummary
import com.arshadshah.nimaz.domain.model.QuranStatsSummary
import com.arshadshah.nimaz.domain.model.SavedStatsSummary
import com.arshadshah.nimaz.domain.model.StatsArea
import com.arshadshah.nimaz.domain.model.StatsRange
import com.arshadshah.nimaz.domain.model.StatsRangeKind
import com.arshadshah.nimaz.domain.model.TasbihStatsSummary
import com.arshadshah.nimaz.domain.model.ZakatStatsSummary
import com.arshadshah.nimaz.presentation.components.atoms.NimazBarSegment
import com.arshadshah.nimaz.presentation.components.atoms.NimazButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazButtonSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazButtonVariant
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconWell
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconWellSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcons
import com.arshadshah.nimaz.presentation.components.atoms.NimazLegendItem
import com.arshadshah.nimaz.presentation.components.atoms.NimazProgressTrack
import com.arshadshah.nimaz.presentation.components.atoms.NimazSectionHeader
import com.arshadshah.nimaz.presentation.components.atoms.NimazStackedBar
import com.arshadshah.nimaz.presentation.components.organisms.NimazStatData
import com.arshadshah.nimaz.presentation.components.organisms.NimazStatsGrid
import com.arshadshah.nimaz.presentation.theme.NimazColors

// ---------------------------------------------------------------------------------------------
// Labels
// ---------------------------------------------------------------------------------------------

@StringRes
internal fun areaTitleRes(area: StatsArea): Int = when (area) {
    StatsArea.PRAYER -> R.string.stats_area_prayer
    StatsArea.FASTING -> R.string.stats_area_fasting
    StatsArea.QURAN -> R.string.stats_area_quran
    StatsArea.TASBIH -> R.string.stats_area_tasbih
    StatsArea.SAVED -> R.string.stats_area_saved
    StatsArea.LEARNING -> R.string.stats_area_learning
    StatsArea.ZAKAT -> R.string.stats_area_zakat
}

internal fun areaIcon(area: StatsArea): ImageVector = when (area) {
    StatsArea.PRAYER -> Icons.Default.Schedule
    StatsArea.FASTING -> Icons.Default.Fastfood
    StatsArea.QURAN -> Icons.AutoMirrored.Filled.MenuBook
    StatsArea.TASBIH -> Icons.Default.TouchApp
    StatsArea.SAVED -> Icons.Default.Bookmark
    StatsArea.LEARNING -> Icons.Default.School
    StatsArea.ZAKAT -> Icons.Default.Payments
}

@StringRes
internal fun rangeLabelRes(kind: StatsRangeKind): Int = when (kind) {
    StatsRangeKind.WEEK -> R.string.stats_range_week
    StatsRangeKind.MONTH -> R.string.stats_range_month
    StatsRangeKind.YEAR -> R.string.stats_range_year
    StatsRangeKind.ALL_TIME -> R.string.stats_range_all
}

@Composable
internal fun rangeDescription(range: StatsRange): String = when (range.kind) {
    StatsRangeKind.ALL_TIME -> stringResource(R.string.stats_range_since, range.first.formatMediumDate())
    else -> stringResource(R.string.stats_range_dates, range.first.formatMediumDate(), range.last.formatMediumDate())
}

@StringRes
private fun prayerNameRes(name: PrayerName): Int = when (name) {
    PrayerName.FAJR -> R.string.prayer_fajr
    PrayerName.SUNRISE -> R.string.prayer_sunrise
    PrayerName.DHUHR -> R.string.prayer_dhuhr
    PrayerName.ASR -> R.string.prayer_asr
    PrayerName.MAGHRIB -> R.string.prayer_maghrib
    PrayerName.ISHA -> R.string.prayer_isha
}

@StringRes
private fun fastTypeRes(type: FastType): Int = when (type) {
    FastType.RAMADAN -> R.string.stats_fast_ramadan
    FastType.VOLUNTARY -> R.string.stats_fast_voluntary
    FastType.MAKEUP -> R.string.stats_fast_makeup
    FastType.EXPIATION -> R.string.stats_fast_expiation
    FastType.VOW -> R.string.stats_fast_vow
}

internal fun ActivitySummary.isUsed(area: StatsArea): Boolean = when (area) {
    StatsArea.PRAYER -> prayer.everUsed
    StatsArea.FASTING -> fasting.everUsed
    StatsArea.QURAN -> quran.everUsed
    StatsArea.TASBIH -> tasbih.everUsed
    StatsArea.SAVED -> saved.everUsed
    StatsArea.LEARNING -> learning.everUsed
    StatsArea.ZAKAT -> zakat.everUsed
}

/** Whole minutes, then hours and minutes: reading time is never worth seconds of precision. */
@Composable
internal fun formatReadingTime(seconds: Long): String {
    val minutes = seconds / SECONDS_PER_MINUTE
    return if (minutes < MINUTES_PER_HOUR) {
        stringResource(R.string.stats_duration_minutes, minutes.toInt())
    } else {
        stringResource(
            R.string.stats_duration_hours,
            (minutes / MINUTES_PER_HOUR).toInt(),
            (minutes % MINUTES_PER_HOUR).toInt(),
        )
    }
}

private const val SECONDS_PER_MINUTE = 60L
private const val MINUTES_PER_HOUR = 60L
private const val PERCENT = 100
private const val NEUTRAL_ALPHA = 0.45f

// ---------------------------------------------------------------------------------------------
// Colours. Not prayed and not fasted are a neutral grey: the page states what happened and does
// not grade it, and red would grade it.
// ---------------------------------------------------------------------------------------------

private object StatsColors {
    val onTime: Color get() = NimazColors.StatusColors.Prayed
    val late: Color get() = NimazColors.StatusColors.Pending
    val madeUp: Color get() = NimazColors.StatusColors.Qada
    // onSurfaceVariant at reduced alpha rather than `outline`, which all but vanishes on a dark
    // card: grey has to read as "a part of the bar", just not a graded one.
    val neutral: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = NEUTRAL_ALPHA)
    val excused: Color get() = NimazColors.FastingColors.Exempted
}

// ---------------------------------------------------------------------------------------------
// The summary card
// ---------------------------------------------------------------------------------------------

@Composable
internal fun AreaSummaryCard(
    area: StatsArea,
    summary: ActivitySummary,
    onOpen: () -> Unit,
    onNavigate: (Route) -> Unit,
) {
    val title = stringResource(areaTitleRes(area))
    NimazCard(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().testTag(StatisticsTags.areaCard(area)),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NimazIconWell(icon = areaIcon(area), color = MaterialTheme.colorScheme.primary, size = NimazIconWellSize.SMALL)
                Spacer(Modifier.width(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                NimazIcon(
                    imageVector = NimazIcons.Forward,
                    contentDescription = stringResource(R.string.stats_open_area, title),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            when (area) {
                StatsArea.PRAYER -> summary.prayer.inRange?.let { PrayerSummary(it, onNavigate) } ?: NothingInRange()
                StatsArea.FASTING -> summary.fasting.inRange?.let { FastingSummary(it, onNavigate) } ?: NothingInRange()
                StatsArea.QURAN -> summary.quran.inRange?.let { QuranSummary(it) } ?: NothingInRange()
                StatsArea.TASBIH -> summary.tasbih.inRange?.let { TasbihSummary(it) } ?: NothingInRange()
                StatsArea.SAVED -> summary.saved.inRange?.let { SavedSummary(it) } ?: NothingInRange()
                StatsArea.LEARNING -> summary.learning.inRange?.let { LearningSummary(it) } ?: NothingInRange()
                StatsArea.ZAKAT -> summary.zakat.inRange?.let { ZakatSummary(it) } ?: NothingInRange()
            }
        }
    }
}

@Composable
private fun NothingInRange() {
    BodyText(stringResource(R.string.stats_nothing_in_range))
}

@Composable
private fun Headline(text: String) {
    Text(text = text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun BodyText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

@Composable
private fun PrayerSummary(stats: PrayerStatsSummary, onNavigate: (Route) -> Unit) {
    val total = stats.total
    Headline(pluralStringResource(R.plurals.stats_prayer_headline, total.recorded, total.prayed, total.recorded))
    PrayerOutcomeBar(total)
    BodyText(pluralStringResource(R.plurals.stats_days_all_five, stats.daysWithAllFivePrayed, stats.daysWithAllFivePrayed))
    QadaLink(stats.qadaOwed, onNavigate)
}

@Composable
private fun FastingSummary(stats: FastingStatsSummary, onNavigate: (Route) -> Unit) {
    Headline(pluralStringResource(R.plurals.stats_fasts_kept, stats.totalFasted, stats.totalFasted))
    val byType = FastType.entries.mapNotNull { type ->
        stats.fastedByType[type]?.takeIf { it > 0 }?.let { "${stringResource(fastTypeRes(type))} $it" }
    }
    if (byType.isNotEmpty()) BodyText(byType.joinToString(" · "))
    MakeupLink(stats.makeupOwed, onNavigate)
}

@Composable
private fun QuranSummary(stats: QuranStatsSummary) {
    Headline(pluralStringResource(R.plurals.stats_verses_read_headline, stats.ayahsRead, stats.ayahsRead))
    if (stats.secondsRead > 0) {
        BodyText("${stringResource(R.string.stats_reading_time)}: ${formatReadingTime(stats.secondsRead)}")
    }
    stats.activeKhatam?.let { KhatamProgress(it.name, it.fraction) }
}

@Composable
private fun TasbihSummary(stats: TasbihStatsSummary) {
    Headline(pluralStringResource(R.plurals.stats_dhikr_headline, stats.totalCount, stats.totalCount))
    stats.top.firstOrNull()?.let { top ->
        BodyText("${stringResource(R.string.stats_top_dhikr)}: ${top.name ?: stringResource(R.string.stats_free_counter)}")
    }
}

@Composable
private fun SavedSummary(stats: SavedStatsSummary) {
    Headline(pluralStringResource(R.plurals.stats_saved_headline, stats.total, stats.total))
    BodyText(stringResource(R.string.stats_saved_all_time))
}

@Composable
private fun LearningSummary(stats: LearningStatsSummary) {
    QaidaProgress(stats)
}

@Composable
private fun ZakatSummary(stats: ZakatStatsSummary) {
    Headline(pluralStringResource(R.plurals.stats_zakat_headline, stats.calculations, stats.calculations))
    PaidByCurrency(stats)
}

// ---------------------------------------------------------------------------------------------
// Shared pieces
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrayerOutcomeBar(counts: PrayerOutcomeCounts, showLegend: Boolean = true) {
    val onTime = stringResource(R.string.on_time)
    val late = stringResource(R.string.late)
    val madeUp = stringResource(R.string.stats_made_up)
    val notPrayed = stringResource(R.string.stats_not_prayed)
    val neutral = StatsColors.neutral
    NimazStackedBar(
        segments = listOf(
            NimazBarSegment(counts.onTime, StatsColors.onTime, onTime),
            NimazBarSegment(counts.late, StatsColors.late, late),
            NimazBarSegment(counts.madeUp, StatsColors.madeUp, madeUp),
            NimazBarSegment(counts.notPrayed, neutral, notPrayed),
        ),
    )
    if (showLegend) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            NimazLegendItem(color = StatsColors.onTime, label = "$onTime ${counts.onTime}")
            NimazLegendItem(color = StatsColors.late, label = "$late ${counts.late}")
            NimazLegendItem(color = StatsColors.madeUp, label = "$madeUp ${counts.madeUp}")
            NimazLegendItem(color = neutral, label = "$notPrayed ${counts.notPrayed}")
        }
    }
}

@Composable
private fun QadaLink(owed: Int, onNavigate: (Route) -> Unit) {
    if (owed <= 0) return
    NimazButton(
        text = stringResource(R.string.stats_still_to_make_up, owed),
        onClick = { onNavigate(Route.QadaPrayers) },
        variant = NimazButtonVariant.TEXT,
        size = NimazButtonSize.SMALL,
        inline = true,
    )
}

@Composable
private fun MakeupLink(owed: Int, onNavigate: (Route) -> Unit) {
    if (owed <= 0) return
    NimazButton(
        text = stringResource(R.string.stats_makeup_owed, owed),
        onClick = { onNavigate(Route.MakeupFasts) },
        variant = NimazButtonVariant.TEXT,
        size = NimazButtonSize.SMALL,
        inline = true,
    )
}

@Composable
private fun KhatamProgress(name: String, fraction: Float) {
    BodyText(stringResource(R.string.stats_khatam_progress, name, (fraction * PERCENT).toInt()))
    NimazProgressTrack(progress = fraction)
}

@Composable
private fun QaidaProgress(stats: LearningStatsSummary) {
    Headline(stringResource(R.string.stats_qaida_lessons, stats.qaidaLessonsCompleted, stats.qaidaLessonsTotal))
    if (stats.qaidaLessonsTotal > 0) {
        NimazProgressTrack(progress = stats.qaidaLessonsCompleted.toFloat() / stats.qaidaLessonsTotal)
    }
    if (stats.qaidaStars > 0) {
        BodyText(pluralStringResource(R.plurals.stats_qaida_stars, stats.qaidaStars, stats.qaidaStars))
    }
}

@Composable
private fun PaidByCurrency(stats: ZakatStatsSummary) {
    if (stats.paidByCurrency.isEmpty()) {
        BodyText(stringResource(R.string.stats_zakat_none_paid))
    } else {
        stats.paidByCurrency.forEach { (currency, amount) ->
            LabelledValue("${stringResource(R.string.stats_zakat_paid)} · $currency", formatCurrency(amount, currency))
        }
    }
    if (stats.unpaid > 0) BodyText(stringResource(R.string.stats_zakat_unpaid, stats.unpaid))
}

@Composable
private fun LabelledValue(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(text = value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

// ---------------------------------------------------------------------------------------------
// The detail of one area
// ---------------------------------------------------------------------------------------------

@Composable
internal fun AreaDetail(area: StatsArea, summary: ActivitySummary, onNavigate: (Route) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        when (area) {
            StatsArea.PRAYER -> summary.prayer.inRange?.let { PrayerDetail(it, onNavigate) } ?: DetailCard { NothingInRange() }
            StatsArea.FASTING -> summary.fasting.inRange?.let { FastingDetail(it, onNavigate) } ?: DetailCard { NothingInRange() }
            StatsArea.QURAN -> summary.quran.inRange?.let { QuranDetail(it) } ?: DetailCard { NothingInRange() }
            StatsArea.TASBIH -> summary.tasbih.inRange?.let { TasbihDetail(it) } ?: DetailCard { NothingInRange() }
            StatsArea.SAVED -> summary.saved.inRange?.let { SavedDetail(it) } ?: DetailCard { NothingInRange() }
            StatsArea.LEARNING -> summary.learning.inRange?.let { DetailCard { QaidaProgress(it) } } ?: DetailCard { NothingInRange() }
            StatsArea.ZAKAT -> summary.zakat.inRange?.let { ZakatDetail(it) } ?: DetailCard { NothingInRange() }
        }
    }
}

@Composable
private fun DetailCard(content: @Composable ColumnScope.() -> Unit) {
    NimazCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
private fun PrayerDetail(stats: PrayerStatsSummary, onNavigate: (Route) -> Unit) {
    val total = stats.total
    NimazStatsGrid(
        stats = listOf(
            NimazStatData(total.onTime.toString(), stringResource(R.string.on_time), StatsColors.onTime),
            NimazStatData(total.late.toString(), stringResource(R.string.late), StatsColors.late),
            NimazStatData(total.madeUp.toString(), stringResource(R.string.stats_made_up), StatsColors.madeUp),
            NimazStatData(total.notPrayed.toString(), stringResource(R.string.stats_not_prayed), StatsColors.neutral),
        ),
    )
    DetailCard {
        Headline(pluralStringResource(R.plurals.stats_prayer_headline, total.recorded, total.prayed, total.recorded))
        PrayerOutcomeBar(total, showLegend = false)
        BodyText(pluralStringResource(R.plurals.stats_days_all_five, stats.daysWithAllFivePrayed, stats.daysWithAllFivePrayed))
        if (stats.inCongregation > 0) BodyText(stringResource(R.string.stats_in_congregation, stats.inCongregation))
        if (stats.unrecorded > 0) BodyText(pluralStringResource(R.plurals.stats_unrecorded, stats.unrecorded, stats.unrecorded))
        QadaLink(stats.qadaOwed, onNavigate)
    }
    NimazSectionHeader(title = stringResource(R.string.stats_by_prayer))
    DetailCard {
        PrayerName.entries.filter { it != PrayerName.SUNRISE }.forEach { name ->
            val counts = stats.byPrayer[name] ?: PrayerOutcomeCounts()
            LabelledValue(stringResource(prayerNameRes(name)), "${counts.prayed} / ${counts.recorded}")
            PrayerOutcomeBar(counts, showLegend = false)
        }
    }
}

@Composable
private fun FastingDetail(stats: FastingStatsSummary, onNavigate: (Route) -> Unit) {
    NimazStatsGrid(
        stats = listOf(
            NimazStatData(stats.totalFasted.toString(), stringResource(R.string.stats_fasts_kept_label), StatsColors.onTime),
            NimazStatData(stats.excused.toString(), stringResource(R.string.stats_fast_excused), StatsColors.excused),
            NimazStatData(stats.notFasted.toString(), stringResource(R.string.stats_fast_not_fasted), StatsColors.neutral),
            NimazStatData(stats.makeupKept.toString(), stringResource(R.string.stats_makeup_kept), StatsColors.madeUp),
        ),
    )
    val types = FastType.entries.mapNotNull { type -> stats.fastedByType[type]?.takeIf { it > 0 }?.let { type to it } }
    if (types.isNotEmpty()) {
        NimazSectionHeader(title = stringResource(R.string.stats_by_type))
        DetailCard { types.forEach { (type, count) -> LabelledValue(stringResource(fastTypeRes(type)), count.toString()) } }
    }
    if (stats.makeupOwed > 0 || stats.fidyaPaid > 0) {
        DetailCard {
            if (stats.fidyaPaid > 0) LabelledValue(stringResource(R.string.stats_fidya_paid), stats.fidyaPaid.toString())
            MakeupLink(stats.makeupOwed, onNavigate)
        }
    }
    if (stats.ramadans.isNotEmpty()) {
        NimazSectionHeader(title = stringResource(R.string.stats_ramadans))
        DetailCard {
            stats.ramadans.forEach { ramadan ->
                Headline(stringResource(R.string.ramadan_year_format, ramadan.hijriYear))
                NimazStackedBar(
                    segments = listOf(
                        NimazBarSegment(ramadan.fasted, StatsColors.onTime, stringResource(R.string.stats_fasts_kept_label)),
                        NimazBarSegment(ramadan.excused, StatsColors.excused, stringResource(R.string.stats_fast_excused)),
                        NimazBarSegment(ramadan.notFasted, StatsColors.neutral, stringResource(R.string.stats_fast_not_fasted)),
                    ),
                )
                BodyText(stringResource(R.string.stats_ramadan_row, ramadan.fasted, ramadan.excused, ramadan.notFasted))
            }
        }
    }
}

@Composable
private fun QuranDetail(stats: QuranStatsSummary) {
    NimazStatsGrid(
        stats = listOf(
            NimazStatData(stats.ayahsRead.toString(), stringResource(R.string.stats_verses_read)),
            NimazStatData(formatReadingTime(stats.secondsRead), stringResource(R.string.stats_reading_time)),
            NimazStatData(stats.daysRead.toString(), stringResource(R.string.stats_days_reading)),
            NimazStatData(stats.surahsTouched.toString(), stringResource(R.string.stats_surahs)),
        ),
    )
    NimazSectionHeader(title = stringResource(R.string.stats_khatam_title))
    DetailCard {
        stats.activeKhatam?.let { KhatamProgress(it.name, it.fraction) }
        LabelledValue(stringResource(R.string.stats_khatam_marked), stats.khatamAyahsMarked.toString())
        LabelledValue(stringResource(R.string.stats_khatams_completed), stats.khatamsCompletedInRange.toString())
    }
    BodyText(stringResource(R.string.stats_reading_note), Modifier.fillMaxWidth())
}

@Composable
private fun TasbihDetail(stats: TasbihStatsSummary) {
    NimazStatsGrid(
        stats = listOf(
            NimazStatData(stats.totalCount.toString(), stringResource(R.string.stats_dhikr_count)),
            NimazStatData(stats.sessions.toString(), stringResource(R.string.stats_sessions)),
        ),
    )
    if (stats.top.isNotEmpty()) {
        NimazSectionHeader(title = stringResource(R.string.stats_top_dhikr))
        DetailCard {
            stats.top.forEach { LabelledValue(it.name ?: stringResource(R.string.stats_free_counter), it.count.toString()) }
        }
    }
}

@Composable
private fun SavedDetail(stats: SavedStatsSummary) {
    DetailCard {
        Headline(pluralStringResource(R.plurals.stats_saved_headline, stats.total, stats.total))
        listOf(
            R.string.stats_saved_verses to stats.verses,
            R.string.stats_saved_verse_notes to stats.verseNotes,
            R.string.stats_saved_hadith to stats.hadith,
            R.string.stats_saved_duas to stats.duas,
            R.string.stats_saved_names to stats.names,
            R.string.stats_saved_prophets to stats.prophets,
            R.string.stats_saved_tafseer_highlights to stats.tafseerHighlights,
            R.string.stats_saved_tafseer_notes to stats.tafseerNotes,
        ).filter { it.second > 0 }.forEach { (label, count) -> LabelledValue(stringResource(label), count.toString()) }
    }
    BodyText(stringResource(R.string.stats_saved_all_time))
}

@Composable
private fun ZakatDetail(stats: ZakatStatsSummary) {
    DetailCard {
        Headline(pluralStringResource(R.plurals.stats_zakat_headline, stats.calculations, stats.calculations))
        PaidByCurrency(stats)
    }
}
