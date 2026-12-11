package com.arshadshah.nimaz.data.announcement

/**
 * The announcements channel's user-visible name and description, in the app's language.
 *
 * `:core:data` cannot read `:core:ui`'s string resources (it has no dependency on the design
 * system), so the labels arrive from the composition root — `:app`'s `AnnouncementModule`
 * resolves them from `R.string.notif_channel_announcements_*`. They are **lambdas** so each
 * [AnnouncementBootstrap.initialize] reads the current language, the way the prayer channels are
 * re-created with the new language at every scheduler start (D10).
 */
class AnnouncementChannelLabels(
    val name: () -> String,
    val description: () -> String,
)
