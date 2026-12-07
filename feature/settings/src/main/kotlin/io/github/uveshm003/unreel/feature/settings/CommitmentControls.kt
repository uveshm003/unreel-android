package io.github.uveshm003.unreel.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.uveshm003.unreel.core.data.CommitmentLock
import java.text.DateFormat
import java.time.Instant
import java.util.Date

@Composable
fun CommitmentControls(until: Instant?, extend: (Int) -> Unit, modifier: Modifier = Modifier) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf<Int?>(null) }
    Column(modifier) {
        if (until != null) {
            Text(
                stringResource(
                    R.string.settings_commitment_until,
                    DateFormat.getDateTimeInstance().format(Date.from(until)),
                ),
            )
        }
        TextButton(onClick = { choosing = true }) { Text(stringResource(R.string.settings_commitment)) }
        if (choosing) {
            val hours = selected
            val dismiss = {
                choosing = false
                selected = null
            }
            AlertDialog(
                onDismissRequest = dismiss,
                title = { Text(stringResource(R.string.settings_commitment)) },
                text = {
                    Column {
                        Text(stringResource(R.string.settings_commitment_detail))
                        if (hours == null) {
                            CommitmentLock.DURATIONS.forEach { duration ->
                                TextButton(onClick = { selected = duration }) {
                                    Text(stringResource(R.string.settings_commitment_hours, duration))
                                }
                            }
                        } else {
                            Text(stringResource(R.string.settings_commitment_hours, hours))
                        }
                    }
                },
                confirmButton = {
                    if (hours != null) {
                        TextButton(onClick = {
                            extend(hours)
                            dismiss()
                        }) {
                            Text(stringResource(R.string.settings_commitment_confirm))
                        }
                    }
                },
                dismissButton = { TextButton(onClick = dismiss) { Text(stringResource(android.R.string.cancel)) } },
            )
        }
    }
}
