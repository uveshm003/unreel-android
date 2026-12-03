package io.github.uveshm003.unreel.feature.onboarding

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.uveshm003.unreel.core.ui.ExternalActivityButton

@Composable
internal fun BatteryGuidance() {
    val context = LocalContext.current
    val guide = remember { BatteryGuide.forDevice(Build.MANUFACTURER, Build.BRAND) }
    var exempt by remember(context) { mutableStateOf(context.batteryExemption()) }
    LifecycleResumeEffect(context) {
        exempt = context.batteryExemption()
        onPauseOrDispose { }
    }
    val status = when (exempt) {
        true -> R.string.battery_exempt
        false -> R.string.battery_optimised
        null -> R.string.battery_status_unknown
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(status),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
        Text(stringResource(guide.instructions))
        ExternalActivityButton(R.string.battery_open_settings, R.string.battery_no_settings) {
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        }
        ExternalActivityButton(R.string.battery_learn_more, R.string.battery_no_browser) {
            Intent(Intent.ACTION_VIEW, guide.url.toUri())
        }
    }
}

private fun Context.batteryExemption(): Boolean? = try {
    getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(packageName)
} catch (_: SecurityException) {
    null
}
