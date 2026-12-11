package com.arshadshah.nimaz.core.datastore

import android.util.Log
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences

/**
 * What a Preferences DataStore does with a file it cannot parse: start again, empty.
 *
 * Without a handler every read and every `edit` of a corrupt file throws `CorruptionException`
 * — and `MainActivity` reads the theme on start, so the app crashed on every launch until the
 * user cleared its data. Losing the settings in one file is the recoverable outcome; a crash
 * loop is not. The widget state store has done the same since it was written
 * (`JsonGlanceStateDefinition`).
 */
internal fun resetOnCorruption(file: String): ReplaceFileCorruptionHandler<Preferences> =
    ReplaceFileCorruptionHandler { cause ->
        Log.w("NimazDataStore", "Replacing corrupt preferences file '$file'", cause)
        emptyPreferences()
    }
