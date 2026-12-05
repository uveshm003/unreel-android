package io.github.uveshm003.unreel.feature.apps

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.uveshm003.unreel.core.common.dispatchers.Dispatcher
import io.github.uveshm003.unreel.core.common.dispatchers.UnreelDispatchers
import io.github.uveshm003.unreel.core.common.result.StorageReading
import io.github.uveshm003.unreel.core.common.result.readOnRetry
import io.github.uveshm003.unreel.core.data.FeedPreviewRepository
import io.github.uveshm003.unreel.core.data.PreviewCompatibility
import io.github.uveshm003.unreel.core.data.PreviewDevice
import io.github.uveshm003.unreel.core.data.UnsupportedBuilds
import io.github.uveshm003.unreel.core.data.WithdrawalStatus
import io.github.uveshm003.unreel.core.data.checkYouTubeBuild
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class PreviewStatus(
    val compatibility: PreviewCompatibility,
    val serviceEnabled: Boolean?,
    val showInstallGuide: Boolean = false,
)

internal enum class ConsentWriteNotice(val message: Int) {
    Stopping(R.string.preview_stopping),
    Enable(R.string.preview_save_error),
    Disable(R.string.preview_disable_error),
}

@HiltViewModel
internal class PreviewViewModel @Inject constructor(
    private val preview: FeedPreviewRepository,
    private val device: PreviewDevice,
    private val history: UnsupportedBuilds,
    @Dispatcher(UnreelDispatchers.IO) private val io: CoroutineDispatcher,
) : ViewModel() {
    private val readRequests = MutableStateFlow(0)
    val consent = preview.enabled.readOnRetry(readRequests)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(READ_STOP_TIMEOUT_MS), StorageReading())
    private val saveError = MutableStateFlow<ConsentWriteNotice?>(null)
    val writeNotice = combine(saveError, preview.withdrawalStatus) { error, withdrawal ->
        when (withdrawal) {
            WithdrawalStatus.Saving -> ConsentWriteNotice.Stopping
            WithdrawalStatus.Unsaved -> ConsentWriteNotice.Disable
            else -> error
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(READ_STOP_TIMEOUT_MS), null)
    val connected = preview.connected
    val status = MutableStateFlow<PreviewStatus?>(null)
    private var refreshJob: Job? = null

    fun refresh() {
        refreshJob?.cancel()
        status.value = null
        refreshJob = viewModelScope.launch {
            status.value =
                withContext(io) {
                    PreviewStatus(
                        device.checkYouTubeBuild(history),
                        device.serviceEnabled(),
                        device.mayHaveRestrictedSettings(),
                    )
                }
        }
    }

    fun retryConsent() {
        readRequests.update { it + 1 }
    }

    fun setEnabled(value: Boolean) {
        viewModelScope.launch {
            try {
                preview.setEnabled(value)
                saveError.value = null
                if (consent.value.failed) retryConsent()
            } catch (_: IOException) {
                saveError.value = if (value) ConsentWriteNotice.Enable else null
            }
        }
    }
}

private const val READ_STOP_TIMEOUT_MS = 5_000L
