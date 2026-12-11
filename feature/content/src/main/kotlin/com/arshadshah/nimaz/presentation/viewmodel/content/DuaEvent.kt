package com.arshadshah.nimaz.presentation.viewmodel.content

import com.arshadshah.nimaz.domain.model.Dua
import com.arshadshah.nimaz.domain.model.DuaOccasion

/** The dua collection — `Route.DuaHome`. */
sealed interface DuaCollectionEvent {
    data object ToggleCategoriesSort : DuaCollectionEvent
    data object Retry : DuaCollectionEvent
}

/** One list of duas: a category (`Route.DuaCategory`) or an occasion (`Route.DuaOccasion`). */
sealed interface DuaListEvent {
    data class LoadCategory(val categoryId: String) : DuaListEvent
    data class LoadOccasion(val occasion: DuaOccasion) : DuaListEvent
}

/** The dua reader — `Route.DuaReader`. */
sealed interface DuaReaderEvent {
    data class LoadDua(val duaId: String) : DuaReaderEvent
    data class ToggleFavorite(val dua: Dua) : DuaReaderEvent

    /**
     * "Add to tasbih" — saves the dua as a custom tasbih preset through this feature's own
     * `TasbihUseCases`, not `TasbihViewModel`, which is `:feature:tracker`'s.
     */
    data class AddToTasbih(val dua: Dua) : DuaReaderEvent
}
