package io.github.uveshm003.unreel.feature.schedule

import android.icu.text.ListFormatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.uveshm003.unreel.core.designsystem.component.SettingsRow
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.time.temporal.WeekFields

private val daySaver = Saver<Set<DayOfWeek>, IntArray>(
    save = { days -> days.map { it.value }.toIntArray() },
    restore = { values -> values.mapTo(mutableSetOf(), DayOfWeek::of) },
)

@Composable
internal fun RepeatDaysRow(days: Set<DayOfWeek>, save: (Set<DayOfWeek>) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val first = WeekFields.of(locale).firstDayOfWeek
    val ordered = DayOfWeek.values().indices.map { first.plus(it.toLong()) }
    val selected = ordered.filter { it in days }
    val summary = when (selected.size) {
        ordered.size -> stringResource(R.string.schedule_every_day)
        0 -> stringResource(R.string.schedule_no_days)
        else -> ListFormatter.getInstance(locale).format(selected.map { it.getDisplayName(TextStyle.SHORT, locale) })
    }
    var open by rememberSaveable { mutableStateOf(false) }
    SettingsRow(stringResource(R.string.schedule_repeat), summary, { open = true })
    if (open) {
        var draft by rememberSaveable(stateSaver = daySaver) { mutableStateOf(days) }
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(stringResource(R.string.schedule_repeat)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    ordered.forEach { day ->
                        DayChoice(day.getDisplayName(TextStyle.FULL_STANDALONE, locale), day in draft) {
                            draft = if (it) draft + day else draft - day
                        }
                    }
                    if (draft.isEmpty()) {
                        Text(
                            stringResource(R.string.schedule_choose_day),
                            Modifier.semantics {
                                liveRegion =
                                    LiveRegionMode.Polite
                            },
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { open = false }) { Text(stringResource(android.R.string.cancel)) }
            },
            confirmButton = {
                TextButton(enabled = draft.isNotEmpty(), onClick = {
                    save(draft)
                    open = false
                }) {
                    Text(stringResource(R.string.schedule_save))
                }
            },
        )
    }
}

@Composable
private fun DayChoice(label: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Checkbox, onValueChange = change),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Checkbox(checked, onCheckedChange = null)
        Text(label)
    }
}
