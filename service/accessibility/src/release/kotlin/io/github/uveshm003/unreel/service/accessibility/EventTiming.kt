package io.github.uveshm003.unreel.service.accessibility

internal class EventTiming {
    suspend fun <T> measure(handle: suspend () -> T): T = handle()
}
