package com.arshadshah.nimaz.presentation.viewmodel.quran

import androidx.lifecycle.ViewModel
import com.arshadshah.nimaz.core.monitoring.AppAnalytics
import com.arshadshah.nimaz.core.monitoring.Telemetry
import com.arshadshah.nimaz.core.monitoring.launchSafely
import com.arshadshah.nimaz.domain.repository.AyahAudioItem
import com.arshadshah.nimaz.domain.repository.QuranPlayback
import com.arshadshah.nimaz.domain.repository.settings.QuranPreferences
import com.arshadshah.nimaz.domain.usecase.QuranUseCases
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/**
 * The surah info sheet: the surah and its span in the active edition, its info row, the rukūʿ
 * and prostration tiles, and "Listen".
 *
 * Split out of `QuranViewModel` (#722). The sheet is raised over Browse, and used to resolve
 * the whole home-and-reader ViewModel to read four fields off its home state; it now starts two
 * collectors — the surah list and the edition's pagination — and loads the rest on demand.
 */
@HiltViewModel
class SurahInfoViewModel @Inject constructor(
    private val quranUseCases: QuranUseCases,
    // The `:core:domain` port, not `QuranAudioManager` — see `QuranPlayback`.
    private val audioManager: QuranPlayback,
    private val quranSettings: QuranPreferences,
    private val telemetry: Telemetry,
) : ViewModel() {

    private val _state = MutableStateFlow(SurahInfoUiState())
    val state: StateFlow<SurahInfoUiState> = _state.asStateFlow()

    init {
        loadSurahs()
        observeMushafPagination()
    }

    fun onEvent(event: SurahInfoEvent) {
        when (event) {
            is SurahInfoEvent.PlaySurahFromInfo -> {
                telemetry.featureUsed(AppAnalytics.Feature.QURAN, "play_surah_audio")
                playSurahFromInfo(event.surahNumber)
            }

            is SurahInfoEvent.LoadSurahInfo -> {
                telemetry.featureUsed(AppAnalytics.Feature.QURAN, "open_surah_info")
                loadSurahInfo(event.surahNumber)
            }
        }
    }

    private fun loadSurahs() {
        launchSafely(telemetry, AppAnalytics.Feature.QURAN, "load_surahs") {
            quranUseCases.getSurahList()
                .collect { surahs -> _state.update { it.copy(surahs = surahs) } }
        }
    }

    /** The span the sheet prints is the active edition's (#325). See [mushafPaginationUpdates]. */
    private fun observeMushafPagination() {
        launchSafely(telemetry, AppAnalytics.Feature.QURAN, "observe_mushaf_pagination") {
            mushafPaginationUpdates(quranSettings, quranUseCases).collect { (_, pagination) ->
                _state.update { it.copy(pagination = pagination) }
            }
        }
    }

    /**
     * The surah-info read in flight, cancelled and replaced (§4.1), and the surah it is for.
     *
     * The load was a bare launch: open surah 2's info, back out, open surah 3's, and whichever
     * read finished last won — so surah 3's sheet could show surah 2's description. Cancelling
     * stops a superseded read at its next suspension point; the captured number covers the
     * window after the last one, where cancellation can no longer reach.
     */
    private var surahInfoJob: Job? = null
    private var requestedSurahInfo: Int? = null

    private fun loadSurahInfo(surahNumber: Int) {
        surahInfoJob?.cancel()
        if (requestedSurahInfo != surahNumber) _state.update { it.copy(surahInfo = null) }
        requestedSurahInfo = surahNumber
        surahInfoJob = launchSafely(telemetry, AppAnalytics.Feature.QURAN, "load_surah_info") {
            val info = quranUseCases.getSurahInfo(surahNumber)
            if (requestedSurahInfo == surahNumber) _state.update { it.copy(surahInfo = info) }
        }
        loadSurahStructure()
    }

    private var surahStructureJob: Job? = null

    /**
     * The rukūʿ counts and the surahs with a verse of prostration — surah info's tiles and
     * Sajdah chip. Once per ViewModel, on the first surah info opened: two small queries that
     * nothing else on the Quran tab needs.
     */
    private fun loadSurahStructure() {
        if (surahStructureJob != null) return
        surahStructureJob = launchSafely(
            telemetry,
            AppAnalytics.Feature.QURAN,
            "load_surah_structure"
        ) {
            val rukus = quranUseCases.getSurahRukuCounts().firstOrNull().orEmpty()
            val sajdahs = quranUseCases.getSajdaAyahs().firstOrNull().orEmpty()
                .map { it.surahNumber }
                .toSet()
            _state.update { it.copy(rukuCounts = rukus, sajdahSurahs = sajdahs) }
        }
    }

    private fun playSurahFromInfo(surahNumber: Int) {
        launchSafely(telemetry, AppAnalytics.Feature.QURAN, "play_surah_from_info") {
            // The translation is read from where it is persisted; see
            // `QuranReaderViewModel.translatorId`.
            quranUseCases.getSurahWithAyahs(surahNumber, quranSettings.quranTranslatorId.first())
                .first()?.let { surahWithAyahs ->
                    val audioItems = surahWithAyahs.ayahs.map { ayah ->
                        AyahAudioItem(
                            ayahGlobalId = ayah.id,
                            surahNumber = ayah.surahNumber,
                            ayahNumber = ayah.ayahNumber,
                            textLength = ayah.textArabic.length,
                        )
                    }
                    // SurahInfoScreen always plays full surah continuously
                    audioManager.setContinuousPlayback(true)
                    audioManager.playSurah(
                        surahNumber,
                        surahWithAyahs.surah.nameEnglish,
                        audioItems
                    )
                }
        }
    }
}
