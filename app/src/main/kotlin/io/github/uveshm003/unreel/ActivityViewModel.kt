package io.github.uveshm003.unreel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.uveshm003.unreel.core.common.result.Outcome
import io.github.uveshm003.unreel.core.common.result.StorageReading
import io.github.uveshm003.unreel.core.common.result.readOnRetry
import io.github.uveshm003.unreel.core.data.CommitmentLock
import io.github.uveshm003.unreel.core.data.DeviceDates
import io.github.uveshm003.unreel.core.data.ProtectionActivity
import io.github.uveshm003.unreel.core.data.ProtectionChangeError
import io.github.uveshm003.unreel.core.data.ProtectionSettingsRepository
import io.github.uveshm003.unreel.core.model.ProtectedApp
import io.github.uveshm003.unreel.feature.apps.R.string as AppsStrings
import io.github.uveshm003.unreel.feature.settings.ExportStatus
import java.io.IOException
import java.time.DayOfWeek
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
internal class ActivityViewModel @Inject constructor(
    private val activity: ProtectionActivity,
    private val lock: CommitmentLock,
    private val exporter: DataExport,
    policies: ProtectionSettingsRepository,
    dates: DeviceDates,
) : ViewModel() {
    private val failures = Channel<Int>(Channel.CONFLATED)
    val errors = failures.receiveAsFlow()
    private val readRequests = MutableStateFlow(0)
    val summary = observe(activity.summaries(dates.changes))
    val youtubePolicy = observe(policies.settings.map { it[ProtectedApp.YouTube.packageName] }.distinctUntilChanged())

    private fun <T> observe(source: Flow<T>) = source.readOnRetry(readRequests)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(READ_STOP_TIMEOUT_MS), StorageReading())

    fun retryReads() {
        readRequests.update { it + 1 }
    }

    private val exportState = MutableStateFlow(ExportStatus.Idle)
    val exportStatus = exportState.asStateFlow()

    fun export(uri: android.net.Uri) {
        if (exportState.value == ExportStatus.Saving) return
        exportState.value = ExportStatus.Saving
        viewModelScope.launch {
            exportState.value = try {
                exporter.write(uri)
                ExportStatus.Saved
            } catch (_: IOException) {
                ExportStatus.Failed
            } catch (_: SecurityException) {
                ExportStatus.Failed
            }
        }
    }

    val commitment = observe(lock.activeUntil)

    fun extendCommitment(hours: Int) {
        viewModelScope.launch {
            try {
                lock.extendCommitment(hours)
            } catch (_: IOException) {
                failures.send(AppsStrings.apps_save_failed)
            }
        }
    }

    suspend fun requestReset(clearData: () -> Boolean): Boolean {
        val result = lock.requestReset(clearData)
        if (result.errorOrNull() ==
            ProtectionChangeError.CommitmentLocked
        ) {
            failures.send(AppsStrings.apps_commitment_locked)
        }
        return result.getOrNull() == true
    }

    fun enable(value: Boolean) = save { activity.setEnabled(value) }
    fun setDays(days: Set<DayOfWeek>) = save { activity.setDays(days) }
    fun setTime(start: Boolean, time: LocalTime) = save { activity.setTime(start, time) }

    private fun save(write: suspend () -> Outcome<Unit, ProtectionChangeError>) {
        viewModelScope.launch {
            try {
                if (write().errorOrNull() == ProtectionChangeError.CommitmentLocked) {
                    failures.send(AppsStrings.apps_commitment_locked)
                }
            } catch (_: IOException) {
                failures.send(AppsStrings.apps_save_failed)
            }
        }
    }
}

private const val READ_STOP_TIMEOUT_MS = 5_000L
