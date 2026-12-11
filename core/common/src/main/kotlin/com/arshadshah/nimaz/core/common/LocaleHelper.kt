package com.arshadshah.nimaz.core.common

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * Utility for runtime locale switching.
 *
 * HOW TO ADD A NEW LANGUAGE:
 * 1. Create res/values-XX/strings.xml (e.g., values-ar for Arabic)
 * 2. Copy the default strings.xml and translate all string values
 * 3. Add the language code to AppLanguage enum in SettingsViewModel.kt
 * 4. The language will automatically appear in the language picker
 */
object LocaleHelper {

    /**
     * Set the app locale at runtime.
     * @param context Application context
     * @param languageCode BCP 47 language tag (e.g., "en", "ar", "tr")
     */
    fun setLocale(context: Context, languageCode: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java)
                ?.applicationLocales = LocaleList.forLanguageTags(languageCode)
        } else {
            val locale = Locale.forLanguageTag(languageCode)
            Locale.setDefault(locale)
            val config = context.resources.configuration
            config.setLocale(locale)
            config.setLayoutDirection(locale)
            @Suppress("DEPRECATION")
            context.resources.updateConfiguration(config, context.resources.displayMetrics)
        }
    }

    /**
     * The language the app should use, given the [stored] choice, and applies it where needed.
     *
     * From Android 13 the system owns a per-app language, settable in system Settings as well as
     * in-app. Every launch and every khatam/worship alarm used to re-apply the stored value over
     * it, so a language picked in system Settings was reverted on the next start. Now, when the
     * system holds one, that is the answer — returned so the caller can store it — and nothing is
     * applied. Only without one (below 13, or nothing chosen there) is [stored] applied.
     */
    fun reconcile(context: Context, stored: String): String {
        val chosen = pickLanguage(systemAppLanguageTag(context), stored)
        if (chosen == stored && stored.isNotEmpty() && systemAppLanguageTag(context) == null) {
            setLocale(context, stored)
        }
        return chosen
    }

    /** The per-app language tag the system holds (API 33+), or null if none is set. */
    private fun systemAppLanguageTag(context: Context): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        val locales = context.getSystemService(LocaleManager::class.java)?.applicationLocales
        return if (locales == null || locales.isEmpty) null else locales[0].toLanguageTag()
    }

    /**
     * [systemTag]'s language when the system holds one, else [stored]. `toLanguageTag` rather than
     * `Locale.language`, which still answers the legacy "in" for Indonesian; the app stores "id".
     */
    internal fun pickLanguage(systemTag: String?, stored: String): String =
        systemTag?.substringBefore('-')?.takeIf { it.isNotEmpty() } ?: stored

    /**
     * The context an Activity should attach to, below API 33: [base] reconfigured to the app's
     * current locale (`Locale.getDefault()`, which [setLocale] sets).
     *
     * Without it a recreated Activity builds its resources from the device configuration and
     * comes back in the device language, so changing the language on Android 10–12 did nothing
     * visible until the process was restarted (S10). From API 33 the system's per-app locale
     * already reaches every Activity, so [base] is returned as is.
     */
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return base
        val locale = Locale.getDefault()
        val config = android.content.res.Configuration(base.resources.configuration)
        if (config.locales[0] == locale) return base
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }

    /**
     * Whether an Activity must be recreated by hand to show a language just applied. Below API 33
     * yes; from 33 `LocaleManager` recreates every Activity itself.
     */
    val needsManualRecreate: Boolean
        get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
}
