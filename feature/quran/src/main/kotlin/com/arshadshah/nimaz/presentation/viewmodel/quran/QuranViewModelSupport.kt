package com.arshadshah.nimaz.presentation.viewmodel.quran

import com.arshadshah.nimaz.core.monitoring.AppAnalytics
import com.arshadshah.nimaz.core.monitoring.Telemetry
import com.arshadshah.nimaz.domain.model.Khatam
import com.arshadshah.nimaz.domain.model.KhatamDetailSnapshot
import com.arshadshah.nimaz.domain.model.KhatamStatus
import com.arshadshah.nimaz.domain.model.MushafPagination
import com.arshadshah.nimaz.domain.model.MushafScript
import com.arshadshah.nimaz.domain.repository.QuranPlayback
import com.arshadshah.nimaz.domain.repository.settings.QuranPreferences
import com.arshadshah.nimaz.domain.usecase.KhatamUseCases
import com.arshadshah.nimaz.domain.usecase.QuranUseCases
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transform

/*
 * What the Quran ViewModels share, as flows and small helpers each one runs for itself (#722).
 *
 * `QuranViewModel` used to be one class resolved by four destinations, so every one of them paid
 * for every other's collectors. It is now `QuranHomeViewModel`, `QuranReaderViewModel`,
 * `SurahInfoViewModel` and `QuranRecitationViewModel`, and none of them reaches into another:
 * where two need the same thing — the page↔ayah mapping, the recitation controls, finishing a
 * khatam — it lives here and each observes or calls it independently.
 */

/**
 * The active edition's page↔ayah mapping, kept in step with the Mushaf layout setting (#325).
 *
 * Switching editions repaginates the whole Quran, so this re-derives the mapping rather than
 * leaving the Page tab and khatam page progress on the Madani 604. The fallback is emitted first
 * so the default edition renders immediately while the real ranges load (for the 16-line edition
 * that load also triggers its one-time seeding). `transform`, not `transformLatest`: each
 * edition's ranges are published in full, in order, exactly as the single collector this was
 * lifted out of did.
 */
internal fun mushafPaginationUpdates(
    quranSettings: QuranPreferences,
    quranUseCases: QuranUseCases,
): Flow<Pair<MushafScript, MushafPagination>> =
    quranSettings.quranMushafScript
        .map { MushafScript.fromName(it) }
        .distinctUntilChanged()
        .transform { script ->
            emit(script to MushafPagination.fallback(script))
            emit(script to quranUseCases.getMushafPagination(script))
        }

/**
 * Finishes the active khatam once every verse in it is read.
 *
 * `activeKhatamStream` re-emits on any change to the khatam or its read ayahs, and the
 * completion check runs on every one — so without [completedKhatamIds], an emission arriving
 * before the completed flag comes back round called `completeKhatam` again, and again. The id
 * set is per-ViewModel and only grows, which is all that is needed: finishing is a one-way
 * transition and a fresh instance re-reads the flag.
 *
 * Both the Quran home and the reader run one: before #722 the single ViewModel ran this check on
 * whichever destination held it, so a khatam finished elsewhere was closed the next time the
 * Quran tab *or* a reader observed it. Keeping it on both keeps that.
 */
internal class KhatamAutoCompleter(private val khatamUseCases: KhatamUseCases) {
    private val completedKhatamIds = mutableSetOf<Long>()

    suspend fun onSnapshot(snapshot: KhatamDetailSnapshot?) {
        val khatam = snapshot?.khatam ?: return
        if (khatam.status != KhatamStatus.COMPLETED &&
            khatam.id !in completedKhatamIds &&
            snapshot.readAyahIds.size >= Khatam.TOTAL_QURAN_AYAHS
        ) {
            completedKhatamIds += khatam.id
            khatamUseCases.completeKhatam(khatam.id)
        }
    }
}

/**
 * Hands a recitation control to the player, counting the ones that were always counted.
 *
 * Shared by the reader and the Browse recitation bar, which both drive the one `@Singleton`
 * player; neither needs the other's state to do it.
 */
internal fun QuranPlayback.handle(event: QuranRecitationEvent, telemetry: Telemetry) {
    when (event) {
        is QuranRecitationEvent.SeekAudioTo -> {
            telemetry.featureUsed(AppAnalytics.Feature.QURAN, "audio_seek")
            // Whole-surah coordinates: the rail measures the recitation, not the file the
            // player happens to be on. The manager has been able to do this since the
            // playlist work; only the UI never offered it.
            seekToTotal(event.positionMs.coerceAtLeast(0L))
        }

        QuranRecitationEvent.NextAyahAudio -> {
            telemetry.featureUsed(AppAnalytics.Feature.QURAN, "audio_next_ayah")
            skipToNext()
        }

        QuranRecitationEvent.PreviousAyahAudio -> {
            telemetry.featureUsed(AppAnalytics.Feature.QURAN, "audio_previous_ayah")
            skipToPrevious()
        }

        is QuranRecitationEvent.SetRecitationRepeat -> {
            telemetry.featureUsed(AppAnalytics.Feature.QURAN, "audio_repeat")
            setRepeat(event.repeat)
        }

        is QuranRecitationEvent.SetPlaybackSpeed -> {
            telemetry.featureUsed(AppAnalytics.Feature.QURAN, "audio_speed")
            setSpeed(event.speed)
        }

        is QuranRecitationEvent.SetFollowAlong -> {
            telemetry.featureUsed(AppAnalytics.Feature.QURAN, "audio_follow_along")
            setFollowAlong(event.enabled)
        }

        QuranRecitationEvent.PauseAudio -> togglePlayPause()
        QuranRecitationEvent.ResumeAudio -> togglePlayPause()
        QuranRecitationEvent.StopAudio -> stop()
    }
}
