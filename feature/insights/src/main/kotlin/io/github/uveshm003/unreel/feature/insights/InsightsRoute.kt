package io.github.uveshm003.unreel.feature.insights

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.navigation
import io.github.uveshm003.unreel.core.data.FeedDay
import io.github.uveshm003.unreel.core.designsystem.component.UnreelCard
import io.github.uveshm003.unreel.core.ui.MetricCard
import io.github.uveshm003.unreel.core.ui.OverviewPage
import io.github.uveshm003.unreel.core.ui.TopLevelDestination
import io.github.uveshm003.unreel.core.ui.durationLabel
import java.time.format.DateTimeFormatter
import kotlinx.serialization.Serializable

@Serializable
data object InsightsRoute : TopLevelDestination {
    override val label: Int get() = R.string.insights_label
    override val icon: Int get() = R.drawable.ic_insights
}

@Serializable
internal data object InsightsOverview

fun NavGraphBuilder.insightsScreen(days: () -> List<FeedDay>? = { null }) = insightsScreen(days) {}

fun NavGraphBuilder.insightsScreen(days: () -> List<FeedDay>?, widgetAction: @Composable () -> Unit) {
    navigation<InsightsRoute>(startDestination = InsightsOverview) {
        composable<InsightsOverview> { InsightsScreen(days(), widgetAction) }
    }
}

@Composable
internal fun InsightsScreen(days: List<FeedDay>?, widgetAction: @Composable () -> Unit = {}) {
    var weekly by rememberSaveable { mutableStateOf(true) }
    OverviewPage(stringResource(InsightsRoute.label), stringResource(R.string.insights_description)) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf(R.string.insights_today, R.string.insights_week).forEachIndexed { index, label ->
                val isWeek = label == R.string.insights_week
                SegmentedButton(
                    selected = weekly == isWeek,
                    onClick = { weekly = isWeek },
                    shape = SegmentedButtonDefaults.itemShape(index, count = 2),
                ) { Text(stringResource(label)) }
            }
        }
        val period = if (weekly) days else days?.take(1)
        ActivitySummary(period)
        if (period != null) {
            if (period.none { it.exits > 0 || it.viewingMillis > 0 }) {
                Text(stringResource(if (weekly) R.string.insights_empty_week else R.string.insights_empty_today))
            } else if (weekly) {
                DailyBreakdown(period)
            }
        }
        widgetAction()
    }
}

@Composable
private fun ActivitySummary(days: List<FeedDay>?) {
    MetricCard(
        label = stringResource(R.string.insights_time),
        value = days?.let { durationLabel(it.sumOf(FeedDay::viewingMillis)) } ?: "—",
    ) {
        if (days != null) {
            val exits = days.sumOf(FeedDay::exits)
            Text(pluralStringResource(R.plurals.insights_exits, exits, exits))
        }
    }
}

@Composable
private fun DailyBreakdown(days: List<FeedDay>) {
    val locale = LocalConfiguration.current.locales[0]
    val format = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EMMMd"), locale)
    val peak = days.maxOf(FeedDay::viewingMillis).coerceAtLeast(1)
    UnreelCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                stringResource(R.string.insights_by_day),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            days.forEach { day ->
                ActivityDay(day, day.date.format(format), day.viewingMillis.toFloat() / peak)
            }
        }
    }
}

@Composable
private fun ActivityDay(day: FeedDay, date: String, fraction: Float) {
    Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(date, Modifier.padding(end = 8.dp), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(
                    R.string.insights_day,
                    durationLabel(day.viewingMillis),
                    pluralStringResource(R.plurals.insights_exit_count, day.exits, day.exits),
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Box(Modifier.fillMaxWidth().height(5.dp).background(MaterialTheme.colorScheme.outlineVariant, CircleShape)) {
            Box(
                Modifier.fillMaxWidth(fraction).fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
            )
        }
    }
}
