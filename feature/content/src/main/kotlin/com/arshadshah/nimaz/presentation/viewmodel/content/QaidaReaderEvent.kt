package com.arshadshah.nimaz.presentation.viewmodel.content

import com.arshadshah.nimaz.domain.model.QaidaCell
import com.arshadshah.nimaz.domain.model.QaidaLetter

sealed interface QaidaReaderEvent {
    data class SelectLesson(val lessonId: Int) : QaidaReaderEvent
    data class CellTapped(val cell: QaidaCell) : QaidaReaderEvent
    data class PlayLine(val lineId: Int) : QaidaReaderEvent
    data class PlayLetter(val letter: QaidaLetter) : QaidaReaderEvent
    data class PractisedCell(val cell: QaidaCell) : QaidaReaderEvent

    /** The cell sheet moved to [cell] (null: closed). Stops the audio and keeps the place. */
    data class OpenCell(val cell: QaidaCell?) : QaidaReaderEvent

    /** The settings sheet opened: measure the recordings cache it reports. */
    data object MeasureCache : QaidaReaderEvent
    data class SetTransliteration(val enabled: Boolean) : QaidaReaderEvent
    data class SetSlow(val enabled: Boolean) : QaidaReaderEvent
    data object RetryAudio : QaidaReaderEvent
    data object StopAudio : QaidaReaderEvent
    data object ClearAudio : QaidaReaderEvent
    data object ResetJourney : QaidaReaderEvent
    data object DismissCelebration : QaidaReaderEvent
}
