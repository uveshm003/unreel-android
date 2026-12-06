package io.github.uveshm003.unreel.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.annotation.MainThread
import androidx.glance.appwidget.updateAll
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.uveshm003.unreel.core.common.dispatchers.ApplicationScope
import io.github.uveshm003.unreel.core.data.DeviceDates
import io.github.uveshm003.unreel.core.data.FeedDay
import io.github.uveshm003.unreel.core.data.ProtectionActivity
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** Restore the subscription when a process with an existing launcher widget starts. */
@MainThread
fun observePinnedWidgets(context: Context) {
    val manager = context.getSystemService(AppWidgetManager::class.java) ?: return
    val provider = ComponentName(context, ShortsWidgetReceiver::class.java)
    if (manager.getAppWidgetIds(provider).isNotEmpty()) {
        EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java).updates().start()
    }
}

@Singleton
internal class WidgetUpdates @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope private val scope: CoroutineScope,
    activity: ProtectionActivity,
    dates: DeviceDates,
) {
    val totals = activity.dayTotals(dates.changes)
    private var observer: Job? = null

    @MainThread
    fun start() {
        if (observer?.isActive == true) return
        observer = scope.launch {
            try {
                totals.refreshOnChange { refresh() }
            } catch (_: IOException) {
                // Refresh the displayed state after a read failure and resubscribe on the next system update.
                refresh()
            }
        }
    }

    private suspend fun refresh() {
        try {
            ShortsWidget().updateAll(context)
        } catch (_: IOException) {
            // A subsequent reading or launcher update retries a failed widget-state write.
        }
    }

    @MainThread
    fun stop() {
        observer?.cancel()
        observer = null
    }
}

internal suspend fun Flow<FeedDay>.refreshOnChange(refresh: suspend () -> Unit) {
    distinctUntilChanged { earlier, later ->
        earlier.date == later.date && earlier.wholeMinutes == later.wholeMinutes && earlier.exits == later.exits
    }.conflate().collect {
        refresh()
        delay(TimeUnit.MINUTES.toMillis(1))
    }
}
