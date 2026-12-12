package com.arshadshah.nimaz.core.datastore

import androidx.datastore.preferences.core.Preferences
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File

/**
 * Preferences must come back from a sync with the **type** they were stored under.
 *
 * `exportAllPreferences` flattens every value with `toString()`, so the wire carries
 * `Map<String, String>` and the type is gone. `importPreferences` used to guess it back from the
 * *shape of the value* and *substrings of the key name* — "true"/"false" means Boolean, numeric
 * plus a key containing "offset"/"minutes"/"adjustment"/"location_id" means Int, and everything
 * else means String.
 *
 * DataStore keys are typed, and reading one back at the wrong type throws. So every key the
 * heuristic missed was not merely wrong, it was a **crash on next read** after any sync:
 *
 * | key | stored | guessed |
 * |---|---|---|
 * | `tasbih_preset_seed_version` | Int | String |
 * | `content_patch_version` | Int | String |
 * | `ai_consent_timestamp` | Long | String |
 * | `tasbih_selected_preset` | Long | String |
 * | `current_location_id` | Long | **Int** |
 * | `tasbih_favorites` | Set&lt;String&gt; | String |
 *
 * `tasbih_preset_seed_version` is read with `.first()` in `TasbihViewModel`'s init, and
 * `current_location_id` resolves the active location for prayer times.
 *
 * The fix is to stop guessing: [PreferenceCodec] holds the declared type of every key.
 */
class PreferenceCodecTest {

    @Test
    fun `the six keys the heuristic mistyped are declared with their stored type`() {
        // Five of the six turned out to be device-local and no longer travel at all
        // (NOT_SYNCED), but the registry still has to type them right for everything else.
        assertThat(PreferenceCodec.typeOf("tasbih_preset_seed_version")).isEqualTo(PrefType.INT)
        assertThat(PreferenceCodec.typeOf("content_patch_version")).isEqualTo(PrefType.INT)
        assertThat(PreferenceCodec.typeOf("ai_consent_timestamp")).isEqualTo(PrefType.LONG)
        assertThat(PreferenceCodec.typeOf("tasbih_selected_preset")).isEqualTo(PrefType.LONG)
        assertThat(PreferenceCodec.typeOf("current_location_id")).isEqualTo(PrefType.LONG)
        // Typed right even though it never syncs (#709): the type is what the exporter reads.
        assertThat(PreferenceCodec.typeOf("tasbih_favorites")).isEqualTo(PrefType.STRING_SET)
    }

    @Test
    fun `every declared type round-trips`() {
        assertRoundTrip("dynamic_color", true)
        assertRoundTrip("theme_mode", "dark")
        assertRoundTrip("zakat_gold_price_per_gram", 72.5)
        assertRoundTrip("quran_arabic_font_size", 28f)
        assertRoundTrip("fajr_adjustment", -3)
    }

    @Test
    fun `the sender's prayer location is dropped, not imported`() {
        // PrayerRepositoryImpl computes prayer times from latitude/longitude, so importing them
        // moved the receiver's prayer times to wherever the sender happened to be.
        assertThat(PreferenceCodec.decode("latitude", "53.349805")).isNull()
        assertThat(PreferenceCodec.decode("longitude", "-6.26031")).isNull()
        assertThat(PreferenceCodec.decode("location_name", "Dublin")).isNull()
        // A Room row id: a different place, or none, on this device.
        assertThat(PreferenceCodec.decode("current_location_id", "7")).isNull()
    }

    @Test
    fun `per-install bookkeeping and local row ids are dropped`() {
        // An older peer's migration version would re-run the one-shot notification migration
        // over settings the person has since chosen.
        assertThat(PreferenceCodec.decode("notification_prefs_migration_version", "0")).isNull()
        assertThat(PreferenceCodec.decode("tasbih_preset_seed_version", "3")).isNull()
        assertThat(PreferenceCodec.decode("content_patch_version", "12")).isNull()
        assertThat(PreferenceCodec.decode("tasbih_selected_preset", "100004")).isNull()
        // #709: preset row ids too — a custom preset is re-keyed on import, so the sender's
        // ids star the wrong dhikr here, and the whole set replaced the receiver's own.
        assertThat(PreferenceCodec.decode("tasbih_favorites", "100000\u001F7")).isNull()
    }

    @Test
    fun `every device-local key is still a declared key`() {
        // A typo here would make the exclusion a no-op, and the key would sync after all.
        val undeclared = PreferenceCodec.NOT_SYNCED.filter { PreferenceCodec.typeOf(it) == null }
        assertThat(undeclared).isEmpty()
    }

    @Test
    fun `an empty string set round-trips as an empty set, not a set holding one blank`() {
        // Through the set codec itself: since #709 no synced key is a STRING_SET, but the next
        // one must not come back holding a blank.
        assertThat(PreferenceCodec.decodeSet(PreferenceCodec.encode(emptySet<String>()))).isEmpty()
        assertThat(PreferenceCodec.decodeSet(PreferenceCodec.encode(setOf("11", "12"))))
            .containsExactly("11", "12")
    }

    @Test
    fun `a set in the legacy toString form from an older build still decodes`() {
        assertThat(PreferenceCodec.decodeSet("[11, 12]")).containsExactly("11", "12")
        assertThat(PreferenceCodec.decodeSet("[]")).isEmpty()
        // Bracketed on one side only is not the legacy form: split on the separator as usual.
        assertThat(PreferenceCodec.decodeSet("[11")).containsExactly("[11")
        assertThat(PreferenceCodec.decodeSet("11]")).containsExactly("11]")
    }

    @Test
    fun `a string whose value reads as a boolean stays a string`() {
        // The old heuristic keyed off the value: any "true"/"false" became a Boolean, whatever
        // the key was actually declared as.
        val (key, value) = PreferenceCodec.decode("theme_mode", "true")!!
        assertThat(key.name).isEqualTo("theme_mode")
        assertThat(value).isInstanceOf(String::class.java)
        assertThat(value).isEqualTo("true")
    }

    @Test
    fun `onboarding is never imported`() {
        // Importing it would drop the receiver into, or out of, onboarding on someone else's say-so.
        assertThat(PreferenceCodec.decode("onboarding_completed", "true")).isNull()
    }

    @Test
    fun `runtime-composed worship keys are typed by shape`() {
        // Built per WorshipReminderType, so they cannot be listed by name.
        assertRoundTrip("worship_tahajjud_enabled", true)
        assertRoundTrip("worship_iftar_offset", 30)
        assertRoundTrip("worship_witr_mode", "before_fajr")
    }

    @Test
    fun `an unknown key from a newer sender is dropped rather than stored as a string`() {
        // Stored as a String, it becomes a ClassCastException on the day this install upgrades
        // to a build that declares the key as an Int — DataStore keys are typed by the reader.
        assertThat(PreferenceCodec.decode("some_future_setting", "hello")).isNull()
        assertThat(PreferenceCodec.decode("some_future_count", "3")).isNull()
    }

    @Test
    fun `the registry covers every declared key`() {
        // A new preference must register its type, or it silently reverts to the guessing
        // behaviour this class exists to remove. Reads the declarations straight from source,
        // in the shape of WidgetGlyphGuardTest; runs from the module dir.
        val source = File(PREFERENCES_SOURCE)
        assertWithMessage(
            "PreferencesDataStore.kt not found at $PREFERENCES_SOURCE — this scan reads the " +
                "declarations straight from source, so a wrong path makes it find zero keys and " +
                "pass having checked nothing."
        ).that(source.isFile).isTrue()

        val declared = Regex("""(\w+)PreferencesKey\("([^"]+)"\)""")
            .findAll(source.readText())
            .associate { it.groupValues[2] to it.groupValues[1] }
            // Keys composed at runtime are matched by shape, so stand a real worship
            // type in for the template before looking them up.
            .mapKeys { (name, _) -> name.replace(TEMPLATE, "tahajjud") }
        assertThat(declared).isNotEmpty()

        val expected = mapOf(
            "boolean" to PrefType.BOOLEAN, "int" to PrefType.INT, "long" to PrefType.LONG,
            "float" to PrefType.FLOAT, "double" to PrefType.DOUBLE,
            "string" to PrefType.STRING, "stringSet" to PrefType.STRING_SET,
        )
        val wrong = declared.mapNotNull { (name, kind) ->
            val want = expected.getValue(kind)
            val got = PreferenceCodec.typeOf(name)
            if (got != want) "$name: declared $want, registry says ${got ?: "missing"}" else null
        }
        assertThat(wrong).isEmpty()
    }

    /** The literal Kotlin template that appears in the declaration, e.g. worship_${'$'}{key}_mode. */
    private val TEMPLATE = "${'$'}" + "{key}"

    /**
     * Where `PreferencesDataStore.kt` lives, relative to the module directory (the CWD for a
     * module's unit tests). It moved here from
     * `app/src/main/java/com/arshadshah/nimaz/data/local/datastore/` with the rest of the
     * DataStore slice, and `src/main/kotlin` rather than `src/main/java` because that is the
     * source root a `:core:*` module uses.
     */
    private val PREFERENCES_SOURCE =
        "src/main/kotlin/com/arshadshah/nimaz/core/datastore/PreferencesDataStore.kt"

    private fun assertRoundTrip(keyName: String, value: Any) {
        val onTheWire = PreferenceCodec.encode(value)
        val decoded = PreferenceCodec.decode(keyName, onTheWire)
        assertThat(decoded).isNotNull()
        val (key, decodedValue) = decoded!!
        assertThat(key).isInstanceOf(Preferences.Key::class.java)
        assertThat(key.name).isEqualTo(keyName)
        assertThat(decodedValue).isEqualTo(value)
    }

    @Test
    fun `AI consent and question history never import from a peer`() {
        for (key in PreferenceCodec.NOT_SYNCED) {
            assertThat(PreferenceCodec.decode(key, "true")).isNull()
        }
        assertThat(PreferenceCodec.decode("ai_consent_timestamp", "1765400000000")).isNull()
    }
}
