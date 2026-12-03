package io.github.uveshm003.unreel.feature.apps

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.uveshm003.unreel.core.ui.ExternalActivityButton

@Composable
internal fun AccessibilitySetup(showInstallGuide: Boolean) {
    val context = LocalContext.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column {
        AccessibilitySettingsButton(R.string.preview_settings)
        if (showInstallGuide) {
            TextButton(onClick = { expanded = !expanded }) {
                Text(stringResource(if (expanded) R.string.preview_hide_help else R.string.preview_show_help))
            }
            if (expanded) {
                Text(stringResource(R.string.preview_restricted_steps))
                ExternalActivityButton(R.string.preview_app_info, R.string.preview_app_info_manual) {
                    val uri = Uri.fromParts("package", context.packageName, null)
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri)
                }
            }
        }
    }
}

@Composable
internal fun AccessibilitySettingsButton(label: Int) {
    ExternalActivityButton(label, R.string.preview_open_manually) { Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS) }
}
