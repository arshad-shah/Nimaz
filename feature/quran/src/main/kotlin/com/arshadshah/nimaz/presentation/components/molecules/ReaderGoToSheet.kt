package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.Khatam
import com.arshadshah.nimaz.domain.model.QuranCoordinates
import com.arshadshah.nimaz.domain.model.QuranPosition
import com.arshadshah.nimaz.domain.model.Surah
import com.arshadshah.nimaz.domain.model.TranslationLanguage
import com.arshadshah.nimaz.presentation.components.atoms.ArabicText
import com.arshadshah.nimaz.presentation.components.atoms.ArabicTextSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazChip
import com.arshadshah.nimaz.presentation.components.atoms.NimazChipVariant
import com.arshadshah.nimaz.presentation.theme.asTranslationText
import com.arshadshah.nimaz.presentation.viewmodel.quran.ReaderGoToEvent
import com.arshadshah.nimaz.presentation.viewmodel.quran.ReaderGoToState

/** Test tags for the Go to sheet's boxes. */
internal object ReaderGoToTags {
    const val SURAH = "reader_go_to_surah"
    const val SUGGESTIONS = "reader_go_to_suggestions"
}

/** The most surahs the suggestion list offers at once; typing narrows it. */
private const val MAX_SUGGESTIONS = 30

/**
 * Jump to a place in the book: one sheet of linked boxes rather than a tab per coordinate.
 *
 * A reader arrives with whichever coordinate they were given — a surah and verse from a lesson,
 * a page from a printed Mushaf, a juz from a reading plan, a hizb from a recitation circle — so
 * every one has a box, and the boxes agree: changing any of them moves one target verse, and the
 * others are read back off it ([com.arshadshah.nimaz.presentation.viewmodel.quran.ReaderGoTo]).
 * The preview card shows that verse, so where Go will land is seen before it is pressed. "Where
 * I was" puts the boxes back on the reading position.
 *
 * The state lives in the reader's view model; this draws it and reports what was changed.
 *
 * @param surahs the surah list by number, for names.
 * @param onGo go to the target; the reader closes the sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderGoToSheet(
    state: ReaderGoToState,
    surahs: Map<Int, Surah>,
    translationLanguage: TranslationLanguage,
    onEvent: (ReaderGoToEvent) -> Unit,
    onGo: (QuranPosition) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val target = state.target
    val surahName = surahs[target.surah]?.nameEnglish
        ?: stringResource(R.string.surah_number_format, target.surah)
    NimazBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        title = stringResource(R.string.reader_go_to),
        icon = Icons.Default.MyLocation,
        onClose = onDismiss,
        footer = {
            NimazSheetFooterButtons(
                primaryText = stringResource(R.string.reader_go_to_target, target.surah, target.verse),
                onPrimary = { onGo(target) },
                secondaryText = stringResource(R.string.cancel),
                onSecondary = onDismiss,
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            NimazChip(
                text = stringResource(
                    R.string.reader_go_to_where_i_was,
                    state.readingPosition.surah,
                    state.readingPosition.verse,
                ),
                onClick = { onEvent(ReaderGoToEvent.BackToReadingPosition) },
                variant = NimazChipVariant.ASSIST,
                leadingIcon = Icons.Default.History,
            )

            SurahBox(state = state, shownName = surahName, onEvent = onEvent)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GoToNumberBox(
                    label = stringResource(R.string.reader_go_to_verse),
                    value = target.verse,
                    max = target.verseCount,
                    onValueChange = { onEvent(ReaderGoToEvent.VerseChanged(it)) },
                    modifier = Modifier.weight(1f),
                )
                GoToNumberBox(
                    label = stringResource(R.string.quran_home_tab_page),
                    // 0 while the edition's pages load; the box shows page 1 until they do.
                    value = target.page,
                    max = state.totalPages,
                    onValueChange = { onEvent(ReaderGoToEvent.PageChanged(it)) },
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GoToNumberBox(
                    label = stringResource(R.string.quran_home_tab_juz),
                    value = target.juz,
                    max = Khatam.TOTAL_JUZ,
                    onValueChange = { onEvent(ReaderGoToEvent.JuzChanged(it)) },
                    modifier = Modifier.weight(1f),
                )
                GoToNumberBox(
                    label = stringResource(R.string.reader_go_to_hizb),
                    value = target.hizb,
                    max = QuranCoordinates.TOTAL_HIZB,
                    onValueChange = { onEvent(ReaderGoToEvent.HizbChanged(it)) },
                    modifier = Modifier.weight(1f),
                )
            }

            Column {
                NimazSheetSectionLabel(text = stringResource(R.string.reader_go_to_landing))
                NimazSheetPreviewCard {
                    Text(
                        text = stringResource(
                            R.string.reader_go_to_place,
                            surahName,
                            target.surah,
                            target.verse,
                            target.page.coerceAtLeast(1),
                            target.juz,
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    state.previewArabic?.let { arabic ->
                        ArabicText(
                            text = arabic,
                            size = ArabicTextSize.MEDIUM,
                            textAlign = TextAlign.Start,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                        )
                    }
                    state.previewTranslation?.let { translation ->
                        Text(
                            text = translation,
                            style = MaterialTheme.typography.bodyMedium.asTranslationText(translationLanguage),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * The surah box: the target's surah at rest, a search by name or number once it is focused,
 * with the matches listed under it. Picking one goes to that surah's first verse.
 */
@Composable
private fun SurahBox(
    state: ReaderGoToState,
    shownName: String,
    onEvent: (ReaderGoToEvent) -> Unit,
) {
    val query = state.surahQuery
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        NimazTextField(
            value = query ?: "${state.target.surah} · $shownName",
            onValueChange = { onEvent(ReaderGoToEvent.SurahQueryChanged(it)) },
            label = stringResource(R.string.reader_go_to_surah),
            placeholder = stringResource(R.string.reader_go_to_surah_hint),
            leadingIcon = Icons.Default.Search,
            imeAction = ImeAction.Go,
            onImeAction = {
                state.suggestions.firstOrNull()?.let { onEvent(ReaderGoToEvent.SurahPicked(it.number)) }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag(ReaderGoToTags.SURAH)
                // Focusing the box starts a search: the resting "2 · Al-Baqara" is an answer, and
                // typing after it would search for both.
                .onFocusChanged { focus ->
                    if (focus.hasFocus && query == null) onEvent(ReaderGoToEvent.SurahQueryChanged(""))
                },
        )
        if (query != null) {
            if (state.suggestions.isEmpty()) {
                Text(
                    text = stringResource(R.string.reader_go_to_no_surah),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            } else {
                NimazMenuGroup(modifier = Modifier.testTag(ReaderGoToTags.SUGGESTIONS)) {
                    state.suggestions.take(MAX_SUGGESTIONS).forEachIndexed { index, surah ->
                        if (index > 0) NimazMenuDivider(inset = false)
                        NimazMenuItem(
                            title = "${surah.number} · ${surah.nameEnglish}",
                            subtitle = pluralStringResource(
                                R.plurals.quran_browse_verses, surah.ayahCount, surah.ayahCount,
                            ),
                            onClick = { onEvent(ReaderGoToEvent.SurahPicked(surah.number)) },
                            trailingIcon = null,
                            trailing = {
                                ArabicText(
                                    text = surah.nameArabic,
                                    size = ArabicTextSize.SMALL,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

/** One linked number box: its name and range above a compact stepper. */
@Composable
private fun GoToNumberBox(
    label: String,
    value: Int,
    max: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val bound = max.coerceAtLeast(1)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.reader_go_to_of, bound),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        NimazNumberStepper(
            value = value.coerceIn(1, bound),
            onValueChange = onValueChange,
            variant = NimazNumberStepperVariant.SPREAD,
            size = NimazNumberStepperSize.COMPACT,
            label = label,
            minValue = 1,
            maxValue = bound,
        )
    }
}
