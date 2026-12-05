package io.github.uveshm003.unreel.feature.home

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.navigation
import io.github.uveshm003.unreel.core.data.FeedDay
import io.github.uveshm003.unreel.core.designsystem.component.PrimaryButton
import io.github.uveshm003.unreel.core.designsystem.component.SecondaryButton
import io.github.uveshm003.unreel.core.model.AppProtection
import io.github.uveshm003.unreel.core.model.ProtectionLevel
import io.github.uveshm003.unreel.core.ui.MetricCard
import io.github.uveshm003.unreel.core.ui.OverviewPage
import io.github.uveshm003.unreel.core.ui.TopLevelDestination
import io.github.uveshm003.unreel.core.ui.durationLabel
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
    MetricCard(
        label = stringResource(R.string.home_time),
        value = today?.let { durationLabel(it.viewingMillis) } ?: "—",
    ) {
        if (today != null) {
            Text(stringResource(R.string.home_exit_count, today.exits))
            if (policy?.level == ProtectionLevel.Budget) {
                val remaining = policy.remainingBudgetMillis(today.viewingMillis)
                Text(stringResource(R.string.home_budget_left, durationLabel(remaining)))
            }
        }
    }
}
