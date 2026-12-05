package io.github.uveshm003.unreel.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class WithdrawalStatus { None, Saving, Saved, Unsaved }

@Singleton
class FeedPreviewRepository @Inject constructor(private val store: DataStore<Preferences>, private val clock: Clock) {
    private val connection = MutableStateFlow(false)
    val connected = connection.asStateFlow()
    val enabled = store.data.map { it[version] == CURRENT_DISCLOSURE && it[acceptedAt] != null }.distinctUntilChanged()

    private val writes = Mutex()
    private data class Withdrawal(val revision: Long = 0, val status: WithdrawalStatus = WithdrawalStatus.None)
    private val withdrawal = MutableStateFlow(Withdrawal())
    val withdrawalStatus = withdrawal.map { it.status }.distinctUntilChanged()
    val protectionAllowed = withdrawalStatus.flatMapLatest { status ->
        if (status == WithdrawalStatus.None) enabled else flowOf(false)
    }.distinctUntilChanged()

    suspend fun mayProtectNow(): Boolean {
        val before = withdrawal.value
        return before.status == WithdrawalStatus.None && enabled.first() && before == withdrawal.value
    }

    @Volatile private var passUntil = 0L
    fun allowFiveMinutes() {
        passUntil = android.os.SystemClock.elapsedRealtime() + FIVE_MINUTES
    }
    fun remainingPass(): Long = (passUntil - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0L)

    fun connectionChanged(connected: Boolean) {
        connection.value = connected
        if (!connected) passUntil = 0L
    }

    suspend fun setEnabled(enabled: Boolean) {
        // Withdraw before waiting for another writer. A delayed grant belongs to its original revision.
        val request = if (enabled) {
            withdrawal.value
        } else {
            withdrawal.updateAndGet { Withdrawal(it.revision + 1, WithdrawalStatus.Saving) }.also { passUntil = 0L }
        }
        try {
            writes.withLock {
                val current = withdrawal.value
                if (enabled && current.revision != request.revision) return@withLock
                if (!enabled && current.status == WithdrawalStatus.None) return@withLock
                persistConsent(enabled, request.revision)
                withdrawal.update { latest ->
                    when {
                        !enabled -> latest.copy(status = WithdrawalStatus.Saved)
                        latest.revision == request.revision -> latest.copy(status = WithdrawalStatus.None)
                        else -> latest
                    }
                }
            }
        } finally {
            if (!enabled) withdrawal.compareAndSet(request, request.copy(status = WithdrawalStatus.Unsaved))
        }
    }

    private suspend fun persistConsent(enabled: Boolean, revision: Long) {
        store.edit {
            if (enabled && withdrawal.value.revision != revision) return@edit
            if (enabled) {
                it[version] = CURRENT_DISCLOSURE
                it[acceptedAt] = clock.millis()
            } else {
                it.remove(version)
                it.remove(acceptedAt)
            }
        }
    }

    private companion object {
        const val CURRENT_DISCLOSURE = 2
        const val FIVE_MINUTES = 300_000L
        val version = intPreferencesKey("feed_preview_consent_version")
        val acceptedAt = longPreferencesKey("feed_preview_accepted_at")
    }
}
