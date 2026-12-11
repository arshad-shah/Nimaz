package com.arshadshah.nimaz.data.local.content

import android.content.Context
import androidx.core.content.edit

/**
 * Which content artifact the database on disk was created from.
 *
 * **SharedPreferences, not DataStore** — and that is the one interesting thing about this file.
 * Every other preference in the app is DataStore, but this value has to be read at the instant
 * `DatabaseModule.provideNimazDatabase` builds the database, before Room opens the file. DataStore
 * is suspend-only, so reading it there would mean `runBlocking` on whatever thread first injects
 * the database — potentially the main one. A single synchronous `getString` on a one-key file is
 * the honest tool for a value the constructor of another component depends on.
 */
interface ContentArtifactStore {
    /** The artifact sha256 the on-disk database came from, or null before anything recorded one. */
    fun installedArtifact(): String?

    fun setInstalledArtifact(sha256: String)

    /**
     * Whether `LegacyUserDataImport` has finished copying a pre-schemaVersion-23 install's rows
     * into the user database.
     *
     * This exists because the copy **leaves the source rows where they are** — deliberately, so a
     * bug in it stays survivable. That makes "are there still legacy rows in the content
     * database" useless as a completion signal: the answer is yes forever, and an installer that
     * waited on it would defer every content release for the rest of that install's life.
     */
    fun legacyImportComplete(): Boolean

    fun setLegacyImportComplete()

    /**
     * Whether the custom tasbih presets written to the content database have been copied into
     * the user database.
     *
     * Until this change the repository wrote every preset a person made to `tasbih_presets` in
     * the **content** database, which [ContentArtifactInstaller] deletes on every content
     * release. `LegacyUserDataImport` would have copied them, but it stops for good once the user
     * database holds any bookmark or progress, so for nearly everyone it never did. The installer
     * waits on this flag the way it waits on [legacyImportComplete].
     */
    fun customPresetsRescued(): Boolean

    fun setCustomPresetsRescued()

    /**
     * How many launches in a row have deferred the content replace.
     *
     * A deferral is meant to last exactly one launch — `UserDataMigrator` runs every launch and
     * is awaited before the splash lifts, so the copy completes during that session. A count that
     * keeps climbing means the device has stopped receiving content releases altogether: the
     * migrator is failing, or the content database cannot be read at all (`legacyDataBlocking`
     * treats any read failure as "something is there", which is the safe answer but an
     * indefinitely sticky one). Such a device also never receives an FTS index, which is why
     * Arabic search returns nothing on it.
     */
    fun consecutiveDeferrals(): Int

    fun recordDeferral()

    fun clearDeferrals()
}

class SharedPreferencesContentArtifactStore(
    context: Context,
) : ContentArtifactStore {

    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    override fun installedArtifact(): String? = prefs.getString(KEY, null)

    override fun setInstalledArtifact(sha256: String) {
        // `commit`, not `apply`: the write records that a database was replaced, and the process
        // can be killed between the delete and the next launch. An async write that loses the
        // race leaves the app replacing the same artifact on every launch — a 176 MB copy each
        // time, forever.
        prefs.edit(commit = true) { putString(KEY, sha256) }
    }

    override fun legacyImportComplete(): Boolean = prefs.getBoolean(LEGACY_KEY, false)

    override fun setLegacyImportComplete() {
        // Also `commit`. Losing this write means the next launch defers a content release it
        // could have taken — recoverable, but it costs the user a release each time it happens.
        prefs.edit(commit = true) { putBoolean(LEGACY_KEY, true) }
    }

    override fun customPresetsRescued(): Boolean = prefs.getBoolean(PRESETS_KEY, false)

    override fun setCustomPresetsRescued() {
        // `commit`, for the same reason as the legacy flag: it licenses a delete.
        prefs.edit(commit = true) { putBoolean(PRESETS_KEY, true) }
    }

    override fun consecutiveDeferrals(): Int = prefs.getInt(DEFERRAL_KEY, 0)

    override fun recordDeferral() {
        // `apply`, not `commit`: unlike the other two writes nothing is destroyed by losing this
        // one. A dropped increment under-counts a stuck device; it cannot cause a bad replace.
        prefs.edit { putInt(DEFERRAL_KEY, consecutiveDeferrals() + 1) }
    }

    override fun clearDeferrals() {
        prefs.edit { remove(DEFERRAL_KEY) }
    }

    private companion object {
        const val FILE = "nimaz_content_artifact"
        const val KEY = "installed_artifact_sha256"
        const val LEGACY_KEY = "legacy_user_data_import_complete"
        const val DEFERRAL_KEY = "consecutive_deferrals"
        const val PRESETS_KEY = "custom_tasbih_presets_rescued"
    }
}
