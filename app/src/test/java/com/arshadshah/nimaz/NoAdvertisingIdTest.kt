package com.arshadshah.nimaz

import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The app shows no ads and has no use for an advertising identifier (#724).
 *
 * `firebase-analytics` merges three permissions into the final manifest — `AD_ID` and the two
 * Privacy Sandbox `ACCESS_ADSERVICES_*` ones — and, with them present and ADID collection left at
 * its default, attaches the advertising ID to every analytics event. That would have to be
 * declared on Play's Data safety form, and contradicts the listing. `AndroidManifest.xml` strips
 * all three with `tools:node="remove"` and turns ADID collection off.
 *
 * Robolectric reads the *merged* manifest, so a library that adds one of them back is caught here.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NoAdvertisingIdTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `the merged manifest requests no advertising permission`() {
        val requested = context.packageManager
            .getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions
            .orEmpty()
            .toList()

        assertThat(requested).containsNoneOf(
            "com.google.android.gms.permission.AD_ID",
            "android.permission.ACCESS_ADSERVICES_AD_ID",
            "android.permission.ACCESS_ADSERVICES_ATTRIBUTION",
        )
    }

    @Test
    fun `analytics is told not to collect the advertising id`() {
        val metaData = context.packageManager
            .getApplicationInfo(context.packageName, PackageManager.GET_META_DATA)
            .metaData

        assertThat(metaData.getBoolean("google_analytics_adid_collection_enabled", true)).isFalse()
    }
}
