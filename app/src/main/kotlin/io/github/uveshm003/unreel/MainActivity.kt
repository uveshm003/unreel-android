package io.github.uveshm003.unreel

import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import io.github.uveshm003.unreel.core.data.UnsupportedBuilds
import io.github.uveshm003.unreel.feature.onboarding.OnboardingGate
import io.github.uveshm003.unreel.feature.settings.CommitmentControls
import io.github.uveshm003.unreel.feature.settings.SettingsScreen
import io.github.uveshm003.unreel.feature.settings.SettingsViewModel
import io.github.uveshm003.unreel.ui.ActivityReadNotice
import io.github.uveshm003.unreel.ui.UnreelApp
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    @Inject lateinit var unsupportedBuilds: UnsupportedBuilds

    private val activity by viewModels<ActivityViewModel>()
    private val settings by viewModels<SettingsViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setUnreelContent(settings) { state ->
            OnboardingGate {
                val summary by activity.summary.collectAsStateWithLifecycle()
                val youtubePolicy by activity.youtubePolicy.collectAsStateWithLifecycle()
                androidx.compose.runtime.LaunchedEffect(activity) {
                    activity.errors.collect { message ->
                        android.widget.Toast.makeText(
                            this@MainActivity,
                            message,
                            android.widget.Toast.LENGTH_LONG,
                        ).show()
                    }
                }
                UnreelApp(
                    summary = summary.value,
                    youtubePolicy = youtubePolicy.value,
                    readStatus = { destination ->
                        ActivityReadNotice(destination, summary.failed, youtubePolicy.failed, activity::retryReads)
                    },
                    enableSchedule = activity::enable,
                    setTime = activity::setTime,
                    setDays = activity::setDays,
                    protectionStatus = { io.github.uveshm003.unreel.feature.apps.FeedPreview() },
                ) {
                    val exportStatus by activity.exportStatus.collectAsStateWithLifecycle()
                    SettingsScreen(
                        state,
                        BuildConfig.VERSION_NAME,
                        settings::setTheme,
                        settings::setDynamicColor,
                        settings::retry,
                        export = activity::export,
                        exportStatus = exportStatus,
                        commitmentControls = {
                            val lock by activity.commitment.collectAsStateWithLifecycle()
                            CommitmentControls(lock.value, activity::extendCommitment)
                        },
                        requestReset = activity::requestReset,
                        lastUnsupportedBuild = unsupportedBuilds::last,
                    )
                }
            }
        }
    }
}
