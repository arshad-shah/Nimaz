package com.arshadshah.nimaz.presentation.screens.fasting

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.core.common.formatWeekdayDayMonth
import com.arshadshah.nimaz.domain.model.ExemptionReason
import com.arshadshah.nimaz.presentation.components.atoms.NimazButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazButtonVariant
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardLevel
import com.arshadshah.nimaz.presentation.components.molecules.NimazBottomSheet
import com.arshadshah.nimaz.presentation.components.molecules.NimazChoiceCard
import com.arshadshah.nimaz.presentation.components.molecules.NimazChoiceList
import com.arshadshah.nimaz.presentation.components.molecules.NimazFieldVariant
import com.arshadshah.nimaz.presentation.components.molecules.NimazTextField
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import java.time.LocalDate

/**
 * Why a day was exempt.
 *
 * One of the two small sheets that replaced `FastManagementBottomSheet`. That sheet asked four
 * questions at once — status, fast type, reason, note — of which the status is now answered by
 * the day card's control and the type is inferred. What is left is the one question a tap on
 * "Exempt" cannot answer by itself.
 *
 * @param initialReason the reason already on the day, so reopening the sheet shows the current
 *   answer rather than a blank form.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FastExemptionSheet(
    isVisible: Boolean,
    date: LocalDate,
    initialReason: ExemptionReason?,
    onSave: (ExemptionReason) -> Unit,
    onDismiss: () -> Unit,
) {
    if (!isVisible) return

    var selected by remember(date, initialReason) { mutableStateOf(initialReason) }

    NimazBottomSheet(
        onDismissRequest = onDismiss,
        // Fully open, never half: seven cards are taller than half a phone, and a half-open sheet
        // leaves Cancel and Save below the screen's edge. A body taller still scrolls between the
        // header and the pinned buttons.
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        title = stringResource(R.string.fasting_why_exempt),
        subtitle = date.formatWeekdayDayMonth(),
        footer = {
            SheetActions(
                onCancel = onDismiss,
                onSave = {
                    // A reason is required to record an exemption, but making the user pick one
                    // to dismiss a sheet they opened by accident is worse than defaulting: OTHER
                    // is honest about what an unanswered "why" amounts to.
                    onSave(selected ?: ExemptionReason.OTHER)
                },
            )
        },
    ) {
        ExemptionReasonChoices(
            selected = selected,
            onSelect = { selected = it },
            modifier = Modifier.padding(bottom = 8.dp),
        )
    }
}

/**
 * The reasons as a pick-one list: one [NimazChoiceCard] per [ExemptionReason]. RAISED because
 * they sit on a sheet, which is itself `surface`. [selected] is null until the user answers, and
 * then no card is chosen.
 */
@Composable
private fun ExemptionReasonChoices(
    selected: ExemptionReason?,
    onSelect: (ExemptionReason) -> Unit,
    modifier: Modifier = Modifier,
) {
    NimazChoiceList(items = ExemptionReason.entries, modifier = modifier) { reason ->
        NimazChoiceCard(
            title = stringResource(reason.labelRes()),
            selected = selected == reason,
            onClick = { onSelect(reason) },
            level = NimazCardLevel.RAISED,
        )
    }
}

/**
 * A free-text note against a day.
 *
 * Separate from the exemption sheet rather than a field inside it: a note belongs to any day, not
 * only an exempt one, and the day card offers it independently of the status control.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FastNoteSheet(
    isVisible: Boolean,
    date: LocalDate,
    initialNote: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    if (!isVisible) return

    var note by remember(date, initialNote) { mutableStateOf(initialNote) }

    NimazBottomSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.fasting_note_title),
        subtitle = date.formatWeekdayDayMonth(),
        footer = {
            SheetActions(onCancel = onDismiss, onSave = { onSave(note) })
        },
    ) {
        NimazTextField(
            value = note,
            onValueChange = { note = it },
            label = stringResource(R.string.fasting_note_title),
            variant = NimazFieldVariant.NOTE,
            placeholder = stringResource(R.string.fasting_note_hint),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
        )
    }
}

/** Cancel / Save, shared so the two sheets cannot drift apart. */
@Composable
private fun SheetActions(
    onCancel: () -> Unit,
    onSave: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Equal weight, and Cancel is outlined rather than bare text: two buttons of visibly
        // different weight read as one button beside a link.
        //
        // OUTLINED and not TONAL — this theme's `primaryContainer` is a soft amber, so a tonal
        // Cancel came out looking like a warning sitting next to Save. Neutral is the whole job
        // of this button.
        NimazButton(
            text = stringResource(R.string.cancel),
            onClick = onCancel,
            variant = NimazButtonVariant.OUTLINED,
            modifier = Modifier.weight(1f),
        )
        NimazButton(
            text = stringResource(R.string.save),
            onClick = onSave,
            modifier = Modifier.weight(1f),
        )
    }
}

// ==================== PREVIEWS ====================

@Composable
private fun SheetActionsShowcase() {
    var selected by remember { mutableStateOf<ExemptionReason?>(ExemptionReason.TRAVEL) }
    // A `ModalBottomSheet` does not render in the preview pane, so the sheet's *contents* are
    // previewed here instead — otherwise the only way to see this design is to run the app.
    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.fasting_why_exempt))
        ExemptionReasonChoices(selected = selected, onSelect = { selected = it })
        Spacer(modifier = Modifier.height(8.dp))
        SheetActions(onCancel = {}, onSave = {})
    }
}

@Preview(showBackground = true, widthDp = 400, name = "Fast day sheets — Light")
@Composable
private fun FastDaySheetsLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) { SheetActionsShowcase() }
}

@Preview(
    showBackground = true, widthDp = 400, name = "Fast day sheets — Dark",
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
@Composable
private fun FastDaySheetsDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) { SheetActionsShowcase() }
}
