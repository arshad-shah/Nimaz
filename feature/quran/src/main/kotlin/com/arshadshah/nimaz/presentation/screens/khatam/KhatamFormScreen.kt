package com.arshadshah.nimaz.presentation.screens.khatam

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.material3.Surface
import com.arshadshah.nimaz.presentation.components.molecules.NimazAccordion
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.Khatam
import com.arshadshah.nimaz.presentation.components.atoms.NimazButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazButtonType
import com.arshadshah.nimaz.presentation.components.atoms.NimazButtonVariant
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.atoms.NimazSwitch
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.components.molecules.NimazConfirmDialog
import com.arshadshah.nimaz.presentation.components.molecules.NimazDatePickerDialog
import com.arshadshah.nimaz.presentation.components.molecules.NimazDropdownField
import com.arshadshah.nimaz.presentation.components.molecules.NimazDropdownItem
import com.arshadshah.nimaz.presentation.components.molecules.NimazDropdownMenu
import com.arshadshah.nimaz.presentation.components.molecules.NimazDropdownRow
import com.arshadshah.nimaz.presentation.components.molecules.NimazFieldDefaults
import com.arshadshah.nimaz.presentation.components.molecules.NimazFieldLabel
import com.arshadshah.nimaz.presentation.components.molecules.NimazFieldVariant
import com.arshadshah.nimaz.presentation.components.molecules.NimazLoadingState
import com.arshadshah.nimaz.presentation.components.molecules.NimazNumberStepper
import com.arshadshah.nimaz.presentation.components.molecules.NimazNumberStepperVariant
import com.arshadshah.nimaz.presentation.components.molecules.NimazTextField
import com.arshadshah.nimaz.presentation.foundation.time.NimazTime
import com.arshadshah.nimaz.core.common.formatClockTime
import com.arshadshah.nimaz.presentation.theme.LocalUse24HourFormat
import java.text.NumberFormat
import com.arshadshah.nimaz.presentation.components.molecules.NimazTimePickerDialog
import com.arshadshah.nimaz.presentation.components.organisms.NimazBackTopAppBar
import com.arshadshah.nimaz.presentation.foundation.tokens.KhatamProgressRing
import com.arshadshah.nimaz.presentation.theme.NimazSpacing
import com.arshadshah.nimaz.presentation.viewmodel.quran.KhatamEvent
import com.arshadshah.nimaz.presentation.viewmodel.quran.KhatamFormMode
import com.arshadshah.nimaz.presentation.viewmodel.quran.KhatamFormUiState
import com.arshadshah.nimaz.presentation.viewmodel.quran.KhatamPacePreset
import com.arshadshah.nimaz.presentation.viewmodel.quran.KhatamViewModel
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox
import androidx.compose.foundation.lazy.rememberLazyListState

/**
 * One form, two modes.
 *
 * Create and Edit differ only in what they preload, what the primary action says, and
 * whether the overflow menu is shown — so they share a single composable rather than
 * existing as two near-identical screens that drift apart.
 *
 * @param khatamId null to create, non-null to edit.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KhatamFormScreen(
    khatamId: Long? = null,
    onNavigateBack: () -> Unit,
    viewModel: KhatamViewModel = hiltViewModel(),
) {
    val state by viewModel.formState.collectAsStateWithLifecycle()
    var menuExpanded by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showArchiveConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(khatamId) {
        if (khatamId == null) {
            viewModel.onEvent(KhatamEvent.StartCreate())
        } else {
            viewModel.onEvent(KhatamEvent.StartEdit(khatamId))
        }
    }

    // Navigate only once the write has actually committed.
    LaunchedEffect(state.saveComplete) {
        if (state.saveComplete) {
            viewModel.onEvent(KhatamEvent.ConsumeSaveComplete)
            onNavigateBack()
        }
    }

    val editId = (state.mode as? KhatamFormMode.Edit)?.khatamId

    NimazScreenScaffold(
        topBar = {
            NimazBackTopAppBar(
                title = stringResource(
                    if (state.isEdit) R.string.khatam_edit_title else R.string.khatam_new
                ),
                onBackClick = onNavigateBack,
                actions = {
                    if (state.isEdit && editId != null) {
                        Box {
                            NimazIconButton(
                                icon = Icons.Default.MoreVert,
                                onClick = { menuExpanded = true },
                                contentDescription =
                                    stringResource(R.string.khatam_more_actions),
                            )
                            // Destructive actions live in the overflow menu rather than an
                            // inline "danger zone", which put delete a full scroll away
                            // from the save button.
                            NimazDropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                            ) {
                                if (!state.isActiveKhatam) {
                                    NimazDropdownRow(
                                        text = stringResource(R.string.khatam_set_active),
                                        leadingIcon = Icons.Default.Star,
                                        onClick = {
                                            menuExpanded = false
                                            viewModel.onEvent(
                                                KhatamEvent.SetActiveKhatam(editId)
                                            )
                                        },
                                    )
                                }
                                NimazDropdownRow(
                                    text = stringResource(R.string.khatam_action_archive),
                                    leadingIcon = Icons.Default.Archive,
                                    onClick = {
                                        menuExpanded = false
                                        showArchiveConfirm = true
                                    },
                                )
                                NimazDropdownRow(
                                    text = stringResource(R.string.khatam_action_delete),
                                    leadingIcon = Icons.Default.Delete,
                                    destructive = true,
                                    onClick = {
                                        menuExpanded = false
                                        showDeleteConfirm = true
                                    },
                                )
                            }
                        }
                    }
                },
            )
        },
        bottomBar = {
            // The keyboard is handled here and only here: the bar rides on top of it, and the
            // Scaffold hands the content this bar's height. The window itself does not pan
            // (MainActivity is adjustResize), so nothing else may add the keyboard again.
            if (!state.isLoading) Surface(color = MaterialTheme.colorScheme.surface) {
                NimazButton(
                    text = stringResource(if (state.isEdit) R.string.khatam_action_save else R.string.khatam_action_begin),
                    onClick = { viewModel.onEvent(KhatamEvent.SaveKhatam) },
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(NimazSpacing.Large),
                    type = NimazButtonType.PILL,
                    loading = state.isSaving,
                    enabled = !state.isSaving,
                    fullWidth = true,
                )
            }
        },
    ) { padding ->
        if (state.isLoading) {
            NimazLoadingState(modifier = Modifier.padding(padding))
        } else {
            KhatamFormContent(
                state = state,
                contentPadding = padding,
                onEvent = viewModel::onEvent,
            )
        }
    }

    if (showArchiveConfirm && editId != null) {
        NimazConfirmDialog(
            title = stringResource(R.string.khatam_archive_title),
            message = stringResource(R.string.khatam_archive_message, state.name),
            confirmText = stringResource(R.string.khatam_action_archive),
            cancelText = stringResource(R.string.cancel),
            onConfirm = {
                viewModel.onEvent(KhatamEvent.AbandonKhatam(editId))
                showArchiveConfirm = false
                onNavigateBack()
            },
            onDismiss = { showArchiveConfirm = false },
        )
    }

    if (showDeleteConfirm && editId != null) {
        NimazConfirmDialog(
            title = stringResource(R.string.khatam_delete_title),
            message = stringResource(R.string.khatam_delete_message, state.name),
            confirmText = stringResource(R.string.delete),
            cancelText = stringResource(R.string.cancel),
            isDestructive = true,
            onConfirm = {
                viewModel.onEvent(KhatamEvent.DeleteKhatam(editId))
                showDeleteConfirm = false
                onNavigateBack()
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }
}

@Composable
private fun KhatamFormContent(
    state: KhatamFormUiState,
    contentPadding: PaddingValues,
    onEvent: (KhatamEvent) -> Unit,
) {
    var notesExpanded by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    val formatter = rememberKhatamDateFormatter()

    val presetItems = KhatamPacePreset.entries.map { preset ->
        NimazDropdownItem(
            value = preset,
            label = stringResource(presetLabelRes(preset)),
            description = preset.targetAyahs()?.let {
                pluralStringResource(R.plurals.khatam_ayahs_per_day, it, it)
            },
        )
    }

    val scrollbarState = rememberLazyListState()
    // The list ENDS at the Save bar rather than running under it with a bottom content padding.
    // The bar grows by the keyboard's height (its imePadding), and a list that kept its full
    // height would still count the rows behind the bar and the keyboard as "visible": the note
    // being typed in sat under the keyboard and nothing scrolled it up. A viewport that shrinks
    // is what makes the focused field scroll itself into view. The top keeps the content
    // padding, so the form still scrolls behind the frosted top bar.
    val bottomBarHeight = contentPadding.calculateBottomPadding()
    NimazScrollbarBox(
        state = scrollbarState,
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = bottomBarHeight)
            .consumeWindowInsets(PaddingValues(bottom = bottomBarHeight)),
    ) {
        LazyColumn(
            state = scrollbarState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = NimazSpacing.Large,
                end = NimazSpacing.Large,
                top = contentPadding.calculateTopPadding() + NimazSpacing.Small,
                bottom = NimazSpacing.ExtraLarge,
            ),
            // A field's label belongs to the field below it, so the gap *between* fields has to
            // be wider than the 8dp label-to-field gap inside one. At 8dp each label sat as close
            // to the field above as to its own, and the intro ran into "Khatam Name" (#781).
            verticalArrangement = Arrangement.spacedBy(NimazSpacing.ExtraLarge),
        ) {
            if (!state.isEdit) {
                item(key = "introduction") {
                    Column(verticalArrangement = Arrangement.spacedBy(NimazSpacing.Small)) {
                        Text(stringResource(R.string.khatam_form_intro), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.khatam_form_intro_detail), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            // On edit, lead with progress and state plainly that editing won't touch it.
            if (state.isEdit) {
                item(key = "progress-note") {
                    NimazCard(
                        modifier = Modifier.fillMaxWidth(),
                        tone = NimazTone.NEUTRAL,
                        style = NimazCardStyle.ELEVATED,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(NimazSpacing.Medium),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            KhatamProgressRing(
                                progress = state.totalAyahsRead.toFloat() /
                                        Khatam.TOTAL_QURAN_AYAHS,
                                size = 44.dp,
                                strokeWidth = 5.dp,
                            )
                            Spacer(Modifier.width(NimazSpacing.Medium))
                            Column {
                                Text(
                                    text = pluralStringResource(
                                        R.plurals.khatam_ayahs_read_plural,
                                        state.totalAyahsRead,
                                        state.totalAyahsRead,
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = stringResource(R.string.khatam_edit_progress_note),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "name") {
                // This is the field that made the mismatch visible: an OutlinedTextField with a
                // notched border and a floating label, directly above a NimazDropdownField with a
                // label above an outlined card. Same form, two ideas of what a field is.
                NimazTextField(
                    value = state.name,
                    onValueChange = { onEvent(KhatamEvent.UpdateName(it)) },
                    label = stringResource(R.string.khatam_name_label),
                    required = true,
                    placeholder = stringResource(R.string.khatam_name_placeholder),
                    error = state.errorRes?.let { stringResource(it) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item(key = "pace") {
                // A dropdown rather than a chip row: four options, each wanting a subtitle,
                // do not fit one line of chips at larger font scales.
                NimazDropdownField(
                    items = presetItems,
                    selected = state.preset,
                    onSelected = { onEvent(KhatamEvent.SelectPreset(it)) },
                    label = stringResource(R.string.khatam_field_pace),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(NimazSpacing.Small))
                // No formatValue on purpose: the stepper's editable field parses its own
                // display text back to an Int, so a formatted "208 ayahs / day" made direct
                // entry impossible. The unit is drawn under the number (`unit`) and the field
                // stays numeric, which is also what gets the number keyboard on tap; `label`
                // names the buttons for TalkBack.
                NimazNumberStepper(
                    value = state.dailyTarget,
                    onValueChange = { onEvent(KhatamEvent.UpdateDailyTarget(it)) },
                    modifier = Modifier.fillMaxWidth(),
                    variant = NimazNumberStepperVariant.SPREAD,
                    label = stringResource(R.string.khatam_ayahs_per_day_label),
                    unit = stringResource(R.string.khatam_ayahs_per_day_label),
                    minValue = 1,
                    maxValue = 1000,
                )
            }

            item(key = "projection") {
                val days = state.projectedDays
                if (days != null) {
                    NimazCard(
                        modifier = Modifier.fillMaxWidth(),
                        tone = NimazTone.NEUTRAL,
                        style = NimazCardStyle.ELEVATED,
                    ) {
                        Column(Modifier.padding(NimazSpacing.Medium)) {
                            Text(
                                text = stringResource(
                                    R.string.khatam_projected_finish,
                                    formatter.format(System.currentTimeMillis() + days * DAY_MILLIS),
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = pluralStringResource(
                                    R.plurals.khatam_ayahs_remaining,
                                    state.remainingAyahs,
                                    // "6,236", as every other count in the app is grouped.
                                    NumberFormat.getIntegerInstance().format(state.remainingAyahs),
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item(key = "deadline") {
                // A button, not a field — but it answers a form question, so it wears the family's
                // label rather than a screen-local imitation of one.
                NimazFieldLabel(
                    text = stringResource(R.string.khatam_field_deadline),
                    optionalLabel = stringResource(R.string.khatam_optional),
                    modifier = Modifier.padding(bottom = NimazFieldDefaults.LabelGap),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NimazButton(
                        text = state.deadline?.let { formatter.format(it) }
                            ?: stringResource(R.string.khatam_deadline_not_set),
                        onClick = { showDatePicker = true },
                        variant = NimazButtonVariant.OUTLINED,
                        leadingIcon = Icons.Default.CalendarMonth,
                        modifier = Modifier.weight(1f),
                    )
                    if (state.deadline != null) {
                        NimazIconButton(
                            icon = Icons.Default.Close,
                            onClick = { onEvent(KhatamEvent.UpdateDeadline(null)) },
                            contentDescription = stringResource(R.string.khatam_deadline_clear),
                        )
                    }
                }
            }

            item(key = "reminder") {
                NimazFieldLabel(
                    text = stringResource(R.string.khatam_field_reminder),
                    modifier = Modifier.padding(bottom = NimazFieldDefaults.LabelGap),
                )
                NimazCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = NimazTone.NEUTRAL,
                    style = NimazCardStyle.OUTLINED,
                    elevation = 0.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(NimazSpacing.Medium),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        // Stored as "HH:mm"; shown in the app's clock, so a 12-hour reader sees
                        // "6:00 AM" here as on every other time, not "06:00".
                        val reminder = NimazTime.parse(state.reminderTime ?: DEFAULT_REMINDER_TIME)
                        NimazButton(
                            text = formatClockTime(reminder.hour, reminder.minute, LocalUse24HourFormat.current),
                            onClick = { showTimePicker = true },
                            variant = NimazButtonVariant.TEXT,
                            enabled = state.reminderEnabled,
                        )
                        NimazSwitch(
                            checked = state.reminderEnabled,
                            onCheckedChange = { enabled ->
                                onEvent(KhatamEvent.UpdateReminderEnabled(enabled))
                                if (enabled && state.reminderTime == null) {
                                    onEvent(KhatamEvent.UpdateReminderTime(DEFAULT_REMINDER_TIME))
                                }
                            },
                        )
                    }
                }
            }

            item(key = "notes") {
                NimazAccordion(
                    title = stringResource(R.string.field_notes),
                    subtitle = if (state.notes.isBlank()) stringResource(R.string.khatam_optional) else state.notes,
                    expanded = notesExpanded,
                    onExpandedChange = { notesExpanded = it },
                ) {
                    NimazTextField(
                        value = state.notes,
                        onValueChange = { onEvent(KhatamEvent.UpdateNotes(it)) },
                        label = stringResource(R.string.field_notes),
                        variant = NimazFieldVariant.NOTE,
                        placeholder = stringResource(R.string.khatam_notes_placeholder),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

        }
    }

    if (showDatePicker) {
        NimazDatePickerDialog(
            selectedDateMillis = state.deadline,
            onConfirm = {
                onEvent(KhatamEvent.UpdateDeadline(it))
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
            title = stringResource(R.string.khatam_field_deadline),
        )
    }

    if (showTimePicker) {
        NimazTimePickerDialog(
            initialTime = NimazTime.parse(state.reminderTime),
            onConfirm = {
                onEvent(KhatamEvent.UpdateReminderTime(it.toStorageString()))
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false },
            title = stringResource(R.string.notification_settings_reminder_time),
        )
    }
}

private fun presetLabelRes(preset: KhatamPacePreset): Int = when (preset) {
    KhatamPacePreset.JUZ_DAILY -> R.string.khatam_preset_juz_daily
    KhatamPacePreset.HALF_JUZ_DAILY -> R.string.khatam_preset_half_juz_daily
    KhatamPacePreset.QUARTER_JUZ_DAILY -> R.string.khatam_preset_quarter_juz_daily
    KhatamPacePreset.CUSTOM -> R.string.khatam_preset_custom
}

private const val DAY_MILLIS = 24L * 60 * 60 * 1000
private const val DEFAULT_REMINDER_TIME = "06:00"
