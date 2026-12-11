package com.arshadshah.nimaz.data.sync

import androidx.room.withTransaction
import com.arshadshah.nimaz.data.local.user.NimazUserDatabase
import javax.inject.Inject

/**
 * Runs a block as one transaction on the **user** database, where everything a sync writes
 * lives (`NimazUserDatabase`: bookmarks, progress, prayer and fast records, khatams, tasbih,
 * tafseer notes, zakat, locations).
 *
 * `SyncDataImporter` used to inject the *content* database for this and then never use it, so
 * each import step wrote row by row: a failure half way through a step left half its rows
 * written. It is a seam rather than a bare `withTransaction` call so the importer's tests can
 * check where the boundary falls without standing up Room — `SyncDataImporterTransactionTest`.
 */
open class UserDatabaseTransaction @Inject constructor(
    private val database: NimazUserDatabase,
) {
    open suspend fun <R> run(block: suspend () -> R): R = database.withTransaction(block)
}
