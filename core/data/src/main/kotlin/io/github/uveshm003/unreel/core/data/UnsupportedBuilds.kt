package io.github.uveshm003.unreel.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import io.github.uveshm003.unreel.core.model.ProtectedApp
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** Optional report detail. Keep one numeric version per supported package. */
class UnsupportedBuilds @Inject constructor(private val store: DataStore<Preferences>) {
    suspend fun remember(app: ProtectedApp, version: Long) {
        val key = longPreferencesKey("last_unsupported_${app.packageName}")
        try {
            if (store.data.first()[key] != version) store.edit { it[key] = version }
        } catch (_: IOException) {
            // The compatibility check still applies if diagnostic storage is unavailable.
        }
    }

    suspend fun last(packageName: String): Long? = try {
        store.data.first()[longPreferencesKey("last_unsupported_$packageName")]
    } catch (_: IOException) {
        null
    }
}
