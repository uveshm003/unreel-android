package io.github.uveshm003.unreel.service.accessibility

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.uveshm003.unreel.core.detection.DetectionRules
import io.github.uveshm003.unreel.core.detection.RulesParser
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** First accessed by the compatibility check on IO or by the service worker. */
@Singleton
internal class RulesRepository @Inject constructor(@ApplicationContext context: Context) {
    val byPackage: Map<String, DetectionRules> by lazy {
        val assets = context.assets
        try {
            loadRules(assets.list("rules").orEmpty().asList()) { name ->
                assets.open("rules/$name").bufferedReader().use { it.readText() }
            }
        } catch (_: IOException) {
            Log.w(TAG, "Bundled rules directory is unavailable")
            emptyMap()
        }
    }
}

internal fun loadRules(names: List<String>, read: (String) -> String): Map<String, DetectionRules> = buildMap {
    for (name in names.filter { it.endsWith(".json") }) {
        try {
            val rules = RulesParser.parse(read(name))
            require(name == "${rules.packageName}.json")
            put(rules.packageName, rules)
        } catch (_: IllegalArgumentException) {
            Log.w(TAG, "Invalid bundled rule file: $name")
        } catch (_: IOException) {
            Log.w(TAG, "Unreadable bundled rule file: $name")
        }
    }
}

private const val TAG = "UnreelRules"
