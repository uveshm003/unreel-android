package io.github.uveshm003.unreel.service.accessibility

import io.github.uveshm003.unreel.core.detection.DetectionEvent
import io.github.uveshm003.unreel.core.model.ProtectedApp
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

class ContentEventBatchTest {
    private val content = WindowEvent(ProtectedApp.YouTube, 1, DetectionEvent.ContentChanged, 1)

    @Test
    fun burstDeliversTheLatestWindowAtTheOriginalDeadline() = runTest {
        val seen = mutableListOf<WindowEvent?>()
        val batch = ContentEventBatch(backgroundScope, seen::add, intervalMillis = 10L)
        batch.offer(content)
        advanceTimeBy(BURST_OFFSET)
        val newer = content.copy(window = 2, generation = 2)
        batch.offer(newer)
        assertTrue(seen.isEmpty())
        advanceTimeBy(2)
        runCurrent()
        assertEquals(listOf<WindowEvent?>(newer), seen)
    }

    @Test
    fun swipesWindowChangesAndDisconnectSupersedePendingContentImmediately() = runTest {
        val seen = mutableListOf<WindowEvent?>()
        val batch = ContentEventBatch(backgroundScope, seen::add)
        val swipe = content.copy(kind = DetectionEvent.ViewScrolled)
        val window = content.copy(kind = DetectionEvent.WindowStateChanged)
        for (urgent in listOf(swipe, window)) {
            batch.offer(content)
            batch.offer(urgent)
        }
        batch.offer(content)
        batch.immediate(null)
        assertEquals(listOf(swipe, window, null), seen)
        advanceTimeBy(AFTER_DEFAULT_INTERVAL)
        runCurrent()
        assertEquals(listOf(swipe, window, null), seen)
    }
}

private const val BURST_OFFSET = 8L
private const val AFTER_DEFAULT_INTERVAL = 300L
