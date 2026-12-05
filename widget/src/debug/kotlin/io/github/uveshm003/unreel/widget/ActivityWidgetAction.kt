package io.github.uveshm003.unreel.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.uveshm003.unreel.core.designsystem.component.SecondaryButton

@Composable
fun ActivityWidgetAction() {
    val context = LocalContext.current
    val manager = context.getSystemService(AppWidgetManager::class.java) ?: return
    WidgetPinButton { context.requestActivityWidget(manager) }
}

@Composable
internal fun WidgetPinButton(request: () -> Boolean) {
    var showInstructions by rememberSaveable { mutableStateOf(false) }
    SecondaryButton(stringResource(R.string.widget_add), { showInstructions = !request() })
    if (showInstructions) {
        Text(stringResource(R.string.widget_add_manually), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}

private fun Context.requestActivityWidget(manager: AppWidgetManager): Boolean = try {
    manager.isRequestPinAppWidgetSupported &&
        manager.requestPinAppWidget(ComponentName(this, ShortsWidgetReceiver::class.java), null, null)
} catch (_: IllegalStateException) {
    false
} catch (_: SecurityException) {
    false
}
