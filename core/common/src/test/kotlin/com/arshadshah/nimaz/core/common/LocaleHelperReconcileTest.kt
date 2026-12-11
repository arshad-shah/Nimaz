package com.arshadshah.nimaz.core.common

import android.app.LocaleManager
import android.content.Context
import android.os.LocaleList
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class LocaleHelperReconcileTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    @Config(sdk = [33])
    fun `on 13+ a language set in system settings is kept, not overwritten`() {
        val manager = context.getSystemService(LocaleManager::class.java)
        manager.applicationLocales = LocaleList.forLanguageTags("fr")

        val chosen = LocaleHelper.reconcile(context, stored = "de")

        assertThat(chosen).isEqualTo("fr")
        assertThat(manager.applicationLocales.toLanguageTags()).isEqualTo("fr")
    }

    @Test
    @Config(sdk = [33])
    fun `on 13+ with nothing set in system settings the stored language is applied`() {
        val manager = context.getSystemService(LocaleManager::class.java)
        manager.applicationLocales = LocaleList.getEmptyLocaleList()

        val chosen = LocaleHelper.reconcile(context, stored = "de")

        assertThat(chosen).isEqualTo("de")
        assertThat(manager.applicationLocales.toLanguageTags()).isEqualTo("de")
    }

    @Test
    @Config(sdk = [31])
    fun `below 13 the stored language is applied to the process`() {
        val original = Locale.getDefault()
        try {
            assertThat(LocaleHelper.reconcile(context, stored = "tr")).isEqualTo("tr")
            assertThat(Locale.getDefault().language).isEqualTo("tr")
        } finally {
            Locale.setDefault(original)
        }
    }
}
