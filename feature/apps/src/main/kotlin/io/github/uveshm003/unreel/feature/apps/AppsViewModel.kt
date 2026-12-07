package io.github.uveshm003.unreel.feature.apps

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.uveshm003.unreel.core.common.dispatchers.Dispatcher
import io.github.uveshm003.unreel.core.common.dispatchers.UnreelDispatchers
import io.github.uveshm003.unreel.core.data.ProtectionChangeError
import io.github.uveshm003.unreel.core.data.ProtectionSettingsRepository
import io.github.uveshm003.unreel.core.model.AppProtection
import io.github.uveshm003.unreel.core.model.ProtectedApp
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal data class AppsUiState(
    val policies: Map<String, AppProtection> = emptyMap(),
    val installed: Set<ProtectedApp>? = null,
    val readFailed: Boolean = false,
    val failedEdits: List<FailedPolicyEdit> = emptyList(),
)

internal class InstalledApps @Inject constructor(
    @ApplicationContext private val context: Context,
    @Dispatcher(UnreelDispatchers.IO) private val io: CoroutineDispatcher,
) {
    suspend fun read(): Set<ProtectedApp> = withContext(io) {
        ProtectedApp.entries.filterTo(mutableSetOf()) { app ->
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.packageManager.getPackageInfo(app.packageName, PackageManager.PackageInfoFlags.of(0))
                } else {
                    context.packageManager.getPackageInfo(app.packageName, 0)
                }
                true
            } catch (_: PackageManager.NameNotFoundException) {
                false
            }
        }
    }
}

@HiltViewModel
internal class AppsViewModel @Inject constructor(
    private val repository: ProtectionSettingsRepository,
    private val installedApps: InstalledApps,
) : ViewModel() {
    private val state = MutableStateFlow(AppsUiState())
    val uiState = state.asStateFlow()
    private val writes = Mutex()
    private var reader: Job? = null
    private var packageLookup: Job? = null

    init {
        retry()
    }

    fun retry() {
        reader?.cancel()
        reader = viewModelScope.launch {
            repository.settings.catch { error ->
                if (error !is IOException) throw error
                state.update { it.copy(policies = emptyMap(), readFailed = true) }
            }.collect { policies -> state.update { it.copy(policies = policies, readFailed = false) } }
        }
    }

    fun refreshInstalled() {
        packageLookup?.cancel()
        packageLookup = viewModelScope.launch {
            val installed = try {
                installedApps.read()
            } catch (_: SecurityException) {
                null
            }
            state.update { it.copy(installed = installed) }
        }
    }

    fun save(app: ProtectedApp, edit: PolicyEdit) {
        viewModelScope.launch {
            writes.withLock {
                val message = saveError(app, edit)
                state.update { current ->
                    val others = current.failedEdits.filterNot { it.app == app && it.edit::class == edit::class }
                    val failures = if (message == null) others else others + FailedPolicyEdit(app, edit, message)
                    current.copy(failedEdits = failures)
                }
            }
        }
    }

    private suspend fun saveError(app: ProtectedApp, edit: PolicyEdit): Int? = try {
        val result = when (edit) {
            is PolicyEdit.Level -> repository.setLevel(app.packageName, edit.value)
            is PolicyEdit.Budget -> repository.setBudget(app.packageName, edit.minutes)
            is PolicyEdit.AllowOne -> repository.setAllowOne(app.packageName, edit.enabled)
        }
        when (result.errorOrNull()) {
            ProtectionChangeError.InvalidBudget -> R.string.apps_invalid_budget
            ProtectionChangeError.CommitmentLocked -> R.string.apps_commitment_locked
            ProtectionChangeError.UnknownPackage -> R.string.apps_save_failed
            null -> null
        }
    } catch (_: IOException) {
        R.string.apps_save_failed
    }
}
