package io.github.uveshm003.unreel.widget

import io.github.uveshm003.unreel.core.data.FeedDay
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WidgetUpdatesTest {
    @Test
    fun onlyVisibleChangesRequestUpdatesAndBurstsAreCoalesced() = runTest {
        val day = FeedDay(LocalDate.parse("2026-11-30"), 0, 0)
        val source = MutableStateFlow(day)
        val minute = TimeUnit.MINUTES.toMillis(1)
        val at = mutableListOf<Long>()
        backgroundScope.launch { source.refreshOnChange { at += testScheduler.currentTime } }
        runCurrent()
        assertEquals(listOf(0L), at)
        source.value = day.copy(viewingMillis = 1)
        runCurrent()
        source.value = day.copy(exits = 1, viewingMillis = minute)
        runCurrent()
        assertEquals(listOf(0L), at)
        advanceTimeBy(minute)
        runCurrent()
        assertEquals(listOf(0L, minute), at)
        source.value = source.value.copy(viewingMillis = minute + 1)
        advanceTimeBy(minute)
        runCurrent()
        assertEquals(listOf(0L, minute), at)
        source.value = day.copy(date = day.date.plusDays(1))
        runCurrent()
        assertEquals(listOf(0L, minute, minute * 2), at)
    }
}
