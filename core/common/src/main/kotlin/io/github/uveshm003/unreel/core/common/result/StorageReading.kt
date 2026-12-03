package io.github.uveshm003.unreel.core.common.result

import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

/** A failed local read invalidates the previous value until an explicit retry succeeds. */
data class StorageReading<T>(val value: T? = null, val failed: Boolean = false)

fun <T> Flow<T>.readOnRetry(requests: Flow<Int>): Flow<StorageReading<T>> = requests.flatMapLatest {
    map { StorageReading(it) }.catch { error ->
        if (error !is IOException) throw error
        emit(StorageReading(failed = true))
    }
}
