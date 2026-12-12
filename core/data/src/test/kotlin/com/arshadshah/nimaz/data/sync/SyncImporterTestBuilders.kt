package com.arshadshah.nimaz.data.sync

import com.arshadshah.nimaz.core.datastore.PreferencesDataStore
import com.arshadshah.nimaz.data.local.database.dao.FastingDao
import com.arshadshah.nimaz.data.local.database.dao.KhatamDao
import com.arshadshah.nimaz.data.local.database.dao.PrayerDao
import com.arshadshah.nimaz.data.local.user.TafseerUserDao
import com.arshadshah.nimaz.data.local.database.dao.ZakatDao
import com.arshadshah.nimaz.data.local.user.BookmarkDao
import com.arshadshah.nimaz.data.local.user.ProgressDao
import io.mockk.mockk

/**
 * A [UserDatabaseTransaction] with no database behind it, which records whether a block is
 * running inside it. [active] is what a DAO fake reads to prove a write landed inside the
 * transaction rather than beside it.
 */
internal class RecordingTransaction : UserDatabaseTransaction(mockk(relaxed = true)) {
    var active = false
        private set
    var runs = 0
        private set

    override suspend fun <R> run(block: suspend () -> R): R {
        runs++
        active = true
        try {
            return block()
        } finally {
            active = false
        }
    }
}

/**
 * A [SyncDataImporter] wired from relaxed mocks.
 *
 * It takes 21 collaborators and each test cares about one or two, so the rest are relaxed
 * mocks and the granular `importXxxData` entry points are called directly — `import` would
 * drag in every table.
 */
internal fun importerWith(
    bookmarkDao: BookmarkDao = mockk(relaxed = true),
    khatamDao: KhatamDao = mockk(relaxed = true),
    tafseerUserDao: TafseerUserDao = mockk(relaxed = true),
    zakatDao: ZakatDao = mockk(relaxed = true),
    prayerDao: PrayerDao = mockk(relaxed = true),
    fastingDao: FastingDao = mockk(relaxed = true),
    preferencesDataStore: PreferencesDataStore = mockk(relaxed = true),
    progressDao: ProgressDao = mockk(relaxed = true),
    transaction: UserDatabaseTransaction = RecordingTransaction(),
) = SyncDataImporter(
    transaction = transaction,
    quranDao = mockk(relaxed = true),
    prayerDao = prayerDao,
    fastingDao = fastingDao,
    tasbihDao = mockk(relaxed = true),
    sessionDao = mockk(relaxed = true),
    khatamDao = khatamDao,
    tafseerDao = mockk(relaxed = true),
    tafseerUserDao = tafseerUserDao,
    zakatDao = zakatDao,
    asmaUlHusnaDao = mockk(relaxed = true),
    asmaUnNabiDao = mockk(relaxed = true),
    prophetDao = mockk(relaxed = true),
    hadithDao = mockk(relaxed = true),
    bookmarkDao = bookmarkDao,
    progressDao = progressDao,
    readingProgressDao = mockk(relaxed = true),
    duaDao = mockk(relaxed = true),
    qaidaDao = mockk(relaxed = true),
    locationDao = mockk(relaxed = true),
    preferencesDataStore = preferencesDataStore,
    customPresetDao = mockk(relaxed = true),
)
