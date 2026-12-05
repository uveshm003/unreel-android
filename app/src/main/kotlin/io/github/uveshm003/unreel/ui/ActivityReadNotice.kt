package io.github.uveshm003.unreel.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.uveshm003.unreel.R
import io.github.uveshm003.unreel.core.ui.TopLevelDestination
import io.github.uveshm003.unreel.feature.home.HomeRoute
import io.github.uveshm003.unreel.feature.insights.InsightsRoute
import io.github.uveshm003.unreel.feature.schedule.ScheduleRoute

@Composable
internal fun ActivityReadNotice(
    destination: TopLevelDestination,
    summaryFailed: Boolean,
    policyFailed: Boolean,
    retry: () -> Unit,
) {
    val label = when {
        summaryFailed && destination == ScheduleRoute -> R.string.schedule_retry
        summaryFailed && (destination == HomeRoute || destination == InsightsRoute) -> R.string.activity_retry
        policyFailed && destination == HomeRoute -> R.string.policy_retry
        else -> return
    }
    TextButton(onClick = retry, modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
        Text(stringResource(label))
    }
}
