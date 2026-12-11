package com.arshadshah.nimaz.presentation.theme

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.core.ui.R
import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Indonesian must live in `values-in`, not `values-id`.
 *
 * Android names Indonesian by its legacy ISO code `in`, and the resource matcher does not treat
 * `id` as the same language. `:core:ui` and `:feature:widget` shipped their Indonesian strings as
 * `values-id`: aapt2 kept them as an `(id)` configuration, and an Indonesian configuration —
 * `in` or `id` alike — resolved none of them, so the whole app fell back to English while the
 * Qaida screens (in `:feature:content`'s `values-in`) were Indonesian. Found by the store
 * screenshots, whose Indonesian set came out in English.
 *
 * Verified against Robolectric's native resource table; not on a device.
 */
@RunWith(RobolectricTestRunner::class)
class IndonesianResourcesTest {

    @Test
    @Config(qualifiers = "in")
    fun `an Indonesian configuration resolves the Indonesian strings`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        assertThat(context.getString(R.string.prayer_sunrise)).isEqualTo("Matahari Terbit")
    }

    @Test
    fun `no module ships Indonesian under values-id`() {
        // Unit tests run from the module directory; the repository root is two levels up.
        val root = File("../..")
        val resDirs = root.listFiles().orEmpty()
            .flatMap { group -> group.listFiles().orEmpty().toList() }
            .map { File(it, "src/main/res") }
            .plus(File(root, "app/src/main/res"))
            .filter { it.isDirectory }
        // A floor, so a mis-rooted scan fails instead of passing on nothing.
        assertThat(resDirs.map { it.relativeTo(root).invariantSeparatorsPath }).contains("core/ui/src/main/res")
        assertThat(resDirs.size).isAtLeast(5)

        val offenders = resDirs.flatMap { res ->
            res.listFiles { f -> f.isDirectory && (f.name == "values-id" || f.name.startsWith("values-id-")) }
                .orEmpty().map { it.relativeTo(root).path }
        }
        assertThat(offenders).isEmpty()
    }
}
