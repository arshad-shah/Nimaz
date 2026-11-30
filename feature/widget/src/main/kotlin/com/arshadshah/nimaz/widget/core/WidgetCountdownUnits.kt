package com.arshadshah.nimaz.widget.core

import android.content.Context
import com.arshadshah.nimaz.core.common.CountdownUnits
import com.arshadshah.nimaz.feature.widget.R

/**
 * The countdown's words — "2h 5m", "14m", "<1m" — in the language [context] is configured for,
 * read from this module's own strings. `formatWidgetCountdown` in `:core:common` cannot reach a
 * resource, so every widget that shows a countdown builds one of these and passes it in.
 */
class WidgetCountdownUnits(private val context: Context) : CountdownUnits {
    override fun hoursAndMinutes(hours: Long, minutes: Long): String =
        context.getString(R.string.widget_countdown_hours_minutes, hours.toInt(), minutes.toInt())

    override fun minutes(minutes: Long): String =
        context.getString(R.string.widget_countdown_minutes, minutes.toInt())

    override val underAMinute: String
        get() = context.getString(R.string.widget_countdown_under_a_minute)
}
