package com.arshadshah.nimaz.presentation.viewmodel.tracker

import com.arshadshah.nimaz.domain.model.TasbihPreset

sealed interface TasbihEvent {
    data class SelectPreset(val preset: TasbihPreset) : TasbihEvent

    /**
     * Start counting a preset known only by id — `Route.TasbihCounter(presetId)`, reached from an
     * announcement (`tasbih/counter/{presetId}`). An id with no preset leaves the counter as it is.
     * Applied once per id per entry: re-sending it on Back or rotation is ignored (#719).
     */
    data class OpenPreset(val presetId: Long) : TasbihEvent
    data class SetTargetCount(val count: Int) : TasbihEvent
    // Creating and editing a custom preset is AddPresetViewModel's (#705), which waits for the
    // write to commit before the form leaves.
    data class DeleteCustomPreset(val presetId: Long) : TasbihEvent
    data class ToggleVibration(val enabled: Boolean) : TasbihEvent
    data class ToggleSound(val enabled: Boolean) : TasbihEvent
    data class SetCounterStyle(val style: TasbihCounterStyle) : TasbihEvent
    data class SetBeadDesign(val key: String) : TasbihEvent
    data class ToggleFavorite(val presetId: Long) : TasbihEvent
    data class SetLeftHanded(val enabled: Boolean) : TasbihEvent
    data object ClearPreset : TasbihEvent
    data object Increment : TasbihEvent
    data object Reset : TasbihEvent

    /** Put back the count the last [Reset] cleared, if nothing has been counted since. */
    data object UndoReset : TasbihEvent

    /** The counter's write error has been shown; clear it so it is not shown again. */
    data object DismissWriteError : TasbihEvent
    data object LoadPresets : TasbihEvent
    data object LoadHistory : TasbihEvent
    data object LoadStats : TasbihEvent
}
