package io.github.uveshm003.unreel

import android.Manifest
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.os.Bundle
import android.os.SystemClock
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.view.descendants
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.uveshm003.unreel.widget.R as WidgetResources
import io.github.uveshm003.unreel.widget.ShortsWidgetReceiver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Exercise the same provider discovery, bind and RemoteViews rendering used by a launcher. */
@RunWith(AndroidJUnit4::class)
class ShortsWidgetHostTest {
    @Test
    fun aHostCanBindThePrivateReceiverAndReadTheActivitySummary() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val manager = AppWidgetManager.getInstance(context)
        val provider = manager.installedProviders.single {
            it.provider == android.content.ComponentName(context, ShortsWidgetReceiver::class.java)
        }
        val receiver = context.packageManager.getReceiverInfo(provider.provider, 0)
        assertEquals(false, receiver.exported)
        val host = AppWidgetHost(context, HOST_ID)
        val id = host.allocateAppWidgetId()
        val options = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, WIDTH)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, WIDTH)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, HEIGHT)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, HEIGHT)
        }
        try {
            instrumentation.uiAutomation.adoptShellPermissionIdentity(Manifest.permission.BIND_APPWIDGET)
            try {
                assertTrue(manager.bindAppWidgetIdIfAllowed(id, provider.provider, options))
            } finally {
                instrumentation.uiAutomation.dropShellPermissionIdentity()
            }
            checkHostSummary(host, id, provider)
        } finally {
            host.stopListening()
            host.deleteHost()
        }
    }

    private fun checkHostSummary(host: AppWidgetHost, id: Int, provider: AppWidgetProviderInfo) {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var view: AppWidgetHostView
            scenario.onActivity { activity ->
                host.startListening()
                // Launcher hosts inflate RemoteViews with platform widgets. AppCompat substitutes its own views.
                view = host.createView(activity.applicationContext, id, provider)
                val height = (HEIGHT * activity.resources.displayMetrics.density).toInt()
                activity.addContentView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height))
            }
            val timeout = SystemClock.elapsedRealtime() + TIMEOUT
            var summary = false
            while (!summary && SystemClock.elapsedRealtime() < timeout) {
                scenario.onActivity {
                    val card = view.findViewById<ViewGroup>(WidgetResources.id.widget_action)
                    summary = card?.hasOnClickListeners() == true && showsSummary(card)
                }
                if (!summary) SystemClock.sleep(POLL_MS)
            }
            assertTrue("Expected one clickable, labelled Shorts summary in the widget host", summary)
        }
    }

    private fun showsSummary(card: ViewGroup): Boolean {
        val label = card.contentDescription?.toString() ?: return false
        val lines = card.descendants.filterIsInstance<TextView>().map { it.text.toString() }.toList()
        return lines.size >= 2 && lines.all { it.isNotBlank() && label.contains(it) } && label.contains("Unreel")
    }

    private companion object {
        const val HOST_ID = 196804
        const val WIDTH = 220
        const val HEIGHT = 150
        const val POLL_MS = 100L
        const val TIMEOUT = 30_000L
    }
}
