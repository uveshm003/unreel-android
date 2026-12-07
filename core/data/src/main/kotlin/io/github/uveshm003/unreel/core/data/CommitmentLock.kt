package io.github.uveshm003.unreel.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import io.github.uveshm003.unreel.core.common.result.Outcome
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.transformLatest

class CommitmentLock @Inject constructor(private val store: DataStore<Preferences>, private val clock: Clock) {
    val activeUntil = store.data.transformLatest { prefs ->
        val until = prefs[commitmentUntil]
        if (until != null) {
            while (clock.millis() < until) {
                emit(Instant.ofEpochMilli(until))
                delay((until - clock.millis()).coerceIn(1L, CLOCK_CHECK_MILLIS))
            }
        }
        emit(null)
    }.distinctUntilChanged()

    suspend fun extendCommitment(hours: Int): Instant {
        require(hours in DURATIONS)
        val updated = store.edit { prefs ->
            val until = clock.instant().plus(Duration.ofHours(hours.toLong())).toEpochMilli()
            prefs[commitmentUntil] = maxOf(prefs[commitmentUntil] ?: until, until)
        }
        return Instant.ofEpochMilli(checkNotNull(updated[commitmentUntil]))
    }

    // Serialize a policy write with commitment extensions in the same DataStore.
    internal suspend fun withCommitmentState(write: suspend (Boolean) -> Unit) {
        store.edit { prefs -> write(isLocked(prefs)) }
    }

    suspend fun requestReset(clearData: () -> Boolean): Outcome<Boolean, ProtectionChangeError> {
        var result: Outcome<Boolean, ProtectionChangeError> = Outcome.Failure(ProtectionChangeError.CommitmentLocked)
        withCommitmentState { locked ->
            if (!locked) result = Outcome.Success(clearData())
        }
        return result
    }

    internal fun isLocked(prefs: Preferences) = (prefs[commitmentUntil] ?: Long.MIN_VALUE) > clock.millis()

    companion object {
        private const val CLOCK_CHECK_MILLIS = 60_000L
        val DURATIONS = listOf(1, 4, 12, 24)
        private val commitmentUntil = longPreferencesKey("commitment_until_ms")
    }
}
