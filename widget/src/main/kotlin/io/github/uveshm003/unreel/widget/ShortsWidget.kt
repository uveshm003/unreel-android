package io.github.uveshm003.unreel.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import io.github.uveshm003.unreel.core.data.FeedDay
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first

class ShortsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ShortsWidget()

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, manager, appWidgetIds)
        observePinnedWidgets(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java).updates().stop()
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface WidgetEntryPoint {
    fun updates(): WidgetUpdates
}

internal class ShortsWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val service = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java).updates()
        val updates: Flow<FeedDay?> = service.totals
        val days = updates.catch {
            if (it !is IOException) throw it
            emit(null)
        }
        val initial = days.first()
        val localized = ContextCompat.getContextForLanguage(context)
        val openApp = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
            PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE)
        }
        provideContent {
            val day by days.collectAsState(initial)
            WidgetContent(localized, day, openApp)
        }
    }
}

@Composable
private fun WidgetContent(context: Context, day: FeedDay?, openApp: PendingIntent?) {
    val labels = WidgetLabels.from(context, day)
    val largeText = context.resources.configuration.fontScale >= LARGE_FONT
    val roomy = LocalSize.current.height >= 160.dp
    val showExits = !largeText || roomy
    val card = RemoteViews(context.packageName, R.layout.widget_action).apply {
        setContentDescription(R.id.widget_action, labels.description)
        setOnClickPendingIntent(R.id.widget_action, openApp)
    }
    AndroidRemoteViews(card, R.id.widget_content, GlanceModifier.fillMaxSize()) {
        val color = ColorProvider(
            day = Color(context.getColor(R.color.widget_text_light)),
            night = Color(context.getColor(R.color.widget_text_dark)),
        )
        Column(
            GlanceModifier.fillMaxSize().padding(if (roomy) 16.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(labels.title, style = TextStyle(color = color, fontSize = 14.sp, fontWeight = FontWeight.Medium))
            if (roomy) Spacer(GlanceModifier.height(4.dp))
            val size = if (roomy && !largeText) 32.sp else 24.sp
            Text(labels.duration, style = TextStyle(color = color, fontSize = size, fontWeight = FontWeight.Bold))
            if (labels.exits != null && showExits) {
                if (roomy) Spacer(GlanceModifier.height(4.dp))
                Text(labels.exits, style = TextStyle(color = color, fontSize = 16.sp))
            }
        }
    }
}

private const val LARGE_FONT = 1.5f
