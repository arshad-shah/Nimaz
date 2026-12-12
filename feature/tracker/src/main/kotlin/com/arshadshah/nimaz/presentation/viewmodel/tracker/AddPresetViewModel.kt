package com.arshadshah.nimaz.presentation.viewmodel.tracker

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.arshadshah.nimaz.core.monitoring.AppAnalytics
import com.arshadshah.nimaz.core.monitoring.Telemetry
import com.arshadshah.nimaz.core.monitoring.launchSafely
import com.arshadshah.nimaz.domain.model.TasbihCategory
import com.arshadshah.nimaz.domain.model.TasbihPreset
import com.arshadshah.nimaz.domain.time.SystemZoneClock
import com.arshadshah.nimaz.domain.usecase.TasbihUseCases
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.Clock
import javax.inject.Inject

/** What the custom-dhikr form shows. Only the typed fields are saved across process death. */
data class AddPresetUiState(
    /** The custom preset being edited, or null when creating (or still loading it). */
    val editing: TasbihPreset? = null,
    val name: String = "",
    val arabicText: String = "",
    val transliteration: String = "",
    val translation: String = "",
    val targetCount: Int = DEFAULT_TARGET,
    val category: TasbihCategory = TasbihCategory.CUSTOM,
    val nameError: Boolean = false,
    val isSaving: Boolean = false,
    /** The write has committed; the screen navigates back, then consumes it. */
    val saveComplete: Boolean = false,
) {
    val isEdit: Boolean get() = editing != null

    companion object {
        const val DEFAULT_TARGET = 33
    }
}

sealed interface AddPresetEvent {
    /** Fired by the screen on every composition; only the first for this entry does anything. */
    data class Open(val presetId: Long?) : AddPresetEvent
    data class UpdateName(val name: String) : AddPresetEvent
    data class UpdateArabicText(val text: String) : AddPresetEvent
    data class UpdateTransliteration(val text: String) : AddPresetEvent
    data class UpdateTranslation(val text: String) : AddPresetEvent
    data class UpdateTargetCount(val count: Int) : AddPresetEvent
    data class SelectCategory(val category: TasbihCategory) : AddPresetEvent
    data object Save : AddPresetEvent
    data object ConsumeSaveComplete : AddPresetEvent
}

/**
 * The custom-dhikr form's own ViewModel (#705).
 *
 * The form used to keep its six fields in plain `remember` — so a rotation blanked them, and in
 * edit mode re-seeded them from the stored preset over the user's edits — and borrowed the whole
 * counter's `TasbihViewModel` (presets, history, stats, the active session, six settings
 * collectors) only to dispatch two events. Worse, Save dispatched the insert and popped the
 * entry in the same breath, clearing the very `viewModelScope` the write was running in.
 *
 * Here the fields live in a [SavedStateHandle], the preset is seeded once per entry, and the
 * screen leaves only on [AddPresetUiState.saveComplete], after the write has committed — the
 * same contract `KhatamFormScreen` follows.
 */
@HiltViewModel
class AddPresetViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val tasbihUseCases: TasbihUseCases,
    private val telemetry: Telemetry,
    /** The wall clock `TimeModule` binds; defaulted so a test can construct this without it. */
    private val clock: Clock = SystemZoneClock,
) : ViewModel() {

    private val _uiState = MutableStateFlow(savedState.restoreFields())
    val uiState: StateFlow<AddPresetUiState> = _uiState.asStateFlow()

    /** The screen's `LaunchedEffect` re-fires on every new composition; this VM outlives it. */
    private var opened = false

    fun onEvent(event: AddPresetEvent) {
        when (event) {
            is AddPresetEvent.Open -> open(event.presetId)
            is AddPresetEvent.UpdateName -> edit { it.copy(name = event.name, nameError = false) }
            is AddPresetEvent.UpdateArabicText -> edit { it.copy(arabicText = event.text) }
            is AddPresetEvent.UpdateTransliteration -> edit { it.copy(transliteration = event.text) }
            is AddPresetEvent.UpdateTranslation -> edit { it.copy(translation = event.text) }
            // A target of zero makes the counter's progress arithmetic divide by it.
            is AddPresetEvent.UpdateTargetCount -> edit { it.copy(targetCount = event.count.coerceAtLeast(1)) }
            is AddPresetEvent.SelectCategory -> edit { it.copy(category = event.category) }
            AddPresetEvent.Save -> save()
            AddPresetEvent.ConsumeSaveComplete -> _uiState.update { it.copy(saveComplete = false) }
        }
    }

    private fun open(presetId: Long?) {
        if (opened) return
        opened = true
        // Fields already in the handle for this same entry are the user's, restored after
        // process death: the stored record must not overwrite them.
        val restored = savedState.get<Long>(KEY_FORM_FOR) == presetId.asKey()
        savedState[KEY_FORM_FOR] = presetId.asKey()
        if (presetId == null) return
        launchSafely(telemetry, DOMAIN, "open_preset") {
            // Only a custom preset is editable; an unknown or built-in id is the create form.
            val preset = tasbihUseCases.getPresetById(presetId)?.takeUnless { it.isDefault }
                ?: return@launchSafely
            _uiState.update { form ->
                val seeded = form.copy(editing = preset)
                if (restored) seeded else seeded.seededFrom(preset)
            }
            saveFields()
        }
    }

    private fun save() {
        val form = _uiState.value
        if (form.isSaving) return
        if (form.name.isBlank()) {
            _uiState.update { it.copy(nameError = true) }
            return
        }
        val editing = form.editing
        val now = clock.millis()
        val preset = TasbihPreset(
            id = editing?.id ?: 0,
            name = form.name.trim(),
            arabicText = form.arabicText.ifBlank { null },
            transliteration = form.transliteration.ifBlank { null },
            translation = form.translation.ifBlank { null },
            targetCount = form.targetCount,
            category = form.category,
            // Not editable here, so carried through: losing them on every save would quietly
            // strip the reference off a dhikr the user had cited.
            reference = editing?.reference,
            isDefault = false,
            displayOrder = editing?.displayOrder ?: 0,
            createdAt = editing?.createdAt ?: now,
            updatedAt = now,
        )
        _uiState.update { it.copy(isSaving = true) }
        telemetry.featureUsed(DOMAIN, if (editing != null) "preset_updated" else "preset_created")
        launchSafely(
            telemetry, DOMAIN, if (editing != null) "update_custom_preset" else "create_custom_preset",
            // Stay on the form with the user's text intact, so they can try again.
            onFailure = { _uiState.update { it.copy(isSaving = false) } },
        ) {
            if (editing != null) tasbihUseCases.updatePreset(preset) else tasbihUseCases.insertPreset(preset)
            _uiState.update { it.copy(isSaving = false, saveComplete = true) }
        }
    }

    private inline fun edit(change: (AddPresetUiState) -> AddPresetUiState) {
        _uiState.update(change)
        saveFields()
    }

    /**
     * Mirror the typed fields into the handle, field by field as `ZakatViewModel` does: a
     * `TasbihPreset` in a `Bundle` would mean making a domain model `Parcelable`.
     */
    private fun saveFields() {
        val form = _uiState.value
        savedState[KEY_NAME] = form.name
        savedState[KEY_ARABIC] = form.arabicText
        savedState[KEY_TRANSLITERATION] = form.transliteration
        savedState[KEY_TRANSLATION] = form.translation
        savedState[KEY_TARGET] = form.targetCount
        savedState[KEY_CATEGORY] = form.category.name
    }

    private companion object {
        const val DOMAIN = AppAnalytics.Feature.TASBIH

        /** Which entry the saved fields belong to; [CREATE] for the create form. */
        const val KEY_FORM_FOR = "add_preset_form_for"
        const val KEY_NAME = "add_preset_name"
        const val KEY_ARABIC = "add_preset_arabic"
        const val KEY_TRANSLITERATION = "add_preset_transliteration"
        const val KEY_TRANSLATION = "add_preset_translation"
        const val KEY_TARGET = "add_preset_target"
        const val KEY_CATEGORY = "add_preset_category"
        const val CREATE = -1L

        fun Long?.asKey(): Long = this ?: CREATE

        fun SavedStateHandle.restoreFields() = AddPresetUiState(
            name = get<String>(KEY_NAME).orEmpty(),
            arabicText = get<String>(KEY_ARABIC).orEmpty(),
            transliteration = get<String>(KEY_TRANSLITERATION).orEmpty(),
            translation = get<String>(KEY_TRANSLATION).orEmpty(),
            targetCount = get<Int>(KEY_TARGET) ?: AddPresetUiState.DEFAULT_TARGET,
            category = get<String>(KEY_CATEGORY)
                ?.let { name -> TasbihCategory.entries.firstOrNull { it.name == name } }
                ?: TasbihCategory.CUSTOM,
        )

        /**
         * Fill the form from the stored preset, keeping anything typed while the read was in
         * flight: a field still at its blank default takes the stored value, one the user has
         * changed stays theirs.
         */
        fun AddPresetUiState.seededFrom(preset: TasbihPreset): AddPresetUiState {
            val blank = AddPresetUiState()
            return copy(
                name = name.ifEmpty { preset.name },
                arabicText = arabicText.ifEmpty { preset.arabicText.orEmpty() },
                transliteration = transliteration.ifEmpty { preset.transliteration.orEmpty() },
                translation = translation.ifEmpty { preset.translation.orEmpty() },
                targetCount = if (targetCount == blank.targetCount) preset.targetCount else targetCount,
                // A dhikr saved with no category is the user's own.
                category = if (category == blank.category) preset.category ?: TasbihCategory.CUSTOM else category,
            )
        }
    }
}
