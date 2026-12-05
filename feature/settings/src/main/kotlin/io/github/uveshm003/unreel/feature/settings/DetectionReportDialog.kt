package io.github.uveshm003.unreel.feature.settings

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.uveshm003.unreel.core.designsystem.component.SettingsRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun ReportProblemAction(version: String, lastUnsupportedBuild: suspend (String) -> Long?) {
    var open by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { open = true }) { Text(stringResource(R.string.settings_report)) }
    if (open) DetectionReportDialog(version, lastUnsupportedBuild, onDismiss = { open = false })
}

@Composable
internal fun DetectionReportDialog(
    version: String,
    lastUnsupportedBuild: suspend (String) -> Long? = { null },
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var app by rememberSaveable { mutableStateOf<ReportApp?>(null) }
    var noBrowser by rememberSaveable { mutableStateOf(false) }
    var includeDetails by rememberSaveable { mutableStateOf(false) }
    val current = app?.let { selected ->
        if (includeDetails) {
            key(selected, version, context) { reportWithDetails(selected, version, lastUnsupportedBuild) }
        } else {
            DetectionReport(selected)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_report)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.report_intro))
                ReportAppChoices(app) {
                    app = it
                    noBrowser = false
                }
                if (app != null) {
                    SettingsRow(stringResource(R.string.report_include_details), includeDetails, {
                        includeDetails = it
                    })
                }
                current?.details?.let { ReportDetailsPreview(it) }
                if (noBrowser) {
                    Text(
                        stringResource(R.string.report_no_browser),
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = current != null, onClick = {
                if (current != null) {
                    if (noBrowser) {
                        context.copyReportLink(current)
                        onDismiss()
                    } else if (context.openReport(current)) {
                        onDismiss()
                    } else {
                        noBrowser = true
                    }
                }
            }) { Text(stringResource(if (noBrowser) R.string.report_copy else R.string.report_open)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@Composable
private fun reportWithDetails(
    app: ReportApp,
    version: String,
    lastUnsupportedBuild: suspend (String) -> Long?,
): DetectionReport? {
    val context = LocalContext.current
    val readBuild by rememberUpdatedState(lastUnsupportedBuild)
    val report by produceState<DetectionReport?>(null, app, version, context) {
        val installed = withContext(Dispatchers.IO) { app.installedVersion(context.packageManager) }
        val device = "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}"
        val previous = app.packageName?.let { readBuild(it) }
        value = DetectionReport(app, ReportDetails(installed, version, device, previous))
    }
    return report
}

@Composable
private fun ReportDetailsPreview(details: ReportDetails) {
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        val version = details.appVersion ?: stringResource(R.string.report_unknown)
        Text(stringResource(R.string.report_app_version, version))
        Text(stringResource(R.string.report_unreel_version, details.unreelVersion))
        details.lastUnsupportedBuild?.let { Text(stringResource(R.string.report_last_unsupported, it.toString())) }
        Text(details.device)
    }
}

@Composable
private fun ReportAppChoices(current: ReportApp?, choose: (ReportApp) -> Unit) {
    Column(Modifier.selectableGroup()) {
        ReportApp.entries.forEach { app ->
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .selectable(current == app, role = Role.RadioButton) { choose(app) },
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = current == app, onClick = null)
                Text(if (app == ReportApp.Other) stringResource(R.string.report_other) else app.formValue)
            }
        }
    }
}

private fun Context.copyReportLink(report: DetectionReport) {
    val clipboard = getSystemService(ClipboardManager::class.java)
    val label = getString(R.string.settings_report)
    clipboard.setPrimaryClip(ClipData.newPlainText(label, report.issueUrl().toString()))
}

private fun Context.openReport(report: DetectionReport): Boolean = try {
    startActivity(Intent(Intent.ACTION_VIEW, report.issueUrl()))
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}
