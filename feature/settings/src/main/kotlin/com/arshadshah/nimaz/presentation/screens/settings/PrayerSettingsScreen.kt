package com.arshadshah.nimaz.presentation.screens.settings

import androidx.annotation.DrawableRes
import com.arshadshah.nimaz.presentation.theme.AdaptiveSpacing
import com.arshadshah.nimaz.presentation.theme.nimazContentWidth
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material.icons.outlined.Nightlight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.common.formatClockTime
import com.arshadshah.nimaz.core.common.formatClockCompact
import com.arshadshah.nimaz.core.common.formatDayMonth
import com.arshadshah.nimaz.presentation.components.molecules.NimazPrayerDayStrip
import com.arshadshah.nimaz.presentation.components.molecules.NimazPrayerDayStripDefaults
import com.arshadshah.nimaz.presentation.foundation.tokens.prayerShortNameRes
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.AsrCalculation
import com.arshadshah.nimaz.domain.model.CalculationMethod
import com.arshadshah.nimaz.domain.model.HighLatitudeRule
import com.arshadshah.nimaz.domain.model.PrayerType
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardLevel
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.atoms.NimazSectionHeader
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.components.molecules.NimazBanner
import com.arshadshah.nimaz.presentation.components.molecules.NimazBannerVariant
import com.arshadshah.nimaz.presentation.components.molecules.NimazBottomSheet
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuDivider
import com.arshadshah.nimaz.presentation.components.molecules.NimazMenuGroup
import com.arshadshah.nimaz.presentation.components.molecules.NimazNumberStepper
import com.arshadshah.nimaz.presentation.components.molecules.NimazPrayerDayPoint
import com.arshadshah.nimaz.presentation.components.molecules.NimazSettingsItem
import com.arshadshah.nimaz.presentation.components.organisms.NimazBackTopAppBar
import com.arshadshah.nimaz.presentation.components.organisms.NimazListPicker
import com.arshadshah.nimaz.presentation.components.organisms.NimazPickerItem
import com.arshadshah.nimaz.presentation.theme.LocalUse24HourFormat
import com.arshadshah.nimaz.presentation.viewmodel.settings.NotificationSummary
import com.arshadshah.nimaz.presentation.viewmodel.settings.PrayerPreviewUiState
import com.arshadshah.nimaz.presentation.viewmodel.settings.PrayerSettingsUiState
import com.arshadshah.nimaz.presentation.viewmodel.settings.SettingsEvent
import com.arshadshah.nimaz.presentation.viewmodel.settings.SettingsViewModel
import java.time.LocalDateTime
import kotlin.math.abs
import kotlin.math.roundToInt
import com.arshadshah.nimaz.feature.settings.R as SettingsR
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox
import androidx.compose.foundation.lazy.rememberLazyListState

/**
 * Latitude from which the summer sky can stay too light for Fajr and Isha, so the high-latitude
 * rule starts to matter. Below it the notice would be a warning about nothing.
 */
private const val HIGH_LATITUDE_DEGREES = 48.0

/** The illustrations are 3:2, shown whole in their "How it works" sheet. */
private const val ILLUSTRATION_ASPECT = 3f / 2f

/**
 * Prayer-time calculation: how the times are worked out, how far to shift them, and where their
 * reminders live — under a live preview of today's times, so every change shows what it does.
 *
 * The preview is [SettingsViewModel.prayerPreview], built from the same use cases reminders read,
 * so it cannot disagree with them. A time the latest change moved turns gold on the strip.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrayerSettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToNotifications: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val prayerState by viewModel.prayerState.collectAsStateWithLifecycle()
    val preview by viewModel.prayerPreview.collectAsStateWithLifecycle()
    // Reactive summary sourced from DataStore, so the reminders row reflects edits made on the
    // notifications hub (a separate ViewModel instance) the moment we return here.
    val notificationSummary by viewModel.notificationSummary.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var showMethodPicker by rememberSaveable { mutableStateOf(false) }
    var showAsrPicker by rememberSaveable { mutableStateOf(false) }
    var showHighLatitudePicker by rememberSaveable { mutableStateOf(false) }
    var showAdjustments by rememberSaveable { mutableStateOf(false) }

    NimazScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            NimazBackTopAppBar(
                title = stringResource(R.string.prayer_settings_title),
                onBackClick = onNavigateBack,
                scrollBehavior = scrollBehavior
            )
        }
    ) { paddingValues ->
        val scrollbarState = rememberLazyListState()
        NimazScrollbarBox(
            state = scrollbarState,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
        ) {
            LazyColumn(
                state = scrollbarState,
                modifier = Modifier.fillMaxSize().nimazContentWidth(AdaptiveSpacing.maxContentWidth()).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item { Spacer(modifier = Modifier.height(4.dp)) }

                item { TodayPreviewCard(preview, prayerState.calculationMethod) }

                item { NimazSectionHeader(title = stringResource(R.string.prayer_settings_section_calculation)) }
                item {
                    // Each row has its own icon — a globe for who calculates, a low sun for the
                    // afternoon shadow, a moon for the short summer night.
                    NimazMenuGroup {
                        NimazSettingsItem(
                            icon = Icons.Default.Public,
                            tintIcon = true,
                            title = stringResource(R.string.calculation_method),
                            value = prayerState.calculationMethod.displayName(),
                            onClick = { showMethodPicker = true }
                        )
                        NimazMenuDivider(inset = false)
                        NimazSettingsItem(
                            icon = Icons.Default.WbTwilight,
                            tintIcon = true,
                            title = stringResource(R.string.asr_calculation),
                            value = asrLabel(prayerState.asrMethod),
                            onClick = { showAsrPicker = true }
                        )
                        NimazMenuDivider(inset = false)
                        NimazSettingsItem(
                            icon = Icons.Outlined.Nightlight,
                            tintIcon = true,
                            title = stringResource(R.string.high_latitude_method),
                            value = highLatitudeLabel(prayerState.highLatitudeRule),
                            onClick = { showHighLatitudePicker = true }
                        )
                    }
                }

                // Only where the rule actually matters, and only for a place the reader really has —
                // naming a fallback city's latitude would be a claim about somewhere they are not.
                val latitude = preview.latitude
                val city = preview.locationName
                if (latitude != null && city != null && abs(latitude) >= HIGH_LATITUDE_DEGREES) {
                    item {
                        NimazBanner(
                            title = stringResource(
                                R.string.prayer_settings_high_lat_notice,
                                city,
                                abs(latitude).roundToInt(),
                                stringResource(if (latitude >= 0) R.string.prayer_latitude_north else R.string.prayer_latitude_south),
                                highLatitudeLabel(prayerState.highLatitudeRule),
                            ),
                            variant = NimazBannerVariant.INFO,
                        )
                    }
                }

                item { NimazSectionHeader(title = stringResource(R.string.prayer_settings_section_finetune)) }
                item {
                    val adjusted = prayerState.adjustments().count { it.second != 0 }
                    NimazMenuGroup {
                        NimazSettingsItem(
                            icon = Icons.Default.Tune,
                            tintIcon = true,
                            title = stringResource(R.string.prayer_settings_adjust_title),
                            value = if (adjusted == 0) {
                                stringResource(R.string.prayer_settings_adjust_hint)
                            } else {
                                pluralStringResource(R.plurals.prayer_settings_adjusted_count, adjusted, adjusted)
                            },
                            onClick = { showAdjustments = true }
                        )
                    }
                }

                item { NimazSectionHeader(title = stringResource(R.string.prayer_settings_section_reminders)) }
                item {
                    NimazMenuGroup {
                        NimazSettingsItem(
                            icon = Icons.Default.NotificationsActive,
                            tintIcon = true,
                            title = stringResource(R.string.prayer_settings_reminders_title),
                            value = remindersSummary(notificationSummary),
                            onClick = onNavigateToNotifications
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    // Pickers reuse NimazListPicker: one grouped list where a tap chooses and closes, today's
    // resulting time beside each option, and the illustration behind "How it works".
    if (showMethodPicker) {
        NimazListPicker(
            title = stringResource(R.string.calculation_method),
            items = CalculationMethod.entries.map { method ->
                NimazPickerItem(
                    value = method,
                    title = method.displayName(),
                    description = calculationMethodRegion(method),
                )
            },
            selected = prayerState.calculationMethod,
            onSelected = { viewModel.onEvent(SettingsEvent.SetCalculationMethod(it)) },
            onDismiss = { showMethodPicker = false },
            intro = stringResource(R.string.prayer_method_picker_intro),
            explainer = {
                PickerIntro(SettingsR.drawable.prayer_settings_twilight_angle, R.string.prayer_method_picker_body)
            },
            // Fajr and Isha are the two times methods disagree on, so they are what each row shows.
            trailingContent = { item ->
                OptionTimes(
                    listOfNotNull(
                        preview.methodFajr[item.value]?.let { PrayerType.FAJR to it },
                        preview.methodIsha[item.value]?.let { PrayerType.ISHA to it },
                    ),
                )
            },
        )
    }

    if (showAsrPicker) {
        val today = preview.locationName?.let { stringResource(R.string.prayer_preview_today, it) }
            ?: stringResource(R.string.prayer_preview_today_plain)
        NimazListPicker(
            title = stringResource(R.string.asr_calculation),
            items = listOf(
                NimazPickerItem(
                    value = AsrCalculation.STANDARD,
                    title = stringResource(R.string.asr_standard),
                    description = stringResource(R.string.asr_standard_desc),
                    group = today,
                ),
                NimazPickerItem(
                    value = AsrCalculation.HANAFI,
                    title = stringResource(R.string.asr_hanafi),
                    description = stringResource(R.string.asr_hanafi_desc),
                    group = today,
                ),
            ),
            selected = prayerState.asrMethod,
            onSelected = { viewModel.onEvent(SettingsEvent.SetAsrMethod(it)) },
            onDismiss = { showAsrPicker = false },
            intro = stringResource(R.string.prayer_asr_picker_body),
            explainer = {
                PickerIntro(
                    if (prayerState.asrMethod == AsrCalculation.HANAFI) SettingsR.drawable.prayer_settings_asr_hanafi
                    else SettingsR.drawable.prayer_settings_asr_standard,
                    R.string.prayer_asr_picker_body,
                )
            },
            trailingContent = { item ->
                preview.asrTimes[item.value]?.let { OptionTimes(listOf(PrayerType.ASR to it)) }
            },
        )
    }

    if (showHighLatitudePicker) {
        // The rule only acts in summer, so each row shows what it does on the longest day here —
        // unless every rule gives the same times there, which one line says instead.
        val longestDay = preview.highLatitudeDate
        val known = longestDay != null && preview.highLatitudeTimes.isNotEmpty()
        val noEffect = known && !preview.highLatitudeMatters
        val latitude = preview.latitude
        val label = if (known && !noEffect) {
            val date = longestDay.formatDayMonth()
            preview.locationName?.let { stringResource(R.string.prayer_high_lat_on_date_in, date, it) }
                ?: stringResource(R.string.prayer_high_lat_on_date, date)
        } else {
            null
        }
        NimazListPicker(
            title = stringResource(R.string.high_latitude_method),
            items = listOf(
                HighLatitudeRule.MIDDLE_OF_THE_NIGHT to (R.string.middle_of_night to R.string.high_lat_middle_desc),
                HighLatitudeRule.SEVENTH_OF_THE_NIGHT to (R.string.seventh_of_night to R.string.high_lat_seventh_desc),
                HighLatitudeRule.TWILIGHT_ANGLE to (R.string.twilight_angle to R.string.high_lat_twilight_desc),
            ).map { (rule, text) ->
                NimazPickerItem(
                    value = rule,
                    title = stringResource(text.first),
                    description = stringResource(text.second),
                    group = label,
                )
            },
            selected = prayerState.highLatitudeRule,
            onSelected = { viewModel.onEvent(SettingsEvent.SetHighLatitudeRule(it)) },
            onDismiss = { showHighLatitudePicker = false },
            intro = if (noEffect && latitude != null) {
                stringResource(
                    R.string.prayer_high_lat_no_effect,
                    abs(latitude).roundToInt(),
                    stringResource(if (latitude >= 0) R.string.prayer_latitude_north else R.string.prayer_latitude_south),
                )
            } else {
                stringResource(R.string.prayer_high_lat_picker_body)
            },
            explainer = {
                PickerIntro(SettingsR.drawable.prayer_settings_high_latitude, R.string.prayer_high_lat_picker_body)
            },
            trailingContent = if (label != null) {
                { item ->
                    preview.highLatitudeTimes[item.value]?.let { (fajr, isha) ->
                        OptionTimes(listOf(PrayerType.FAJR to fajr, PrayerType.ISHA to isha))
                    }
                }
            } else {
                null
            },
        )
    }

    if (showAdjustments) {
        NimazBottomSheet(
            onDismissRequest = { showAdjustments = false },
            title = stringResource(R.string.prayer_settings_adjust_title),
            subtitle = stringResource(R.string.prayer_settings_adjust_body),
            onClose = { showAdjustments = false },
        ) {
            // A sheet of its own, so scrolling the settings page can no longer land on a stepper
            // and move a prayer time without the reader noticing. RAISED: the sheet is `surface`,
            // and a BASE group would vanish into it.
            NimazMenuGroup(level = NimazCardLevel.RAISED) {
                prayerState.adjustments().forEachIndexed { index, (prayer, minutes) ->
                    if (index > 0) NimazMenuDivider(inset = false)
                    AdjustmentRow(
                        prayer = prayer,
                        minutes = minutes,
                        result = preview.times[prayer.type],
                        changed = prayer.type in preview.changed,
                        onChange = { viewModel.onEvent(SettingsEvent.SetPrayerAdjustment(prayer.key, it)) },
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** A manual offset's prayer, the key [SettingsEvent.SetPrayerAdjustment] writes, and its label. */
private enum class AdjustedPrayer(val key: String, val type: PrayerType, val label: Int) {
    FAJR("fajr", PrayerType.FAJR, R.string.prayer_fajr),
    SUNRISE("sunrise", PrayerType.SUNRISE, R.string.prayer_sunrise),
    DHUHR("dhuhr", PrayerType.DHUHR, R.string.prayer_dhuhr),
    ASR("asr", PrayerType.ASR, R.string.prayer_asr),
    MAGHRIB("maghrib", PrayerType.MAGHRIB, R.string.prayer_maghrib),
    ISHA("isha", PrayerType.ISHA, R.string.prayer_isha),
}

private fun PrayerSettingsUiState.adjustments(): List<Pair<AdjustedPrayer, Int>> = listOf(
    AdjustedPrayer.FAJR to fajrAdjustment,
    AdjustedPrayer.SUNRISE to sunriseAdjustment,
    AdjustedPrayer.DHUHR to dhuhrAdjustment,
    AdjustedPrayer.ASR to asrAdjustment,
    AdjustedPrayer.MAGHRIB to maghribAdjustment,
    AdjustedPrayer.ISHA to ishaAdjustment,
)

/** Tag on the preview card, for the test that pins its height. */
internal const val PrayerPreviewCardTag = "prayer_preview_card"

/**
 * Today's six times on the daylight strip, recomputed as the reader changes a setting. The times
 * the latest change moved turn gold, and one line says by how much.
 */
@Composable
private fun TodayPreviewCard(preview: PrayerPreviewUiState, method: CalculationMethod) {
    val times = preview.times
    val sunrise = times[PrayerType.SUNRISE]
    val maghrib = times[PrayerType.MAGHRIB]
    val use24 = LocalUse24HourFormat.current
    NimazCard(
        style = NimazCardStyle.FILLED,
        shape = RoundedCornerShape(20.dp),
        tone = NimazTone.NEUTRAL,
        modifier = Modifier.testTag(PrayerPreviewCardTag),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = preview.locationName?.let { stringResource(R.string.prayer_preview_today, it) }
                        ?: stringResource(R.string.prayer_preview_today_plain),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = method.displayName(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            if (sunrise != null && maghrib != null) {
                val points = PrayerType.entries.mapNotNull { type ->
                    val at = times[type] ?: return@mapNotNull null
                    NimazPrayerDayPoint(
                        position = at.dayFraction(),
                        name = prayerLabel(type),
                        time = clock(at),
                        shortName = prayerShortLabel(type),
                        shortTime = at.toLocalTime().formatClockCompact(use24),
                        changed = type in preview.changed,
                    )
                }
                NimazPrayerDayStrip(
                    points = points,
                    sunriseFraction = sunrise.dayFraction(),
                    sunsetFraction = maghrib.dayFraction(),
                    contentDescription = stringResource(
                        R.string.prayer_preview_cd,
                        points.joinToString { "${it.name} ${it.time}" },
                    ),
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            val moved = PrayerType.entries.mapNotNull { type ->
                val minutes = preview.moves[type]?.takeIf { it != 0 } ?: return@mapNotNull null
                stringResource(
                    if (minutes > 0) R.string.prayer_preview_moved_later else R.string.prayer_preview_moved_earlier,
                    prayerLabel(type),
                    abs(minutes),
                )
            }
            if (moved.isNotEmpty()) {
                Text(
                    text = moved.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = NimazPrayerDayStripDefaults.changedTextColor(),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Text(
                text = stringResource(R.string.prayer_preview_note_default),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun AdjustmentRow(
    prayer: AdjustedPrayer,
    minutes: Int,
    result: LocalDateTime?,
    changed: Boolean,
    onChange: (Int) -> Unit,
) {
    NimazNumberStepper(
        value = minutes,
        onValueChange = onChange,
        // The row's name is composed, so the buttons are told it: "Increase Fajr", not six
        // identical "Increase"s.
        accessibilityLabel = stringResource(prayer.label),
        labelContent = {
            Column {
                Text(stringResource(prayer.label), style = MaterialTheme.typography.titleSmall)
                if (result != null) {
                    Text(
                        text = clock(result),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (changed) FontWeight.SemiBold else null,
                        // The same gold the preview strip marks a moved time with.
                        color = if (changed) NimazPrayerDayStripDefaults.changedTextColor()
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
    )
}

/** A picker's "How it works": the illustration, then the sentence that says what it shows. */
@Composable
private fun PickerIntro(@DrawableRes art: Int, body: Int) {
    Column {
        Illustration(art)
        IntroText(body)
    }
}

@Composable
private fun Illustration(@DrawableRes art: Int) {
    Image(
        painter = painterResource(art),
        // Decorative: the sentence under it says what it shows.
        contentDescription = null,
        contentScale = ContentScale.Crop,
        alignment = BiasAlignment(0f, 0.25f),
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(ILLUSTRATION_ASPECT)
            .clip(RoundedCornerShape(16.dp)),
    )
}

@Composable
private fun IntroText(body: Int) {
    Text(
        text = stringResource(body),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 10.dp),
    )
}

/**
 * Today's time under an option, at the row's end: the prayer's name muted, the time bold — one
 * line per prayer, so a method's Fajr and Isha line up down the list for comparison.
 */
@Composable
private fun OptionTimes(times: List<Pair<PrayerType, LocalDateTime>>) {
    if (times.isEmpty()) return
    Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(start = 8.dp)) {
        times.forEach { (type, at) ->
            val label = prayerLabel(type)
            val time = clock(at)
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) { append(label) }
                    append(" ")
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(time) }
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

/** A wall-clock time in the reader's 12/24-hour preference, like every other time in the app. */
@Composable
private fun clock(at: LocalDateTime): String =
    formatClockTime(at.hour, at.minute, LocalUse24HourFormat.current)

private fun LocalDateTime.dayFraction(): Float = (hour * 60 + minute) / 1440f

@Composable
private fun prayerLabel(type: PrayerType): String = stringResource(
    when (type) {
        PrayerType.FAJR -> R.string.prayer_fajr
        PrayerType.SUNRISE -> R.string.prayer_sunrise
        PrayerType.DHUHR -> R.string.prayer_dhuhr
        PrayerType.ASR -> R.string.prayer_asr
        PrayerType.MAGHRIB -> R.string.prayer_maghrib
        PrayerType.ISHA -> R.string.prayer_isha
    },
)

/** The short name under the strip — "Rise", "Mgrb" — from the widgets' translated set. */
@Composable
private fun prayerShortLabel(type: PrayerType): String =
    prayerShortNameRes(type.name)?.let { stringResource(it) } ?: prayerLabel(type)

@Composable
internal fun asrLabel(rule: AsrCalculation): String = stringResource(
    when (rule) {
        AsrCalculation.STANDARD -> R.string.asr_standard
        AsrCalculation.HANAFI -> R.string.asr_hanafi
    },
)

@Composable
private fun highLatitudeLabel(rule: HighLatitudeRule): String = stringResource(
    when (rule) {
        HighLatitudeRule.MIDDLE_OF_THE_NIGHT -> R.string.middle_of_night
        HighLatitudeRule.SEVENTH_OF_THE_NIGHT -> R.string.seventh_of_night
        HighLatitudeRule.TWILIGHT_ANGLE -> R.string.twilight_angle
    },
)

/**
 * The Adhan state and Fajr's reminder in one line — the full controls are one tap away on the
 * notifications hub. A master switch that is off outranks the per-prayer count: five prayers
 * "enabled" under it deliver nothing.
 */
@Composable
private fun remindersSummary(summary: NotificationSummary): String {
    val adhan = notificationsCountSummary(summary)
    if (!summary.notificationsMasterEnabled) return adhan
    val fajr = if (summary.reminderEnabled) {
        stringResource(R.string.prayer_picker_fajr_at,
            pluralStringResource(R.plurals.notif_reminder_minutes_before, summary.reminderMinutes, summary.reminderMinutes))
    } else {
        stringResource(R.string.prayer_settings_reminder_off)
    }
    return "$adhan · $fajr"
}

/**
 * "Notifications off" / "All prayers enabled" / "3 of 5 prayers enabled" — shared by this
 * screen's reminders row and the Settings list's Notifications row (S18).
 */
@Composable
internal fun notificationsCountSummary(summary: NotificationSummary): String {
    return when {
        !summary.notificationsMasterEnabled -> stringResource(R.string.prayer_settings_notifications_off)
        summary.enabledPrayerCount == NotificationSummary.TOTAL_PRAYER_COUNT ->
            stringResource(R.string.prayer_settings_all_prayers_enabled)
        summary.enabledPrayerCount == 0 -> stringResource(R.string.prayer_settings_no_prayers_enabled)
        else -> stringResource(
            R.string.prayer_settings_prayers_enabled_count,
            summary.enabledPrayerCount,
            NotificationSummary.TOTAL_PRAYER_COUNT,
        )
    }
}

/**
 * Region description for each calculation method, used as the picker item's
 * subtitle so users can pick by where they live rather than by an unfamiliar
 * acronym ("Used in Pakistan" beats "Karachi" if you don't already know it).
 */
@Composable
private fun calculationMethodRegion(method: CalculationMethod): String = when (method) {
    CalculationMethod.MUSLIM_WORLD_LEAGUE -> stringResource(R.string.calc_region_mwl)
    CalculationMethod.EGYPTIAN -> stringResource(R.string.calc_region_egyptian)
    CalculationMethod.KARACHI -> stringResource(R.string.calc_region_karachi)
    CalculationMethod.UMM_AL_QURA -> stringResource(R.string.calc_region_umm_al_qura)
    CalculationMethod.DUBAI -> stringResource(R.string.calc_region_dubai)
    CalculationMethod.MOON_SIGHTING_COMMITTEE -> stringResource(R.string.calc_region_moon_sighting)
    CalculationMethod.NORTH_AMERICA -> stringResource(R.string.calc_region_north_america)
    CalculationMethod.KUWAIT -> stringResource(R.string.calc_region_kuwait)
    CalculationMethod.QATAR -> stringResource(R.string.calc_region_qatar)
    CalculationMethod.SINGAPORE -> stringResource(R.string.calc_region_singapore)
    CalculationMethod.TURKEY -> stringResource(R.string.calc_region_turkey)
}
