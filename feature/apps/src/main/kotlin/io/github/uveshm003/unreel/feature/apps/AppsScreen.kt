package io.github.uveshm003.unreel.feature.apps

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.uveshm003.unreel.core.designsystem.component.SettingsRow
import io.github.uveshm003.unreel.core.designsystem.component.UnreelCard
import io.github.uveshm003.unreel.core.model.AppProtection
import io.github.uveshm003.unreel.core.model.ProtectedApp
import io.github.uveshm003.unreel.core.model.ProtectionLevel

@Composable
internal fun AppsDestination(viewModel: AppsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshInstalled() }
    AppsScreen(state, viewModel::save, viewModel::retry) {
        FeedPreview()
    }
}

@Composable
internal fun AppsScreen(
    state: AppsUiState,
    save: (ProtectedApp, PolicyEdit) -> Unit,
    retry: () -> Unit,
    preview: @Composable () -> Unit = {},
) {
    Surface(modifier = Modifier.fillMaxSize()) {
        Box(contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier.widthIn(
                    max = 640.dp,
                ).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    stringResource(R.string.apps_label),
                    Modifier.semantics {
                        heading()
                    },
                    style = MaterialTheme.typography.headlineMedium,
                )
                preview()
                Text(stringResource(R.string.apps_description))
                when {
                    state.readFailed -> {
                        Text(
                            stringResource(R.string.apps_load_failed),
                            Modifier.semantics {
                                liveRegion =
                                    LiveRegionMode.Polite
                            },
                        )
                        TextButton(onClick = retry) { Text(stringResource(R.string.apps_retry)) }
                    }

                    state.policies.isEmpty() -> CircularProgressIndicator()

                    else -> listOf(ProtectedApp.YouTube, ProtectedApp.Instagram).forEach { app ->
                        val policy = state.policies.getValue(app.packageName)
                        AppPolicyCard(
                            app,
                            policy,
                            state.installed?.contains(app),
                            state.failedEdits.filter { it.app == app },
                            { save(app, it) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppPolicyCard(
    app: ProtectedApp,
    policy: AppProtection,
    installed: Boolean?,
    failedEdits: List<FailedPolicyEdit>,
    save: (PolicyEdit) -> Unit,
) {
    val name = app.name
    var editingLevel by rememberSaveable(app) { mutableStateOf(false) }
    var editingBudget by rememberSaveable(app) { mutableStateOf(false) }
    UnreelCard(modifier = Modifier.fillMaxWidth()) {
        AppHeader(app, installed)
        SettingsRow(stringResource(R.string.apps_level, name), stringResource(policy.level.label), {
            editingLevel = true
        })
        if (policy.level == ProtectionLevel.Budget) {
            SettingsRow(
                stringResource(
                    R.string.apps_budget,
                    name,
                ),
                stringResource(R.string.apps_minutes, policy.dailyBudgetMinutes),
                {
                    editingBudget =
                        true
                },
            )
        }
        SettingsRow(
            stringResource(R.string.apps_allow_one, name),
            policy.allowOneBlockScroll,
            { save(PolicyEdit.AllowOne(it)) },
            subtitle = stringResource(
                if (app ==
                    ProtectedApp.YouTube
                ) {
                    R.string.apps_youtube_allow_one
                } else {
                    R.string.apps_allow_one_body
                },
            ),
        )
        failedEdits.forEach { failure -> PolicySaveNotice(failure, save) }
    }
    if (editingLevel) {
        LevelPicker(name, policy.level, { editingLevel = false }) {
            editingLevel = false
            save(PolicyEdit.Level(it))
        }
    }
    if (editingBudget) {
        BudgetEditor(name, policy.dailyBudgetMinutes, { editingBudget = false }) {
            editingBudget = false
            save(PolicyEdit.Budget(it))
        }
    }
}

@Composable
private fun PolicySaveNotice(failure: FailedPolicyEdit, save: (PolicyEdit) -> Unit) {
    val setting = stringResource(failure.edit.label, failure.app.name)
    Column(Modifier.padding(horizontal = 16.dp)) {
        Text(
            stringResource(R.string.apps_field_error, setting, stringResource(failure.message)),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = MaterialTheme.colorScheme.error,
        )
        if (failure.message == R.string.apps_save_failed) {
            val value = when (val edit = failure.edit) {
                is PolicyEdit.Level -> stringResource(edit.value.label)
                is PolicyEdit.Budget -> stringResource(R.string.apps_minutes, edit.minutes)
                is PolicyEdit.AllowOne -> stringResource(if (edit.enabled) R.string.apps_on else R.string.apps_off)
            }
            TextButton(onClick = { save(failure.edit) }) {
                Text(stringResource(R.string.apps_retry_setting, setting, value))
            }
        }
    }
}

@Composable
private fun AppHeader(app: ProtectedApp, installed: Boolean?) {
    Row(
        Modifier.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val icon = if (app == ProtectedApp.Instagram) R.drawable.ic_instagram else R.drawable.ic_youtube
        Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(32.dp))
        Column(modifier = Modifier.semantics(mergeDescendants = true) { heading() }) {
            Text(app.name, style = MaterialTheme.typography.titleMedium)
            val status = when (installed) {
                true -> R.string.apps_installed
                false -> R.string.apps_not_installed
                null -> R.string.apps_install_unknown
            }
            Text(stringResource(status), style = MaterialTheme.typography.bodySmall)
            if (app == ProtectedApp.Instagram) {
                Text(stringResource(R.string.apps_instagram_status), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private val ProtectionLevel.label: Int get() = when (this) {
    ProtectionLevel.Off -> R.string.apps_off
    ProtectionLevel.Pause -> R.string.apps_pause
    ProtectionLevel.Budget -> R.string.apps_level_budget
    ProtectionLevel.HardBlock -> R.string.apps_block
}

@Composable
private fun LevelPicker(
    name: String,
    selected: ProtectionLevel,
    dismiss: () -> Unit,
    choose: (ProtectionLevel) -> Unit,
) {
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(stringResource(R.string.apps_level, name)) },
        text = {
            Column(Modifier.selectableGroup().verticalScroll(rememberScrollState())) {
                ProtectionLevel.entries.forEach { level ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(
                            min = 48.dp,
                        ).selectable(level == selected, role = Role.RadioButton) {
                            choose(level)
                        }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(level == selected, onClick = null)
                        Column {
                            Text(stringResource(level.label))
                            val description = when (level) {
                                ProtectionLevel.Off -> R.string.apps_off_body
                                ProtectionLevel.Pause -> R.string.apps_pause_body
                                ProtectionLevel.Budget -> R.string.apps_budget_body
                                ProtectionLevel.HardBlock -> R.string.apps_block_body
                            }
                            Text(stringResource(description), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = dismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@Composable
private fun BudgetEditor(name: String, initial: Int, dismiss: () -> Unit, save: (Int) -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial.toString()) }
    val minutes = text.toIntOrNull()?.takeIf { it in AppProtection.budgetRange }
    val validation = stringResource(R.string.apps_invalid_budget)
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(stringResource(R.string.apps_budget, name)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                label = { Text(stringResource(R.string.apps_budget_range)) },
                isError = minutes == null,
                modifier = Modifier.semantics { if (minutes == null) error(validation) },
                supportingText = if (minutes == null) {
                    { Text(validation) }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { minutes?.let(save) }),
            )
        },
        confirmButton = {
            TextButton(enabled = minutes != null, onClick = {
                minutes?.let(save)
            }) { Text(stringResource(R.string.apps_save)) }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}
