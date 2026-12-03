package io.github.uveshm003.unreel.feature.schedule

import android.app.TimePickerDialog
import android.text.format.DateFormat
import android.widget.TimePicker
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.navigation
import io.github.uveshm003.unreel.core.data.FocusWindow
import io.github.uveshm003.unreel.core.designsystem.component.SettingsRow
import io.github.uveshm003.unreel.core.designsystem.component.UnreelCard
import io.github.uveshm003.unreel.core.ui.OverviewPage
import io.github.uveshm003.unreel.core.ui.TopLevelDestination
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.serialization.Serializable

@Serializable
data object ScheduleRoute : TopLevelDestination {
    override val label: Int get() = R.string.schedule_label
    override val icon: Int get() = R.drawable.ic_schedule
}

@Serializable
internal data object ScheduleOverview

fun NavGraphBuilder.scheduleScreen(
    window: () -> FocusWindow? = {
        FocusWindow()
    },
    enable: (Boolean) -> Unit = {},
    setTime: (Boolean, LocalTime) -> Unit = { _, _ -> },
    setDays: (Set<DayOfWeek>) -> Unit = {},
) {
    navigation<ScheduleRoute>(startDestination = ScheduleOverview) {
        composable<ScheduleOverview> { ScheduleScreen(window(), enable, setTime, setDays) }
    }
}

@Composable
internal fun ScheduleScreen(
    window: FocusWindow?,
    enable: (Boolean) -> Unit,
    setTime: (Boolean, LocalTime) -> Unit,
    setDays: (Set<DayOfWeek>) -> Unit = {},
) {
    OverviewPage(stringResource(ScheduleRoute.label), stringResource(R.string.schedule_description)) {
        if (window != null) {
            UnreelCard {
                SettingsRow(stringResource(R.string.schedule_daily), window.enabled, enable)
                RepeatDaysRow(window.days, setDays)
                TimeRow(true, window.start, setTime)
                TimeRow(false, window.end, setTime)
            }
            val detail = when {
                !window.enabled -> R.string.schedule_off
                window.start == window.end -> R.string.schedule_all_day
                window.start > window.end -> R.string.schedule_overnight
                else -> R.string.schedule_same_day
            }
            Text(stringResource(detail))
        }
    }
}

@Composable
private fun TimeRow(start: Boolean, time: LocalTime, setTime: (Boolean, LocalTime) -> Unit) {
    val context = LocalContext.current
    val use24 = DateFormat.is24HourFormat(context)
    val locale = LocalConfiguration.current.locales[0]
    val pattern = DateFormat.getBestDateTimePattern(locale, if (use24) "Hm" else "hm")
    val label = if (start) R.string.schedule_start else R.string.schedule_end
    var editing by rememberSaveable { mutableStateOf(false) }
    SettingsRow(stringResource(label), time.format(DateTimeFormatter.ofPattern(pattern, locale)), { editing = true })
    if (editing) {
        var draft by rememberSaveable { mutableIntStateOf(time.toSecondOfDay()) }
        val currentSetTime by rememberUpdatedState(setTime)
        DisposableEffect(context, use24) {
            val initial = LocalTime.ofSecondOfDay(draft.toLong())
            val dialog = object : TimePickerDialog(
                context,
                { _, hour, minute -> currentSetTime(start, LocalTime.of(hour, minute)) },
                initial.hour,
                initial.minute,
                use24,
            ) {
                override fun onTimeChanged(view: TimePicker, hourOfDay: Int, minute: Int) {
                    draft = LocalTime.of(hourOfDay, minute).toSecondOfDay()
                }
            }
            dialog.setTitle(label)
            dialog.setOnDismissListener { editing = false }
            dialog.show()
            onDispose {
                dialog.setOnDismissListener(null)
                dialog.dismiss()
            }
        }
    }
}
