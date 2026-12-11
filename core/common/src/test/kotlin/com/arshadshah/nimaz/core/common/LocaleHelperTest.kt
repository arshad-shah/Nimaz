package com.arshadshah.nimaz.core.common

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import java.util.Locale
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * S10: below API 33 there is no per-app locale in the system, so a recreated Activity builds its
 * resources from the device configuration and comes back in the device language. Wrapping the
 * Activity's base context in the app's chosen locale is what makes a recreate show the new one.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class LocaleHelperTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val original: Locale = Locale.getDefault()

    @After
    fun restore() = Locale.setDefault(original)

    @Test
    fun `on Android 12 an activity context wrapped after a change carries the new language`() {
        LocaleHelper.setLocale(context, "tr")

        val wrapped = LocaleHelper.wrap(context)

        assertThat(wrapped.resources.configuration.locales[0].language).isEqualTo("tr")
    }

    @Test
    @Config(sdk = [34])
    fun `from Android 13 the system owns the per-app locale, so wrapping changes nothing`() {
        assertThat(LocaleHelper.wrap(context)).isSameInstanceAs(context)
    }
}
