package io.github.uveshm003.unreel.core.data

import android.app.Application
import android.content.Intent
import android.os.Looper
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import io.github.uveshm003.unreel.core.common.time.TestClock
import java.io.File
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
@OptIn(ExperimentalCoroutinesApi::class)
class DeviceDatesTest {
    @get:Rule val folder = TemporaryFolder()
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val clock = TestClock(Instant.parse("2026-11-30T23:59:00Z"))

    @Test
    fun midnightAndZoneChangesRefreshBothSurfacesWithoutWritingActivity() = runTest {
        val store = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(folder.root, "days.preferences_pb")
        }
        val activity = ProtectionActivity(store, clock)
        val dates = DeviceDates(app, clock).changes
        val oldDay = FeedDay(activity.today(), 1, Duration.ofSeconds(1).toMillis())
        activity.record(listOf(oldDay))
        val widget = mutableListOf<FeedDay>()
        val overview = mutableListOf<FeedDay>()
        val watchWidget = backgroundScope.launch { activity.dayTotals(dates).toList(widget) }
        val watchApp = backgroundScope.launch { activity.summaries(dates).map { it.days.first() }.toList(overview) }
        runCurrent()
        assertEquals(listOf(oldDay), widget)
        clock.advanceBy(Duration.ofMinutes(2))
        broadcast(Intent.ACTION_DATE_CHANGED)
        runCurrent()
        broadcast(Intent.ACTION_TIME_CHANGED)
        runCurrent()
        clock.setZone(ZoneId.of("America/Los_Angeles"))
        broadcast(Intent.ACTION_TIMEZONE_CHANGED)
        runCurrent()
        assertEquals(listOf(oldDay, FeedDay(oldDay.date.plusDays(1), 0, 0), oldDay), widget)
        assertEquals(widget, overview)
        watchWidget.cancelAndJoin()
        watchApp.cancelAndJoin()
        shadowOf(app).assertNoBroadcastListenersOfActionRegistered(app, Intent.ACTION_DATE_CHANGED)
    }

    private fun broadcast(action: String) {
        app.sendBroadcast(Intent(action))
        shadowOf(Looper.getMainLooper()).idle()
    }
}
