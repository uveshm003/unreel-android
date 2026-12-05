package io.github.uveshm003.unreel.benchmark

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import androidx.benchmark.junit4.BenchmarkRule
import androidx.benchmark.junit4.measureRepeated
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import io.github.uveshm003.unreel.core.detection.NodeSnapshot
import io.github.uveshm003.unreel.service.accessibility.WindowSnapshot
import org.junit.Rule
import org.junit.Test

/** A fixed, content-free window comparable in size to the recorded 85- and 98-node Shorts viewers. */
class SnapshotBenchmarkActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        repeat(ROWS) {
            val row = LinearLayout(this).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES }
            repeat(COLUMNS) {
                val cell = View(this).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES }
                row.addView(cell, LinearLayout.LayoutParams(0, -1, 1f))
            }
            column.addView(row, LinearLayout.LayoutParams(-1, 0, 1f))
        }
        setContentView(column)
    }

    companion object {
        const val ROWS = 9
        const val COLUMNS = 9
    }
}

class SnapshotBenchmark {
    @get:Rule val benchmark = BenchmarkRule()

    @Test
    fun readFeedSizedWindow() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        ActivityScenario.launch(SnapshotBenchmarkActivity::class.java).use {
            instrumentation.waitForIdleSync()
            val automation = instrumentation.uiAutomation
            automation.waitForIdle(IDLE_INTERVAL_MS, IDLE_TIMEOUT_MS)
            val root = checkNotNull(automation.rootInActiveWindow)
            try {
                check(root.packageName == instrumentation.context.packageName)
                val builder = WindowSnapshot()
                val sample = checkNotNull(builder.read(root))
                check(sample.countNodes() >= SnapshotBenchmarkActivity.ROWS * SnapshotBenchmarkActivity.COLUMNS)
                benchmark.measureRepeated { checkNotNull(builder.read(root)) }
            } finally {
                root.recycle()
            }
        }
    }
}

private fun NodeSnapshot.countNodes(): Int = 1 + children.sumOf { it.countNodes() }

private const val IDLE_INTERVAL_MS = 100L
private const val IDLE_TIMEOUT_MS = 5_000L
