package io.github.uveshm003.unreel.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.navigation
import io.github.uveshm003.unreel.core.data.FeedDay
import io.github.uveshm003.unreel.core.designsystem.component.PrimaryButton
import io.github.uveshm003.unreel.core.designsystem.component.SecondaryButton
import io.github.uveshm003.unreel.core.model.AppProtection
import io.github.uveshm003.unreel.core.model.ProtectionLevel
import io.github.uveshm003.unreel.core.ui.OverviewPage
import io.github.uveshm003.unreel.core.ui.TopLevelDestination
import java.util.concurrent.TimeUnit
import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute : TopLevelDestination {
    override val label: Int get() = R.string.home_label
    override val icon: Int get() = R.drawable.ic_home
}

@Serializable
internal data object HomeOverview

fun NavGraphBuilder.homeScreen(
    today: () -> FeedDay? = {
        null
    },
    openApps: () -> Unit = {},
    policy: () -> AppProtection? = { null },
    openInsights: () -> Unit = {},
    status: @Composable () -> Unit = {},
) {
    navigation<HomeRoute>(startDestination = HomeOverview) {
        composable<HomeOverview> { HomeScreen(today(), policy(), openApps, openInsights, status) }
    }
}

@Composable
internal fun HomeScreen(
    today: FeedDay?,
    policy: AppProtection?,
    openApps: () -> Unit,
    openInsights: () -> Unit,
    status: @Composable () -> Unit,
) {
    OverviewPage(stringResource(HomeRoute.label), stringResource(R.string.home_description)) {
        status()
        PrimaryButton(stringResource(R.string.home_manage), openApps)
        DailySummary(today, policy)
        SecondaryButton(stringResource(R.string.home_insights), openInsights)
    }
}

@Composable
private fun DailySummary(today: FeedDay?, policy: AppProtection?) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.home_time), style = MaterialTheme.typography.labelLarge)
            Text(today?.let { durationLabel(it.viewingMillis) } ?: "—", style = MaterialTheme.typography.headlineMedium)
            if (today != null) {
                Text(stringResource(R.string.home_exit_count, today.exits))
                if (policy?.level == ProtectionLevel.Budget) {
                    val remaining = policy.remainingBudgetMillis(today.viewingMillis)
                    Text(stringResource(R.string.home_budget_left, durationLabel(remaining)))
                }
            }
        }
    }
}

@Composable
private fun durationLabel(millis: Long): String {
    val minutes = TimeUnit.MILLISECONDS.toMinutes(millis)
    val seconds = TimeUnit.MILLISECONDS.toSeconds(millis) - TimeUnit.MINUTES.toSeconds(minutes)
    return when {
        seconds == 0L -> stringResource(R.string.home_minutes, minutes)
        minutes == 0L -> stringResource(R.string.home_seconds, seconds)
        else -> stringResource(R.string.home_min_sec, minutes, seconds)
    }
}
