package io.github.uveshm003.unreel.core.common.result

import app.cash.turbine.test
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class StorageReadingTest {
    @Test
    fun failedReadRemovesThePreviousValueAndRetryResubscribesOnTheSameScreen() = runTest {
        var reads = 0
        val requests = MutableStateFlow(0)
        val source = flow {
            reads++
            emit(reads)
            if (reads == 1) throw IOException("Unavailable")
        }
        source.readOnRetry(requests).test {
            assertEquals(StorageReading(1), awaitItem())
            assertEquals(StorageReading<Int>(failed = true), awaitItem())
            expectNoEvents()
            requests.value++
            assertEquals(StorageReading(2), awaitItem())
        }
    }
}
