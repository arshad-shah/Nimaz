package com.arshadshah.nimaz.presentation.viewmodel.help

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arshadshah.nimaz.core.monitoring.Telemetry
import com.arshadshah.nimaz.core.monitoring.catchAndReport
import com.arshadshah.nimaz.core.navigation.Route
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.HelpGuideDetail
import com.arshadshah.nimaz.domain.model.HelpTopicDetail
import com.arshadshah.nimaz.domain.repository.settings.AppSettings
import com.arshadshah.nimaz.domain.usecase.HelpUseCases
import com.arshadshah.nimaz.presentation.viewmodel.UiError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/**
 * One help document — a topic or a guide — loaded by the id its route carries, in the app
 * language, and retryable.
 *
 * The id comes from the destination's [SavedStateHandle], so the load starts with the ViewModel
 * rather than from a `LaunchedEffect` in the screen, and one ViewModel only ever holds one
 * document — which is what removed the job bookkeeping the shared `HelpViewModel` needed so that
 * an earlier topic's collector could not overwrite the one on screen.
 */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class HelpDocumentViewModel<T : Any>(
    id: String,
    kind: String,
    @StringRes failure: Int,
    appSettings: AppSettings,
    telemetry: Telemetry,
    load: (id: String, language: String) -> Flow<T?>,
) : ViewModel() {

    /** Bumped by [HelpDocumentEvent.Retry]: an unchanged language has nothing to re-emit. */
    private val retries = MutableStateFlow(0)

    val state: StateFlow<HelpDocumentUiState<T>> =
        combine(appSettings.helpLanguage(telemetry), retries) { lang, _ -> lang }
            .flatMapLatest { lang ->
                // Guarded inside flatMapLatest, so a failure ends this attempt only and a retry
                // or a language change can still recover.
                load(id, lang)
                    .map { HelpDocumentUiState(content = it, isLoading = false) }
                    .onStart { emit(HelpDocumentUiState()) }
                    .catchAndReport(telemetry, HELP_DOMAIN, "load_$kind") { throwable ->
                        emit(
                            HelpDocumentUiState(
                                isLoading = false,
                                error = UiError(message = failure, details = throwable.message),
                            )
                        )
                    }
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, HelpDocumentUiState())

    init {
        telemetry.featureUsed(HELP_DOMAIN, "open_$kind")
    }

    fun onEvent(event: HelpDocumentEvent) {
        when (event) {
            HelpDocumentEvent.Retry -> retries.update { it + 1 }
        }
    }
}

@HiltViewModel
class HelpTopicViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    useCases: HelpUseCases,
    appSettings: AppSettings,
    telemetry: Telemetry,
) : HelpDocumentViewModel<HelpTopicDetail>(
    id = savedStateHandle.require(Route.HelpTopicDetail::topicId.name),
    kind = "topic",
    failure = R.string.help_topic_load_failed,
    appSettings = appSettings,
    telemetry = telemetry,
    load = useCases.getTopicDetail::invoke,
)

@HiltViewModel
class HelpGuideViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    useCases: HelpUseCases,
    appSettings: AppSettings,
    telemetry: Telemetry,
) : HelpDocumentViewModel<HelpGuideDetail>(
    id = savedStateHandle.require(Route.HelpGuide::guideId.name),
    kind = "guide",
    failure = R.string.help_guide_load_failed,
    appSettings = appSettings,
    telemetry = telemetry,
    load = useCases.getGuide::invoke,
)

internal const val HELP_DOMAIN = "help"

/**
 * The app language, for picking which translation of the help content to load. A failing
 * preference store is reported and falls back to English rather than leaving Help empty.
 */
internal fun AppSettings.helpLanguage(telemetry: Telemetry): Flow<String> = appLanguage
    .catchAndReport(telemetry, HELP_DOMAIN, "observe_language") { emit("en") }
    .distinctUntilChanged()

/** A route argument, read by its property name so a renamed field fails here and loudly. */
private fun SavedStateHandle.require(key: String): String =
    checkNotNull(get<String>(key)) { "Missing route argument '$key'" }
