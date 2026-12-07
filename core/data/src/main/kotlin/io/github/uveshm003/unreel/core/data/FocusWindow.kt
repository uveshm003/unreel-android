package io.github.uveshm003.unreel.core.data

import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime

private val DEFAULT_START = LocalTime.of(22, 0)
private val DEFAULT_END = LocalTime.of(7, 0)

data class FocusWindow(
    val enabled: Boolean = false,
    val start: LocalTime = DEFAULT_START,
    val end: LocalTime = DEFAULT_END,
    val days: Set<DayOfWeek> = DayOfWeek.values().toSet(),
) {
    /** Overnight windows belong to their starting day. Equal times cover the selected calendar day. */
    fun contains(now: ZonedDateTime): Boolean = contains(now.dayOfWeek, now.toLocalTime())

    private fun contains(day: DayOfWeek, time: LocalTime): Boolean {
        if (!enabled) return false
        return when {
            start == end -> day in days
            start < end -> day in days && time >= start && time < end
            time >= start -> day in days
            time < end -> day.minus(1) in days
            else -> false
        }
    }

    /** Weekly coverage can change only at midnight or at a boundary of either window. */
    internal fun covers(previous: FocusWindow): Boolean {
        val boundaries = setOf(LocalTime.MIDNIGHT, previous.start, previous.end, start, end)
        return DayOfWeek.values().all { day ->
            boundaries.all { time -> !previous.contains(day, time) || contains(day, time) }
        }
    }

    fun nextStartCheckMillis(now: ZonedDateTime): Long {
        if (!enabled || days.isEmpty()) return Long.MAX_VALUE
        val boundary = if (start == end) LocalTime.MIDNIGHT else start
        val first = if (now.toLocalTime() < boundary) now.toLocalDate() else now.toLocalDate().plusDays(1)
        val date = generateSequence(first) { it.plusDays(1) }.first { it.dayOfWeek in days }
        val planned = ZonedDateTime.ofLocal(date.atTime(boundary), now.zone, now.offset).toInstant()
        val instant = now.toInstant()
        val transition = now.zone.rules.nextTransition(instant)?.instant
        val next = if (transition != null && transition < planned) transition else planned
        return Duration.between(instant, next).toMillis().coerceAtLeast(1)
    }
}
