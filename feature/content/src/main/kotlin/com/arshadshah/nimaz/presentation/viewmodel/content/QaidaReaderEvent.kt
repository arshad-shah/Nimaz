@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.arshadshah.nimaz.presentation.viewmodel.content

import com.arshadshah.nimaz.domain.model.QaidaCell
import com.arshadshah.nimaz.domain.model.QaidaLetter

sealed interface QaidaReaderEvent {
    data class SelectLesson(val lessonId: Int) : QaidaReaderEvent
    data class CellTapped(val cell: QaidaCell) : QaidaReaderEvent
    data class PlayLine(val lineId: Int) : QaidaReaderEvent
    data class PlayLetter(val letter: QaidaLetter) : QaidaReaderEvent
    data class PractisedCell(val cell: QaidaCell) : QaidaReaderEvent
    data class SetTransliteration(val enabled: Boolean) : QaidaReaderEvent
    data class SetSlow(val enabled: Boolean) : QaidaReaderEvent
    data object RetryAudio : QaidaReaderEvent
    data object StopAudio : QaidaReaderEvent
    data object ClearAudio : QaidaReaderEvent
    data object ResetJourney : QaidaReaderEvent
    data object DismissCelebration : QaidaReaderEvent

    /** Remember [cell] as where this lesson resumes (the reader opened it). */
    data class SavePosition(val cell: QaidaCell) : QaidaReaderEvent

    /** Re-measure the downloaded lesson audio, for the settings sheet's "cache size" row. */
    data object RefreshCacheSize : QaidaReaderEvent
}
