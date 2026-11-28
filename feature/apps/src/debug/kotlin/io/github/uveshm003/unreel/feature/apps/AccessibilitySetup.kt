package io.github.uveshm003.unreel.feature.apps

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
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
import io.github.uveshm003.unreel.core.designsystem.component.SecondaryButton

@Composable
internal fun AccessibilitySetup(showInstallGuide: Boolean) {
    val context = LocalContext.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column {
        SecondaryButton(stringResource(R.string.preview_settings), {
            context.openSettings(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS), R.string.preview_open_manually)
        })
        if (showInstallGuide) {
            TextButton(onClick = { expanded = !expanded }) {
                Text(stringResource(if (expanded) R.string.preview_hide_help else R.string.preview_show_help))
            }
            if (expanded) {
                Text(stringResource(R.string.preview_restricted_steps))
                SecondaryButton(stringResource(R.string.preview_app_info), {
                    val uri = Uri.fromParts("package", context.packageName, null)
                    context.openSettings(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri),
                        R.string.preview_app_info_manual,
                    )
                })
            }
        }
    }
}

private fun Context.openSettings(intent: Intent, fallback: Int) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, fallback, Toast.LENGTH_LONG).show()
    } catch (_: SecurityException) {
        Toast.makeText(this, fallback, Toast.LENGTH_LONG).show()
    }
}
