package io.github.uveshm003.unreel.feature.settings

import android.app.ActivityManager
import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import java.io.IOException
import kotlinx.coroutines.launch

@Composable
internal fun DataActions(
    status: ExportStatus,
    export: (Uri) -> Unit,
    requestReset: suspend (() -> Boolean) -> Boolean,
) {
    val context = LocalContext.current
    var confirm by rememberSaveable { mutableStateOf(false) }
    var pickerFailed by rememberSaveable { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
        it?.let(export)
    }
    Column {
        TextButton(enabled = status != ExportStatus.Saving, onClick = {
            pickerFailed = false
            try {
                picker.launch("unreel.json")
            } catch (_: ActivityNotFoundException) {
                pickerFailed = true
            } catch (_: SecurityException) {
                pickerFailed = true
            }
        }) { Text(stringResource(R.string.settings_export)) }
        ExportMessage(if (pickerFailed) ExportStatus.Failed else status)
        TextButton(onClick = { confirm = true }) { Text(stringResource(R.string.settings_reset)) }
        if (confirm) {
            ResetDataDialog(onDismiss = { confirm = false }) {
                requestReset {
                    context.getSystemService(ActivityManager::class.java)?.clearApplicationUserData() == true
                }
            }
        }
    }
}

@Composable
internal fun ResetDataDialog(onDismiss: () -> Unit, requestReset: suspend () -> Boolean) {
    val scope = rememberCoroutineScope()
    var pending by androidx.compose.runtime.remember { mutableStateOf(false) }
    var failed by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_reset)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.settings_reset_detail))
                if (failed) {
                    Text(
                        stringResource(R.string.settings_reset_error),
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
        confirmButton = {
            TextButton(enabled = !pending, onClick = {
                pending = true
                scope.launch {
                    val accepted = try {
                        requestReset()
                    } catch (_: IOException) {
                        false
                    } catch (_: SecurityException) {
                        false
                    }
                    pending = false
                    if (accepted) onDismiss() else failed = true
                }
            }) { Text(stringResource(R.string.settings_reset)) }
        },
    )
}

@Composable
private fun ExportMessage(status: ExportStatus) {
    val message = when (status) {
        ExportStatus.Idle -> return
        ExportStatus.Saving -> R.string.settings_export_saving
        ExportStatus.Saved -> R.string.settings_export_done
        ExportStatus.Failed -> R.string.settings_export_error
    }
    val colors = MaterialTheme.colorScheme
    Text(
        stringResource(message),
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = if (status == ExportStatus.Failed) colors.error else colors.onSurface,
    )
}
