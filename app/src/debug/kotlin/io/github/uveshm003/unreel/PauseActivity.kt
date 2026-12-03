package io.github.uveshm003.unreel

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import dagger.hilt.android.AndroidEntryPoint
import io.github.uveshm003.unreel.core.data.FeedPreviewRepository
import io.github.uveshm003.unreel.core.designsystem.component.PrimaryButton
import io.github.uveshm003.unreel.core.designsystem.component.SecondaryButton
import io.github.uveshm003.unreel.core.ui.OverviewPage
import io.github.uveshm003.unreel.feature.settings.SettingsViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay

@AndroidEntryPoint
class PauseActivity : AppCompatActivity() {
    private val settings by viewModels<SettingsViewModel>()

    @Inject lateinit var preview: FeedPreviewRepository
    private var readyAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        readyAt = savedInstanceState?.getLong("readyAt") ?: (SystemClock.elapsedRealtime() + PAUSE)
        setUnreelContent(settings) {
            var remaining by remember { mutableLongStateOf((readyAt - SystemClock.elapsedRealtime()).coerceAtLeast(0)) }
            LaunchedEffect(readyAt) {
                while (remaining > 0) {
                    delay(minOf(remaining, SECOND))
                    remaining = (readyAt - SystemClock.elapsedRealtime()).coerceAtLeast(0)
                }
            }
            PauseScreen(remaining, leave = ::finish, allow = {
                preview.allowFiveMinutes()
                finish()
            })
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putLong("readyAt", readyAt)
        super.onSaveInstanceState(outState)
    }
}

@Composable
internal fun PauseScreen(remaining: Long, leave: () -> Unit, allow: () -> Unit) {
    OverviewPage(
        stringResource(R.string.pause_title),
        stringResource(R.string.pause_body),
        Modifier.safeDrawingPadding(),
    ) {
        if (remaining > 0) {
            // The instructions describe the wait. Keep individual ticks out of screen-reader announcements.
            Text(
                stringResource(R.string.pause_wait, (remaining + SECOND - 1) / SECOND),
                Modifier.clearAndSetSemantics {
                },
            )
        } else {
            Text(stringResource(R.string.pause_ready), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        PrimaryButton(stringResource(R.string.pause_leave), leave)
        SecondaryButton(stringResource(R.string.pause_allow), allow, enabled = remaining == 0L)
    }
}

private const val SECOND = 1_000L
private const val PAUSE = 10 * SECOND
