package com.arshadshah.nimaz.presentation.screens.settings

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.AsrCalculation
import com.arshadshah.nimaz.domain.model.CalculationMethod
import com.arshadshah.nimaz.domain.model.HighLatitudeRule
import com.arshadshah.nimaz.domain.prayer.highLatitudeNightShare
import com.arshadshah.nimaz.domain.prayer.methodTwilight
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadge
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardDefaults
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardLevel
import com.arshadshah.nimaz.presentation.components.atoms.NimazDivider
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconVariant
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcons
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.atoms.NimazSectionHeader
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox
import com.arshadshah.nimaz.presentation.components.organisms.NimazBackTopAppBar
import com.arshadshah.nimaz.presentation.theme.nimazContentWidth
import com.arshadshah.nimaz.presentation.viewmodel.settings.PrayerPreviewUiState
import com.arshadshah.nimaz.presentation.viewmodel.settings.SettingsViewModel
import com.arshadshah.nimaz.feature.settings.R as SettingsR
import java.text.NumberFormat
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The three parts of "How prayer times work", and the `section` value of
 * `Route.PrayerTimesHelp` that opens the screen at each — one per prayer picker.
 */
enum class PrayerHelpSection(val key: String) {
    METHOD("method"),
    ASR("asr"),
    HIGH_LATITUDE("high_latitude");

    companion object {
        fun fromKey(key: String?): PrayerHelpSection? = entries.firstOrNull { it.key == key }
    }
}

/** Test tags: each section's heading, and the angle table's row for a method. */
internal fun prayerHelpSectionTag(section: PrayerHelpSection) = "prayer_help_section_${section.key}"
internal fun prayerHelpMethodRowTag(method: CalculationMethod) = "prayer_help_method_${method.name}"
internal fun prayerHelpAsrTag(asr: AsrCalculation) = "prayer_help_asr_${asr.name}"
internal fun prayerHelpRuleTag(rule: HighLatitudeRule) = "prayer_help_rule_${rule.name}"

/** From this width the sections sit in two columns (a tablet, or a phone on its side). */
private val TwoColumnWidth = 600.dp

/** The illustrations are 3:2 and shown whole, so the Asr pair keeps its sun and both pebbles. */
private const val ILLUSTRATION_ASPECT = 3f / 2f

/**
 * "How prayer times work": what the calculation method, the Asr rule and the high-latitude rule
 * each decide, with the reader's own choices marked "Yours".
 *
 * Every number on it comes from code. The angle table and the high-latitude shares are read from
 * adhan2's own parameters ([methodTwilight], [highLatitudeNightShare]) — the calculator the app's
 * times come from — and today's Asr under both rules is [SettingsViewModel.prayerPreview], the same
 * calculation reminders use. Nothing here can disagree with the times the app shows.
 *
 * Opened from a prayer picker's "How it works" (which closes the picker first) at [section].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrayerTimesHelpScreen(
    section: String?,
    onNavigateBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val prayerState by viewModel.prayerState.collectAsStateWithLifecycle()
    val preview by viewModel.prayerPreview.collectAsStateWithLifecycle()
    val method = prayerState.calculationMethod
    val asr = prayerState.asrMethod
    val rule = prayerState.highLatitudeRule

    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    // Each section's offset from the top of the scrolling column, measured once laid out.
    val offsets = remember { mutableStateMapOf<PrayerHelpSection, Float>() }
    // The viewport's top; a section's offset is where it sits below it plus how far we've scrolled.
    var viewportTop by remember { mutableFloatStateOf(0f) }
    fun Modifier.anchor(target: PrayerHelpSection) = onGloballyPositioned {
        offsets[target] = it.positionInRoot().y - viewportTop + scrollState.value
    }
    fun jumpTo(target: PrayerHelpSection) {
        offsets[target]?.let { y -> scope.launch { scrollState.animateScrollTo(y.roundToInt()) } }
    }

    // Open at the section the picker was about, once: a rotation keeps where the reader scrolled.
    val opening = PrayerHelpSection.fromKey(section)
    var opened by rememberSaveable { mutableStateOf(false) }
    val openingOffset = opening?.let { offsets[it] }
    LaunchedEffect(openingOffset) {
        if (!opened && openingOffset != null) {
            scrollState.scrollTo(openingOffset.roundToInt())
            opened = true
        }
    }

    NimazScreenScaffold(
        topBar = {
            NimazBackTopAppBar(
                title = stringResource(R.string.prayer_help_title),
                onBackClick = onNavigateBack,
            )
        },
    ) { padding ->
        NimazScrollbarBox(
            state = scrollState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val twoColumns = maxWidth >= TwoColumnWidth
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { viewportTop = it.positionInRoot().y }
                        .verticalScroll(scrollState)
                        .nimazContentWidth(if (twoColumns) 1100.dp else 640.dp)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.prayer_help_intro),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    JumpCard(
                        title = stringResource(R.string.prayer_help_section_twilight),
                        setting = stringResource(R.string.calculation_method),
                        value = method.displayName(),
                        onClick = { jumpTo(PrayerHelpSection.METHOD) },
                    )
                    JumpCard(
                        title = stringResource(R.string.prayer_asr),
                        setting = stringResource(R.string.asr_calculation),
                        value = asrLabel(asr),
                        onClick = { jumpTo(PrayerHelpSection.ASR) },
                    )
                    JumpCard(
                        title = stringResource(R.string.prayer_help_section_high_lat),
                        setting = stringResource(R.string.high_latitude_method),
                        value = highLatitudeLabel(rule),
                        onClick = { jumpTo(PrayerHelpSection.HIGH_LATITUDE) },
                    )

                    val twilight: @Composable ColumnScope.() -> Unit = {
                        TwilightSection(method, Modifier.anchor(PrayerHelpSection.METHOD))
                    }
                    val asrAndHighLatitude: @Composable ColumnScope.() -> Unit = {
                        AsrSection(asr, preview, Modifier.anchor(PrayerHelpSection.ASR))
                        HighLatitudeSection(rule, method, preview, Modifier.anchor(PrayerHelpSection.HIGH_LATITUDE))
                    }
                    if (twoColumns) {
                        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp), content = twilight)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp), content = asrAndHighLatitude)
                        }
                    } else {
                        twilight()
                        asrAndHighLatitude()
                    }

                    NimazButton(
                        text = stringResource(R.string.prayer_help_back),
                        onClick = onNavigateBack,
                        fullWidth = true,
                        modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
                    )
                }
            }
        }
    }
}

/** One of the three cards at the top: the setting, the reader's choice, and a jump to it. */
@Composable
private fun JumpCard(title: String, setting: String, value: String, onClick: () -> Unit) {
    val goTo = stringResource(R.string.prayer_help_jump_cd, title)
    NimazCard(
        onClick = onClick,
        level = NimazCardLevel.RAISED,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = goTo },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = buildAnnotatedString {
                        append(setting)
                        append(" · ")
                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)) {
                            append(value)
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            NimazIcon(imageVector = NimazIcons.Forward, contentDescription = null, variant = NimazIconVariant.MUTED)
        }
    }
}

@Composable
private fun TwilightSection(method: CalculationMethod, modifier: Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val degrees = remember(locale) { NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 1 } }
    val rows = remember { CalculationMethod.entries.associateWith(::methodTwilight) }
    NimazSectionHeader(
        title = stringResource(R.string.prayer_help_section_twilight),
        modifier = modifier.testTag(prayerHelpSectionTag(PrayerHelpSection.METHOD)),
    )
    Illustration(SettingsR.drawable.prayer_settings_twilight_angle)
    BodyText(stringResource(R.string.prayer_help_twilight_body))
    BodyText(stringResource(R.string.prayer_help_twilight_table_lead))
    NimazCard(level = NimazCardLevel.RAISED, modifier = Modifier.fillMaxWidth()) {
        TableRow(
            name = { TableHeader(stringResource(R.string.prayer_help_col_method), TextAlign.Start) },
            fajr = stringResource(R.string.prayer_fajr),
            isha = stringResource(R.string.prayer_isha),
            header = true,
        )
        rows.forEach { (each, twilight) ->
            NimazDivider()
            val yours = each == method
            Box(
                modifier = Modifier
                    .testTag(prayerHelpMethodRowTag(each))
                    .then(
                        if (yours) Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                        else Modifier
                    ),
            ) {
                TableRow(
                    name = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = each.displayName(),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (yours) FontWeight.SemiBold else null,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (yours) YoursBadge(Modifier.padding(start = 6.dp))
                        }
                    },
                    fajr = stringResource(R.string.prayer_help_degrees, degrees.format(twilight.fajrAngle)),
                    isha = twilight.ishaAngle?.let { stringResource(R.string.prayer_help_degrees, degrees.format(it)) }
                        ?: stringResource(R.string.prayer_help_minutes_after_maghrib, twilight.ishaMinutesAfterMaghrib ?: 0),
                )
            }
        }
    }
    // Only the rules adhan2 actually applies: a fixed Isha interval, and the Moon Sighting
    // Committee's seasonal limits. adhan2 0.0.7 has no Ramadan change, so nothing claims one.
    rows.filterValues { it.ishaMinutesAfterMaghrib != null }.forEach { (each, twilight) ->
        NoteText(stringResource(R.string.prayer_help_interval_note, each.displayName(), twilight.ishaMinutesAfterMaghrib ?: 0))
    }
    rows.filterValues { it.seasonalLimits }.keys.forEach { each ->
        NoteText(stringResource(R.string.prayer_help_seasonal_note, each.displayName()))
    }
}

@Composable
private fun TableRow(name: @Composable () -> Unit, fajr: String, isha: String, header: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) { name() }
        if (header) {
            TableHeader(fajr, TextAlign.End, Modifier.width(64.dp))
            TableHeader(isha, TextAlign.End, Modifier.width(72.dp))
        } else {
            TableValue(fajr, Modifier.width(64.dp))
            TableValue(isha, Modifier.width(72.dp))
        }
    }
}

@Composable
private fun TableHeader(text: String, align: TextAlign, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(LocalConfiguration.current.locales[0]),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = align,
        modifier = modifier,
    )
}

@Composable
private fun TableValue(text: String, modifier: Modifier) {
    Text(text = text, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End, modifier = modifier)
}

@Composable
private fun AsrSection(asr: AsrCalculation, preview: PrayerPreviewUiState, modifier: Modifier) {
    NimazSectionHeader(
        title = stringResource(R.string.prayer_asr),
        modifier = modifier.testTag(prayerHelpSectionTag(PrayerHelpSection.ASR)),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ChoiceCard(
            yours = asr == AsrCalculation.STANDARD,
            art = SettingsR.drawable.prayer_settings_asr_standard,
            title = stringResource(R.string.prayer_help_asr_standard_name),
            body = stringResource(R.string.prayer_help_asr_standard_caption),
            modifier = Modifier
                .weight(1f)
                .testTag(prayerHelpAsrTag(AsrCalculation.STANDARD)),
        )
        ChoiceCard(
            yours = asr == AsrCalculation.HANAFI,
            art = SettingsR.drawable.prayer_settings_asr_hanafi,
            title = stringResource(R.string.asr_hanafi),
            body = stringResource(R.string.prayer_help_asr_hanafi_caption),
            modifier = Modifier
                .weight(1f)
                .testTag(prayerHelpAsrTag(AsrCalculation.HANAFI)),
        )
    }
    BodyText(stringResource(R.string.prayer_help_asr_body))
    // Today's Asr under both rules, from the same calculation the reminders use — only when known.
    val standard = preview.asrTimes[AsrCalculation.STANDARD]
    val hanafi = preview.asrTimes[AsrCalculation.HANAFI]
    if (standard != null && hanafi != null) {
        val city = preview.locationName
        BodyText(
            if (city != null) stringResource(R.string.prayer_help_asr_today_in, city, clock(standard), clock(hanafi))
            else stringResource(R.string.prayer_help_asr_today, clock(standard), clock(hanafi))
        )
    }
}

@Composable
private fun HighLatitudeSection(
    rule: HighLatitudeRule,
    method: CalculationMethod,
    preview: PrayerPreviewUiState,
    modifier: Modifier,
) {
    val locale = LocalConfiguration.current.locales[0]
    val number = remember(locale) { NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 2 } }
    val twilight = remember(method) { methodTwilight(method) }
    val angleShare = remember(method) { highLatitudeNightShare(HighLatitudeRule.TWILIGHT_ANGLE, method) }
    NimazSectionHeader(
        title = stringResource(R.string.prayer_help_section_high_lat),
        modifier = modifier.testTag(prayerHelpSectionTag(PrayerHelpSection.HIGH_LATITUDE)),
    )
    Illustration(SettingsR.drawable.prayer_settings_high_latitude)
    BodyText(stringResource(R.string.prayer_help_high_lat_body))
    listOf(
        HighLatitudeRule.MIDDLE_OF_THE_NIGHT to stringResource(R.string.prayer_help_rule_middle),
        HighLatitudeRule.SEVENTH_OF_THE_NIGHT to stringResource(R.string.prayer_help_rule_seventh),
        HighLatitudeRule.TWILIGHT_ANGLE to stringResource(
            R.string.prayer_help_rule_angle,
            stringResource(R.string.prayer_help_degrees, number.format(twilight.fajrAngle)),
            number.format(angleShare.fajr),
        ),
    ).forEach { (each, sentence) ->
        ChoiceCard(
            yours = each == rule,
            art = null,
            title = highLatitudeLabel(each),
            body = sentence,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(prayerHelpRuleTag(each)),
        )
    }
    NoteText(stringResource(R.string.prayer_help_rule_note))
    // Said only when it is computed: every rule gives the same times here on the longest day.
    // Never under a method with its own seasonal limits, where the rules agree at any latitude
    // because adhan2 does not use them — the twilight section's seasonal note says why.
    val latitude = preview.latitude
    if (latitude != null && preview.ruleHasNoEffect) {
        NoteText(
            stringResource(
                R.string.prayer_high_lat_no_effect,
                abs(latitude).roundToInt(),
                stringResource(if (latitude >= 0) R.string.prayer_latitude_north else R.string.prayer_latitude_south),
            )
        )
    }
}

/** An option the reader may have chosen: outlined in the accent and tagged "Yours" if so. */
@Composable
private fun ChoiceCard(
    yours: Boolean,
    @DrawableRes art: Int?,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
) {
    val container = MaterialTheme.colorScheme.surfaceContainer
    NimazCard(
        selected = yours,
        colors = NimazCardDefaults.selectable(
            container = container,
            activeContainer = container,
            activeBorder = MaterialTheme.colorScheme.primary,
            activeBorderWidth = 2.dp,
        ),
        modifier = modifier,
    ) {
        if (art != null) {
            Image(
                painter = painterResource(art),
                // Decorative: the caption says what it shows.
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(ILLUSTRATION_ASPECT),
            )
        }
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (yours) YoursBadge(Modifier.padding(start = 6.dp))
            }
            Spacer(Modifier.height(2.dp))
            Text(text = body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun YoursBadge(modifier: Modifier = Modifier) {
    NimazBadge(
        text = stringResource(R.string.prayer_help_yours),
        tone = NimazTone.ACCENT,
        size = NimazBadgeSize.SMALL,
        modifier = modifier,
    )
}

@Composable
private fun Illustration(@DrawableRes art: Int) {
    Image(
        painter = painterResource(art),
        // Decorative: the text under it says what it shows.
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(ILLUSTRATION_ASPECT)
            .clip(RoundedCornerShape(16.dp)),
    )
}

@Composable
private fun BodyText(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun NoteText(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
