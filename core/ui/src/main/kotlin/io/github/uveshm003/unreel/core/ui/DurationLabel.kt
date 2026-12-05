package io.github.uveshm003.unreel.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import java.util.concurrent.TimeUnit

@Composable
fun durationLabel(millis: Long): String {
    val minutes = TimeUnit.MILLISECONDS.toMinutes(millis)
    val seconds = TimeUnit.MILLISECONDS.toSeconds(millis) - TimeUnit.MINUTES.toSeconds(minutes)
    return when {
        millis in 1 until TimeUnit.SECONDS.toMillis(1) -> stringResource(R.string.duration_under_second)
        seconds == 0L -> stringResource(R.string.duration_minutes, minutes)
        minutes == 0L -> stringResource(R.string.duration_seconds, seconds)
        else -> stringResource(R.string.duration_min_sec, minutes, seconds)
    }
}
