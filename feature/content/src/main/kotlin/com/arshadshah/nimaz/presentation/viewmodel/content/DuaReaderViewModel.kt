package com.arshadshah.nimaz.presentation.viewmodel.content

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import com.arshadshah.nimaz.core.monitoring.AppAnalytics
import com.arshadshah.nimaz.core.monitoring.Telemetry
import com.arshadshah.nimaz.core.monitoring.launchSafely
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.Dua
import com.arshadshah.nimaz.domain.model.TasbihCategory
import com.arshadshah.nimaz.domain.model.TasbihPreset
import com.arshadshah.nimaz.domain.repository.settings.DuaDisplaySettings
import com.arshadshah.nimaz.domain.usecase.DuaUseCases
import com.arshadshah.nimaz.domain.usecase.TasbihUseCases
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorKind
import com.arshadshah.nimaz.presentation.viewmodel.UiError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import java.time.Clock
import javax.inject.Inject

/**
 * The dua reader — `Route.DuaReader`, and the tablet detail pane of `Route.DuaHome`, which is
 * why the dua is asked for by an idempotent event rather than read from `SavedStateHandle`
 * (see [DuaListViewModel]).
 */
@HiltViewModel
class DuaReaderViewModel @Inject constructor(
    private val duaUseCases: DuaUseCases,
    private val tasbihUseCases: TasbihUseCases,
    private val duaSettings: DuaDisplaySettings,
    private val telemetry: Telemetry,
    /** The wall clock (`TimeModule` binds `SystemZoneClock`, which follows time-zone changes), so a test can fix "now". */
    private val clock: Clock,
) : ViewModel() {

    private val _state = MutableStateFlow(DuaReaderUiState())
    val state: StateFlow<DuaReaderUiState> = _state.asStateFlow()

    private var loadedDuaId: String? = null
    private var loadJob: Job? = null

    init {
        observeDuaSettings()
        observeFavourites()
    }

    fun onEvent(event: DuaReaderEvent) {
        when (event) {
            is DuaReaderEvent.LoadDua -> loadDua(event.duaId)

            is DuaReaderEvent.ToggleFavorite -> {
                telemetry.featureUsed(DOMAIN, "toggle_favorite")
                launchSafely(telemetry, DOMAIN, "toggle_favorite") {
                    duaUseCases.toggleFavorite(event.dua.id, event.dua.categoryId)
                }
            }

            is DuaReaderEvent.AddToTasbih -> {
                telemetry.featureUsed(DOMAIN, "add_to_tasbih")
                launchSafely(telemetry, DOMAIN, "add_to_tasbih") {
                    tasbihUseCases.insertPreset(event.dua.toTasbihPreset(clock.millis()))
                }
            }
        }
    }

    /** Opens [duaId] among the rest of its category, so the pager has somewhere to go. */
    private fun loadDua(duaId: String) {
        if (duaId == loadedDuaId && _state.value.error == null) return
        telemetry.featureUsed(DOMAIN, "open_reader")
        loadedDuaId = duaId
        _state.update { it.copy(isLoading = true, error = null) }
        loadJob?.cancel()
        loadJob = launchSafely(
            telemetry,
            DOMAIN,
            "load_dua",
            onFailure = { fail(R.string.error_generic, NimazErrorKind.GENERIC) }
        ) {
            val dua = duaUseCases.getDuaById(duaId)
            if (dua == null) {
                // Clears the pages too: keeping the previous dua's meant a reader asked for one
                // that does not exist kept paging through the one before it.
                fail(R.string.dua_reader_not_found, NimazErrorKind.NOT_FOUND)
                return@launchSafely
            }
            duaUseCases.getDuasByCategory(dua.categoryId).collect { categoryDuas ->
                val list = categoryDuas.ifEmpty { listOf(dua) }
                val index = list.indexOfFirst { it.id == duaId }.coerceAtLeast(0)
                _state.update { it.copy(duas = list, initialIndex = index, isLoading = false) }
            }
        }
    }

    private fun fail(@StringRes message: Int, kind: NimazErrorKind) {
        _state.update {
            it.copy(
                duas = emptyList(),
                initialIndex = 0,
                isLoading = false,
                error = UiError(message = message, kind = kind),
            )
        }
    }

    /** Mirrors the persisted dua reading preferences, as the Quran reader does its own. */
    private fun observeDuaSettings() {
        launchSafely(telemetry, DOMAIN, "observe_settings") {
            combine(
                combine(
                    duaSettings.duaArabicFont,
                    duaSettings.duaArabicFontSize,
                    duaSettings.duaTranslationFontSize,
                    ::Triple,
                ),
                combine(
                    duaSettings.duaShowArabic,
                    duaSettings.duaShowTransliteration,
                    duaSettings.duaShowTranslation,
                    ::Triple,
                ),
                ::Pair,
            ).collect { (display, toggles) ->
                _state.update {
                    it.copy(
                        arabicFontId = display.first,
                        arabicFontSize = display.second,
                        fontSize = display.third,
                        showArabic = toggles.first,
                        showTransliteration = toggles.second,
                        showTranslation = toggles.third,
                    )
                }
            }
        }
    }

    private fun observeFavourites() {
        launchSafely(telemetry, DOMAIN, "load_favorites") {
            duaUseCases.getFavoriteDuas().collect { favourites ->
                _state.update { state -> state.copy(favouriteIds = favourites.mapTo(HashSet()) { it.duaId }) }
            }
        }
    }

    private companion object {
        const val DOMAIN = AppAnalytics.Feature.DUA
    }
}

/**
 * A dua as a custom tasbih preset.
 *
 * `targetCount` falls back to 33 — the conventional tasbih count — when the dua carries no repeat
 * count, and the name falls back to the Arabic title when the English one is blank, so a preset is
 * never created nameless. The 40-character truncation keeps it readable in the tasbih list.
 * `now` is a parameter so the mapping is testable.
 */
internal fun Dua.toTasbihPreset(now: Long): TasbihPreset {
    val presetName = titleEnglish.trim().let {
        if (it.length > 40) it.take(40).trimEnd() + "…" else it
    }
    return TasbihPreset(
        id = 0,
        name = presetName.ifBlank { titleArabic.trim() },
        arabicText = textArabic.ifBlank { null },
        transliteration = textTransliteration?.ifBlank { null },
        translation = textEnglish.ifBlank { null },
        targetCount = repeatCount?.takeIf { it > 0 } ?: 33,
        category = TasbihCategory.CUSTOM,
        reference = reference?.ifBlank { null },
        isDefault = false,
        displayOrder = 0,
        createdAt = now,
        updatedAt = now,
    )
}
