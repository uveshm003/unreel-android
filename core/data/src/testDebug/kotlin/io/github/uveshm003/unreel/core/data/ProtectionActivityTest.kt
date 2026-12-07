package io.github.uveshm003.unreel.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import java.time.Clock
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ProtectionActivityTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun commitmentProtectsOvernightCoverageAcrossReopenUntilExactExpiry() = runTest {
        val store = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(folder.root, "lock.preferences_pb")
        }
        val clock = Clock.fixed(Instant.EPOCH, ZoneOffset.UTC)
        val repo = ProtectionActivity(store, clock)
        repo.setDays(setOf(DayOfWeek.SUNDAY))
        repo.setEnabled(true)
        val until = CommitmentLock(store, clock).extendCommitment(FOUR_HOURS)
        val later = Clock.offset(clock, Duration.ofHours(1))
        val reopened = ProtectionActivity(store, later)
        assertEquals(until, CommitmentLock(store, later).extendCommitment(1))
        assertEquals(ProtectionChangeError.CommitmentLocked, reopened.setEnabled(false).errorOrNull())
        assertFalse(reopened.setTime(false, LocalTime.parse("06:59")).isSuccess)
        assertFalse(reopened.setDays(setOf(DayOfWeek.MONDAY)).isSuccess)
        assertTrue(reopened.setTime(true, LocalTime.parse("21:00")).isSuccess)
        assertTrue(reopened.setDays(setOf(DayOfWeek.SUNDAY, DayOfWeek.MONDAY)).isSuccess)
        assertEquals(LocalTime.parse("07:00"), reopened.window.first().end)
        val expired = ProtectionActivity(store, Clock.fixed(until, ZoneOffset.UTC))
        assertTrue(expired.setEnabled(false).isSuccess)
        val earlierClock = Clock.offset(clock, Duration.ofHours(-1))
        val earlier = CommitmentLock(store, earlierClock)
        assertEquals(until, earlier.extendCommitment(1))
        assertEquals(
            ProtectionChangeError.CommitmentLocked,
            earlier.requestReset {
                error("Unexpected reset")
            }.errorOrNull(),
        )
        assertTrue(CommitmentLock(store, Clock.fixed(until, ZoneOffset.UTC)).requestReset { true }.getOrNull() == true)
    }

    @Test
    fun dailyWindowUsesInclusiveStartAndExclusiveEndAcrossMidnight() {
        val day = ZonedDateTime.parse("2026-11-30T00:00Z")
        val overnight = FocusWindow(enabled = true)
        assertTrue(overnight.contains(day.with(overnight.start)))
        assertTrue(overnight.contains(day.with(LocalTime.MIDNIGHT)))
        assertFalse(overnight.contains(day.with(overnight.end)))
        assertFalse(overnight.contains(day.with(LocalTime.NOON)))
        assertFalse(overnight.copy(enabled = false).contains(day.with(LocalTime.MIDNIGHT)))
        val daytime = overnight.copy(start = overnight.end, end = overnight.start)
        assertTrue(daytime.contains(day.with(LocalTime.NOON)))
        assertFalse(daytime.contains(day.with(LocalTime.MIDNIGHT)))
        assertTrue(daytime.copy(end = daytime.start).contains(day.with(LocalTime.MIDNIGHT)))
    }

    @Test
    fun oldSchedulesRepeatDailyAndSelectedDaysSurviveReopening() = runTest {
        val store = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(folder.root, "weekdays.preferences_pb")
        }
        val clock = Clock.fixed(Instant.EPOCH, ZoneOffset.UTC)
        val repo = ProtectionActivity(store, clock)
        repo.setEnabled(true)
        assertEquals(DayOfWeek.values().toSet(), repo.window.first().days)
        val days = setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY)
        repo.setDays(days)
        assertEquals(days, ProtectionActivity(store, clock).snapshot().window.days)
    }

    @Test
    fun openingAfterInactivityDeletesExpiredHistoryWithoutAnotherFeedVisit() = runTest {
        val store = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(folder.root, "retention.preferences_pb")
        }
        val clock = Clock.fixed(Instant.parse("2026-11-20T12:00:00Z"), ZoneOffset.UTC)
        val original = ProtectionActivity(store, clock)
        val firstDay = original.today()
        original.record(firstDay, millis = FIRST_VISIT, exits = 1)
        ProtectionActivity(store, Clock.offset(clock, Duration.ofDays(1))).record(firstDay.plusDays(1), SECOND_VISIT, 2)
        original.setEnabled(true)

        val later = ProtectionActivity(store, Clock.offset(clock, Duration.ofDays(DAYS_IN_WEEK.toLong())))
        val summary = later.summaries(flowOf(later.today())).first()
        assertTrue(summary.window.enabled)
        assertEquals(FeedDay(firstDay.plusDays(1), 2, SECOND_VISIT), summary.days.last())
        assertTrue(store.data.first().asMap().keys.none { it.name.startsWith("shorts_day_${firstDay.toEpochDay()}_") })
        val nextDay = ProtectionActivity(store, Clock.offset(clock, Duration.ofDays(DAYS_IN_WEEK + 1L)))
        assertEquals(0, nextDay.snapshot().days.sumOf { it.exits })
        assertTrue(store.data.first().asMap().keys.none { it.name.startsWith("shorts_day_") })
    }

    @Test
    fun preferencesAndDailyTotalsSurviveReopeningAndUseLocalCalendarDays() = runTest {
        val store = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(folder.root, "activity.preferences_pb")
        }
        val clock = Clock.fixed(Instant.parse("2026-11-27T23:30:00Z"), ZoneOffset.ofHours(2))
        val activity = ProtectionActivity(store, clock)
        val today = activity.today()
        activity.setEnabled(true)
        activity.setTime(true, LocalTime.NOON)
        val priorExits = 2
        activity.record(today, FIRST_VISIT)
        activity.record(today, SECOND_VISIT, 1)
        activity.record(today.minusDays(1), exits = priorExits)
        activity.record(today.minusWeeks(1), exits = 42)
        val snapshot = ProtectionActivity(store, clock).snapshot()
        assertEquals(FocusWindow(true, LocalTime.NOON), snapshot.window)
        assertEquals(DAYS_IN_WEEK, snapshot.days.size)
        assertEquals(FeedDay(today, 1, FIRST_VISIT + SECOND_VISIT), snapshot.days.first())
        assertEquals(2, snapshot.days[1].exits)
        assertEquals(1 + priorExits, snapshot.days.sumOf { it.exits })
    }
}

private const val FIRST_VISIT = 5_000L

private const val SECOND_VISIT = 7_000L

private const val DAYS_IN_WEEK = 7

private const val FOUR_HOURS = 4
