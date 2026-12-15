package com.arshadshah.nimaz.presentation.screens.quran

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.arshadshah.nimaz.domain.model.QuranStructure
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.presentation.components.molecules.SurahInfoSheet
import com.arshadshah.nimaz.presentation.viewmodel.quran.SurahInfoEvent
import com.arshadshah.nimaz.presentation.viewmodel.quran.SurahInfoViewModel
import com.arshadshah.nimaz.presentation.viewmodel.quran.SurahThematicEvent
import com.arshadshah.nimaz.presentation.viewmodel.quran.SurahThematicViewModel

/**
 * The state behind [SurahInfoSheet], in one place so every surface that raises it agrees.
 *
 * The sheet itself is a stateless molecule, which is what lets it be tested without Hilt. This
 * is the seam that feeds it: two ViewModels — [SurahInfoViewModel] for the surah, its span, the
 * structure tiles and playback (split out of the Quran home-and-reader ViewModel, #722), and the
 * thematic one for the summary and the three counts — so nothing about the sheet's content is a
 * second implementation of what the retired `SurahInfoScreen` did.
 *
 * Renders nothing until the surah is known. The alternative is a sheet that slides up empty and
 * fills in, which for a control raised by a tap on the row you are already looking at reads as
 * a fault.
 */
@Composable
fun SurahInfoSheetHost(
    surahNumber: Int,
    onDismiss: () -> Unit,
    onReadSurah: () -> Unit,
    onOpenBackground: (Int) -> Unit = {},
    onOpenPassages: (Int) -> Unit = {},
    onOpenSubjects: (Int) -> Unit = {},
    viewModel: SurahInfoViewModel = hiltViewModel(),
    thematicViewModel: SurahThematicViewModel = hiltViewModel(),
) {
    val infoState by viewModel.state.collectAsStateWithLifecycle()
    val thematic by thematicViewModel.thematic.collectAsStateWithLifecycle()

    LaunchedEffect(surahNumber) {
        viewModel.onEvent(SurahInfoEvent.LoadSurahInfo(surahNumber))
        thematicViewModel.onEvent(SurahThematicEvent.Load(surahNumber))
    }

    val surah = infoState.surahs.find { it.number == surahNumber } ?: return
    // The whole span, from the active edition: pages first to last and every juz the surah
    // runs through — the same figures Browse shows.
    val span = remember(infoState.surahs, infoState.pagination) {
        QuranStructure.surahSpans(infoState.surahs, infoState.pagination)
    }[surahNumber]

    SurahInfoSheet(
        surah = surah,
        summary = thematic.overview?.summary,
        sectionCount = thematic.overview?.sections?.size ?: 0,
        passageCount = thematic.passages.size,
        subjectCount = thematic.subjectCount,
        pages = span?.pages ?: surah.startPage..surah.startPage,
        juz = span?.juz ?: infoState.pagination.juzForPage(surah.startPage).let { it..it },
        rukuCount = infoState.rukuCounts[surahNumber],
        hasSajdah = surahNumber in infoState.sajdahSurahs,
        onDismiss = onDismiss,
        onReadSurah = onReadSurah,
        // Acting closes the sheet, the same as "Read surah" beside it. It used to fire the event
        // and leave the sheet standing over the very player it had just summoned, so the one
        // visible consequence of the tap was hidden by the thing that was tapped.
        onListen = {
            viewModel.onEvent(SurahInfoEvent.PlaySurahFromInfo(surahNumber))
            onDismiss()
        },
        onOpenBackground = { onOpenBackground(surahNumber) },
        onOpenPassages = { onOpenPassages(surahNumber) },
        onOpenSubjects = { onOpenSubjects(surahNumber) },
    )
}
