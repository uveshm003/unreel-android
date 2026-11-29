package io.github.uveshm003.unreel

import android.database.sqlite.SQLiteException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.uveshm003.unreel.core.data.ProtectionActivity
import io.github.uveshm003.unreel.core.data.ProtectionSettingsRepository
import io.github.uveshm003.unreel.core.model.ProtectedApp
import io.github.uveshm003.unreel.feature.apps.R.string as AppsStrings
import java.io.IOException
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
internal class ActivityViewModel @Inject constructor(
    private val activity: ProtectionActivity,
    private val exporter: DataExport,
    policies: ProtectionSettingsRepository,
) : ViewModel() {
    private val failures = Channel<Int>(Channel.CONFLATED)
    val errors = failures.receiveAsFlow()
    val summary = activity.summary.catch { error ->
        if (error !is IOException) throw error
        failures.send(AppsStrings.apps_load_failed)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val youtubePolicy = policies.settings.map { it[ProtectedApp.YouTube.packageName] }
        .distinctUntilChanged().catch { error ->
            if (error !is SQLiteException && error !is IllegalStateException && error !is IOException) throw error
            emit(null)
            failures.send(AppsStrings.apps_load_failed)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val exportResults = Channel<Boolean>(Channel.BUFFERED)
    val exports = exportResults.receiveAsFlow()
    fun export(uri: android.net.Uri) {
        viewModelScope.launch {
            val success = try {
                exporter.write(uri)
                true
            } catch (
                _: IOException,
            ) {
                false
            } catch (_: SecurityException) {
                false
            }
            exportResults.send(success)
        }
    }

    fun enable(value: Boolean) = save { activity.setEnabled(value) }
    fun setTime(start: Boolean, time: LocalTime) = save { activity.setTime(start, time) }

    private fun save(write: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                write()
            } catch (_: IOException) {
                failures.send(AppsStrings.apps_save_failed)
            }
        }
    }
}
