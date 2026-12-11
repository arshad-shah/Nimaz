package com.arshadshah.nimaz.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

// A tiny dedicated DataStore for the AI install id — kept separate from user
// settings so it is never exported/cleared alongside preferences.
private val Context.aiDeviceStore by preferencesDataStore(
    name = "nimaz_ai_device",
    corruptionHandler = resetOnCorruption("nimaz_ai_device"),
)

/**
 * Provides a stable, random per-install device id. This is a generated UUID —
 * NEVER a hardware identifier (ANDROID_ID, IMEI, MAC, advertising id) — so it
 * cannot be used to track the physical device. It is generated once on first
 * use and persisted; clearing app data resets it.
 */
@Singleton
class DeviceIdProvider @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val key = stringPreferencesKey("ai_device_id")

    suspend fun getOrCreate(): String {
        context.aiDeviceStore.data.first()[key]?.let { return it }
        // Check-and-set inside one `edit`, which DataStore serialises: two first calls racing used
        // to both generate a UUID, and the second write orphaned the id the first caller had
        // already sent. The fast path above keeps the common case to a single read.
        var id = ""
        context.aiDeviceStore.edit { prefs ->
            id = prefs[key] ?: UUID.randomUUID().toString().also { prefs[key] = it }
        }
        return id
    }
}
