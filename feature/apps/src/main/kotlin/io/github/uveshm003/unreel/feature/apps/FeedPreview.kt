package io.github.uveshm003.unreel.feature.apps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.uveshm003.unreel.core.common.result.StorageReading
import io.github.uveshm003.unreel.core.data.PreviewCompatibility
import io.github.uveshm003.unreel.core.designsystem.component.SecondaryButton

@Composable
fun FeedPreview() = FeedPreviewContent()

@Composable
private fun FeedPreviewContent(viewModel: PreviewViewModel = hiltViewModel()) {
    val consent by viewModel.consent.collectAsStateWithLifecycle()
    val connected by viewModel.connected.collectAsStateWithLifecycle()
    val writeNotice by viewModel.writeNotice.collectAsStateWithLifecycle()
    val status by viewModel.status.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }
    PreviewPanel(
        consent,
        connected,
        writeNotice,
        status,
        viewModel::retryConsent,
        viewModel::setEnabled,
    )
}

@Composable
internal fun PreviewPanel(
    consent: StorageReading<Boolean>,
    connected: Boolean,
    writeNotice: ConsentWriteNotice?,
    status: PreviewStatus?,
    retryConsent: () -> Unit,
    setEnabled: (Boolean) -> Unit,
) {
    var disclose by rememberSaveable { mutableStateOf(false) }
    val supported = status?.compatibility is PreviewCompatibility.Supported
    val withdrawing = writeNotice == ConsentWriteNotice.Stopping || writeNotice == ConsentWriteNotice.Disable
    val offerSetup = supported && consent.value == false && !withdrawing
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(R.string.preview_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            Text(compatibilityMessage(status?.compatibility))
            ConsentNotice(consent.failed, writeNotice, connected || status?.serviceEnabled == true, retryConsent)
            if (consent.value == true && supported && !withdrawing) {
                ConnectionStatus(connected, status)
            }
            if (consent.value == true || consent.failed || withdrawing) {
                SecondaryButton(
                    stringResource(R.string.preview_disable),
                    { setEnabled(false) },
                    enabled =
                        writeNotice != ConsentWriteNotice.Stopping,
                )
            } else if (offerSetup) {
                SecondaryButton(stringResource(R.string.preview_enable), { disclose = true })
            }
        }
    }
    if (disclose && offerSetup) {
        AlertDialog(
            onDismissRequest = { disclose = false },
            title = { Text(stringResource(R.string.preview_title)) },
            text = {
                Text(stringResource(R.string.preview_disclosure), Modifier.verticalScroll(rememberScrollState()))
            },
            confirmButton = {
                TextButton(onClick = {
                    disclose = false
                    setEnabled(true)
                }) { Text(stringResource(R.string.preview_agree)) }
            },
            dismissButton = {
                TextButton(onClick = { disclose = false }) { Text(stringResource(R.string.preview_decline)) }
            },
        )
    }
}

@Composable
private fun ConnectionStatus(connected: Boolean, status: PreviewStatus) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(connectionMessage(connected, status.serviceEnabled)),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (!connected && status.serviceEnabled != true) AccessibilitySetup(status.showInstallGuide)
    }
}

@Composable
private fun ConsentNotice(
    readFailed: Boolean,
    writeNotice: ConsentWriteNotice?,
    serviceEnabled: Boolean,
    retry: () -> Unit,
) {
    val message = writeNotice?.message ?: if (readFailed) R.string.preview_read_error else return
    Column {
        Text(stringResource(message), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        if (serviceEnabled &&
            (writeNotice == ConsentWriteNotice.Disable || writeNotice == ConsentWriteNotice.Stopping)
        ) {
            AccessibilitySettingsButton(R.string.preview_disable_settings)
        }
        if (readFailed) TextButton(onClick = retry) { Text(stringResource(R.string.apps_retry)) }
    }
}

@Composable
private fun compatibilityMessage(compatibility: PreviewCompatibility?): String = when (compatibility) {
    null -> stringResource(R.string.preview_checking)

    PreviewCompatibility.Missing -> stringResource(R.string.preview_youtube_missing)

    PreviewCompatibility.Unavailable -> stringResource(R.string.preview_unknown)

    is PreviewCompatibility.Supported -> stringResource(R.string.preview_support)

    is PreviewCompatibility.Unsupported -> if (compatibility.versionName.isNullOrBlank()) {
        stringResource(R.string.preview_unsupported_build, compatibility.versionCode)
    } else {
        stringResource(
            R.string.preview_unsupported_version,
            compatibility.versionName.orEmpty(),
            compatibility.versionCode,
        )
    }
}

private fun connectionMessage(connected: Boolean, enabled: Boolean?): Int = when {
    connected -> R.string.preview_connected
    enabled == true -> R.string.preview_waiting
    enabled == false -> R.string.preview_disconnected
    else -> R.string.preview_status_unknown
}
