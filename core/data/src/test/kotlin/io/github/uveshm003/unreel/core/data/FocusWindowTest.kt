package io.github.uveshm003.unreel.core.data

import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Test

class FocusWindowTest {
    @Test
    fun mondayNightEndsOnTuesdayAndSkipsTheFollowingSixStarts() {
        val window = FocusWindow(true, days = setOf(DayOfWeek.MONDAY))
        val start = ZonedDateTime.parse("2026-11-30T22:00+05:30")
        assertFalse(window.contains(start.minusMinutes(1)))
        assertTrue(window.contains(start))
        assertTrue(window.contains(start.plusHours(8)))
        assertFalse(window.contains(start.plusHours(9)))
        assertFalse(window.contains(start.plusDays(1)))
        assertEquals(Duration.ofDays(6).toMillis(), window.nextStartCheckMillis(start.plusDays(1)))
    }

    @Test
    fun equalTimesCoverOnlyTheSelectedLocalCalendarDay() {
        val window = FocusWindow(true, LocalTime.NOON, LocalTime.NOON, setOf(DayOfWeek.MONDAY))
        val monday = ZonedDateTime.parse("2026-11-30T00:00+05:30")
        assertTrue(window.contains(monday))
        assertFalse(window.contains(monday.plusDays(1)))
        assertEquals(Duration.ofMinutes(1).toMillis(), window.nextStartCheckMillis(monday.minusMinutes(1)))
    }

    @Test
    fun springClockJumpCanEnterTheWindowWithoutPassingItsStartTime() {
        val window = FocusWindow(true, LocalTime.of(2, 30), LocalTime.of(4, 0))
        val before = ZonedDateTime.parse("2026-03-08T01:50-05:00[America/New_York]")
        assertFalse(window.contains(before))
        assertEquals(Duration.ofMinutes(10).toMillis(), window.nextStartCheckMillis(before))
        assertTrue(window.contains(before.plusMinutes(10)))
    }

    @Test
    fun fallOverlapChecksBothOccurrencesOfTheConfiguredStart() {
        val window = FocusWindow(true, LocalTime.of(1, 30), LocalTime.of(1, 45))
        val first = ZonedDateTime.parse("2026-11-01T01:20-04:00[America/New_York]")
        val afterFirstWindow = first.plusMinutes(30)
        val repeatedHour = afterFirstWindow.plusMinutes(10)
        assertEquals(Duration.ofMinutes(10).toMillis(), window.nextStartCheckMillis(first))
        assertEquals(Duration.ofMinutes(10).toMillis(), window.nextStartCheckMillis(afterFirstWindow))
        assertEquals(Duration.ofMinutes(30).toMillis(), window.nextStartCheckMillis(repeatedHour))
    }

    @Test
    fun fixedOffsetWindowStartsTomorrowWhenTodaysWindowHasEnded() {
        val window = FocusWindow(true, LocalTime.of(7, 0), LocalTime.of(9, 0))
        val now = ZonedDateTime.parse("2026-11-29T23:30+05:30")
        assertEquals(Duration.ofMinutes(450).toMillis(), window.nextStartCheckMillis(now))
    }
}
