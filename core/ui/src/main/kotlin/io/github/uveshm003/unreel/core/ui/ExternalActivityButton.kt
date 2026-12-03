package io.github.uveshm003.unreel.core.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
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
fun ExternalActivityButton(
    @StringRes label: Int,
    @StringRes fallback: Int,
    modifier: Modifier = Modifier,
    intent: () -> Intent,
) {
    val context = LocalContext.current
    var failed by rememberSaveable { mutableStateOf(false) }
    Column(modifier) {
        SecondaryButton(stringResource(label), { failed = !context.openActivity(intent()) })
        if (failed) Text(stringResource(fallback), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}

private fun Context.openActivity(intent: Intent): Boolean = try {
    startActivity(intent)
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}
