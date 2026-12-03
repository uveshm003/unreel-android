package io.github.uveshm003.unreel.widget

import android.content.Context
import android.text.format.DateFormat
import io.github.uveshm003.unreel.core.data.FeedDay
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

internal data class WidgetLabels(val title: String, val duration: String, val exits: String?, val description: String) {
    companion object {
        fun from(context: Context, day: FeedDay?): WidgetLabels {
            if (day == null) {
                val title = context.getString(R.string.widget_name)
                val message = context.getString(R.string.widget_unavailable)
                return WidgetLabels(title, message, null, context.getString(R.string.widget_error_summary, message))
            }
            val locale = context.resources.configuration.locales[0]
            val pattern = DateFormat.getBestDateTimePattern(locale, "MMMd")
            val date = day.date.format(DateTimeFormatter.ofPattern(pattern, locale))
            val title = context.getString(R.string.widget_day, date)
            val duration = day.wholeMinutes?.let { context.getString(R.string.widget_minutes, it) }
                ?: context.getString(R.string.widget_under_minute)
            val exits = context.resources.getQuantityString(R.plurals.widget_exits, day.exits, day.exits)
            return WidgetLabels(
                title,
                duration,
                exits,
                context.getString(R.string.widget_summary, title, duration, exits),
            )
        }
    }
}

/** Null distinguishes positive viewing time below one minute from no recorded time. */
internal val FeedDay.wholeMinutes: Long?
    get() = TimeUnit.MILLISECONDS.toMinutes(viewingMillis).takeUnless { it == 0L && viewingMillis > 0 }
