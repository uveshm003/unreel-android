package io.github.uveshm003.unreel.benchmark

import android.content.res.AssetManager
import androidx.benchmark.junit4.BenchmarkRule
import androidx.benchmark.junit4.measureRepeated
import androidx.test.platform.app.InstrumentationRegistry
import io.github.uveshm003.unreel.core.detection.DetectionEngine
import io.github.uveshm003.unreel.core.detection.DetectionEvent
import io.github.uveshm003.unreel.core.detection.DetectionInput
import io.github.uveshm003.unreel.core.detection.NodeBounds
import io.github.uveshm003.unreel.core.detection.NodeSnapshot
import io.github.uveshm003.unreel.core.detection.RulesParser
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class DetectionBenchmark(private val pkg: String, private val version: String, private val file: String) {
    @get:Rule val benchmark = BenchmarkRule()

    @Test
    fun detect() {
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        val engine = DetectionEngine(listOf(RulesParser.parse(assets.read("rules/$pkg.json"))))
        val root = JSONObject(assets.read("fixtures/$pkg/$version/$file")).snapshot()
        val input = DetectionInput(DetectionEvent.ContentChanged, pkg, version.toLong(), root)
        benchmark.measureRepeated { engine.detect(input) }
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}_{1}_{2}")
        fun fixtures(): List<Array<String>> {
            val assets = InstrumentationRegistry.getInstrumentation().context.assets
            return buildList {
                for (pkg in assets.list("fixtures").orEmpty()) {
                    for (version in assets.list("fixtures/$pkg").orEmpty()) {
                        for (file in assets.list("fixtures/$pkg/$version").orEmpty()) {
                            if (file.endsWith(".json")) add(arrayOf(pkg, version, file))
                        }
                    }
                }
            }.also { check(it.isNotEmpty()) { "Missing packaged detection fixtures" } }
        }
    }
}

private fun AssetManager.read(path: String) = open(path).bufferedReader().use { it.readText() }

private fun JSONObject.snapshot(): NodeSnapshot {
    val box = getJSONObject("bounds")
    val children = getJSONArray("children")
    return NodeSnapshot(
        viewIdResourceName = nullableString("viewIdResourceName"),
        className = nullableString("className"),
        contentDescription = nullableString("contentDescription"),
        isVisibleToUser = getBoolean("isVisibleToUser"),
        isScrollable = getBoolean("isScrollable"),
        isSelected = getBoolean("isSelected"),
        bounds = NodeBounds(box.getInt("left"), box.getInt("top"), box.getInt("right"), box.getInt("bottom")),
        children = List(children.length()) { children.getJSONObject(it).snapshot() },
    )
}

private fun JSONObject.nullableString(key: String) = if (isNull(key)) null else getString(key)
