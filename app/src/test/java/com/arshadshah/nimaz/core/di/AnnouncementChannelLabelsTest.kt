package com.arshadshah.nimaz.core.di

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.core.ui.R
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The announcements channel was the one notification channel still named in English: its
 * bootstrap is in `:core:data`, which cannot read `:core:ui`'s strings. The composition root now
 * hands it labels resolved from resources.
 */
@RunWith(RobolectricTestRunner::class)
class AnnouncementChannelLabelsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    @Config(qualifiers = "de")
    fun `in German the channel is named in German`() {
        val labels = AnnouncementModule.provideAnnouncementChannelLabels(context)

        assertThat(labels.name()).isEqualTo(context.getString(R.string.notif_channel_announcements_name))
        assertThat(labels.name()).isNotEqualTo("Updates & Announcements")
        assertThat(labels.description())
            .isEqualTo(context.getString(R.string.notif_channel_announcements_description))
    }
}
