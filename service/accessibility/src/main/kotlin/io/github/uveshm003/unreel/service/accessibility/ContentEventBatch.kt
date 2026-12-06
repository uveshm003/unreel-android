package io.github.uveshm003.unreel.service.accessibility

import io.github.uveshm003.unreel.core.detection.DetectionEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Called on the service main thread. Continuous content changes produce at most one delivery per interval. */
internal class ContentEventBatch(
    private val scope: CoroutineScope,
    private val deliver: (WindowEvent?) -> Unit,
    private val intervalMillis: Long = 200L,
) {
    private var timer: Job? = null
    private var pending: WindowEvent? = null

    fun offer(event: WindowEvent) {
        if (event.kind != DetectionEvent.ContentChanged) {
            immediate(event)
            return
        }
        pending = event
        if (timer == null) {
            timer = scope.launch {
                delay(intervalMillis)
                timer = null
                val latest = pending
                pending = null
                if (latest != null) deliver(latest)
            }
        }
    }

    /** Control changes, deadline checks and invalidations supersede any pending platform callback. */
    fun immediate(event: WindowEvent?) {
        timer?.cancel()
        timer = null
        pending = null
        deliver(event)
    }
}
