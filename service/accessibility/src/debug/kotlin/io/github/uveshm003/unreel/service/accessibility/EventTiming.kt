package io.github.uveshm003.unreel.service.accessibility

import android.os.SystemClock
import android.util.Log

/** One collector per ordered event worker. Only batch percentiles are emitted. */
internal class EventTiming {
    private val durations = LongArray(BATCH_SIZE)
    private var size = 0

    suspend fun <T> measure(handle: suspend () -> T): T {
        val start = SystemClock.elapsedRealtimeNanos()
        val result = handle()
        durations[size++] = SystemClock.elapsedRealtimeNanos() - start
        if (size == durations.size) {
            durations.sort()
            val median = durations[MEDIAN_INDEX] / NANOS_PER_MICROSECOND
            val p95 = durations[P95_INDEX] / NANOS_PER_MICROSECOND
            Log.d("UnreelTiming", "events=$size p50_us=$median p95_us=$p95")
            size = 0
        }
        return result
    }

    private companion object {
        const val BATCH_SIZE = 100
        const val MEDIAN_INDEX = 49
        const val P95_INDEX = 94
        const val NANOS_PER_MICROSECOND = 1_000L
    }
}
