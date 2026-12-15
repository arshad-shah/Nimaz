package com.arshadshah.nimaz.domain.repository

import com.arshadshah.nimaz.domain.model.AreaStats
import com.arshadshah.nimaz.domain.model.FastingStatsSummary
import com.arshadshah.nimaz.domain.model.LearningStatsSummary
import com.arshadshah.nimaz.domain.model.PrayerDayRecord
import com.arshadshah.nimaz.domain.model.PrayerStatsSummary
import com.arshadshah.nimaz.domain.model.QuranStatsSummary
import com.arshadshah.nimaz.domain.model.SavedStatsSummary
import com.arshadshah.nimaz.domain.model.TasbihStatsSummary
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * Read-only figures for the Statistics page, one area at a time, over a window of **inclusive**
 * local days. Every method is a Room-backed [Flow], so the page updates as the user records.
 *
 * One repository rather than a method on each area's own, because it is read-only aggregation
 * across the user database and nothing else may see those DAOs; the areas' own repositories keep
 * their write paths and their fakes unchanged. Zakat is the exception: its history is already one
 * small list, so the use case reads it from `ZakatRepository` and groups it there.
 *
 * [AreaStats.everUsed] is false when the area holds nothing at all; [AreaStats.inRange] is null
 * when it holds nothing in the window.
 */
interface StatisticsRepository {

    /** The first day anything was recorded, in any area, or null for a new user. */
    fun observeFirstActivityDay(): Flow<LocalDate?>

    /** [today] bounds the unrecorded count: today's later prayers are not unrecorded yet. */
    fun observePrayer(first: LocalDate, last: LocalDate, today: LocalDate): Flow<AreaStats<PrayerStatsSummary>>

    fun observePrayerDays(first: LocalDate, last: LocalDate): Flow<List<PrayerDayRecord>>

    fun observeFasting(first: LocalDate, last: LocalDate): Flow<AreaStats<FastingStatsSummary>>

    fun observeQuran(first: LocalDate, last: LocalDate): Flow<AreaStats<QuranStatsSummary>>

    fun observeTasbih(first: LocalDate, last: LocalDate): Flow<AreaStats<TasbihStatsSummary>>

    /** All time: a saved item is part of a collection, not an event in a window. */
    fun observeSaved(): Flow<AreaStats<SavedStatsSummary>>

    /** All time: a course's progress, not an event in a window. */
    fun observeLearning(): Flow<AreaStats<LearningStatsSummary>>
}
