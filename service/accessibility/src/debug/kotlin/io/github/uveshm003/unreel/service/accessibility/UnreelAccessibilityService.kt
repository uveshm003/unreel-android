package io.github.uveshm003.unreel.service.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import dagger.hilt.android.AndroidEntryPoint
import io.github.uveshm003.unreel.core.common.dispatchers.Dispatcher
import io.github.uveshm003.unreel.core.common.dispatchers.UnreelDispatchers
import io.github.uveshm003.unreel.core.data.FeedPreviewRepository
import io.github.uveshm003.unreel.core.detection.DetectionEvent
import io.github.uveshm003.unreel.core.model.ProtectedApp
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@AndroidEntryPoint
internal class UnreelAccessibilityService : AccessibilityService() {
    @Inject lateinit var preview: FeedPreviewRepository

    @Inject lateinit var session: FeedSession

    @Inject lateinit var guard: FeedGuard

    @Inject
    @Dispatcher(UnreelDispatchers.IO)
    lateinit var io: CoroutineDispatcher
    private var incoming: Channel<WindowEvent?>? = null
    private var batch: ContentEventBatch? = null
    private var worker: Job? = null
    private var latest: WindowEvent? = null
    private val generation = AtomicLong()
    private val consumer = Mutex()
    private val deviceChanges = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> invalidateWindow()

                Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_TIME_CHANGED -> {
                    latest = latest?.copy(generation = generation.incrementAndGet())
                    recheck()
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        disconnect()
        val events = Channel<WindowEvent?>(Channel.CONFLATED)
        registerReceiver(
            deviceChanges,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            },
        )
        batch = ContentEventBatch(CoroutineScope(Dispatchers.Main.immediate), { events.trySend(it) })
        incoming = events
        preview.connectionChanged(true)
        worker = CoroutineScope(io).launch {
            // A reconnect can arrive while the old connection is finishing its last disk write.
            consumer.withLock {
                try {
                    consume(events)
                } finally {
                    withContext(NonCancellable) { finishObservation() }
                }
            }
        }
    }

    private suspend fun consume(events: Channel<WindowEvent?>): Unit = coroutineScope {
        val timing = EventTiming()
        var monitor: Job? = null
        var canActAt = 0L
        var deadline: Job? = null
        try {
            for (event in events) {
                deadline?.cancel()
                if (event != null && monitor?.isActive != true) {
                    // Resubscribe on the next observation after a transient storage error.
                    monitor = launch { monitorControls(events) }
                }
                val now = SystemClock.elapsedRealtime()
                val action = when {
                    event == null -> {
                        finishObservation()
                        null
                    }

                    now < canActAt -> FeedAction.Allow(canActAt - now)

                    else -> timing.measure { handleSafely(event, now) }
                }
                when (action) {
                    is FeedAction.Allow -> deadline = launch(Dispatchers.Main.immediate) {
                        delay(action.checkAfterMillis)
                        if (event?.generation == generation.get()) recheck()
                    }

                    FeedAction.Exit, FeedAction.Pause -> canActAt = SystemClock.elapsedRealtime() + COOLDOWN_MS

                    null -> Unit
                }
            }
        } finally {
            deadline?.cancel()
            monitor?.cancel()
        }
    }

    private suspend fun monitorControls(events: Channel<WindowEvent?>) {
        combine(preview.protectionAllowed, session.controls) { consent, _ -> consent }
            .catch { if (it !is IOException) throw it }
            .collect { consent ->
                withContext(Dispatchers.Main.immediate) {
                    if (incoming === events) {
                        if (consent) recheck() else invalidateWindow()
                    }
                }
            }
    }

    private suspend fun handleSafely(event: WindowEvent, now: Long): FeedAction? = try {
        handle(event, now)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: SecurityException) {
        finishObservation()
        null
    } catch (_: IllegalStateException) {
        finishObservation()
        null
    } catch (_: IOException) {
        finishObservation()
        null
    }

    private suspend fun finishObservation() {
        try {
            session.leave()
        } catch (_: IOException) {
            // Keep confirmed counts pending for the next successful write.
        }
    }

    private suspend fun handle(event: WindowEvent, now: Long): FeedAction? {
        if (event.generation != generation.get()) return null
        return if (isInteractive() && preview.mayProtectNow() && guard.shouldBlock(event) { rootInActiveWindow }) {
            val action = session.visit(event.generation, now, preview.remainingPass())
            when {
                action is FeedAction.Allow -> action
                exitViewer(event, action) -> action
                else -> null
            }
        } else {
            session.leave()
            null
        }
    }

    private suspend fun exitViewer(event: WindowEvent, action: FeedAction): Boolean {
        val confirmed = event.generation == generation.get() && preview.mayProtectNow() &&
            guard.shouldBlock(event) { rootInActiveWindow }
        if (!confirmed || session.decision(preview.remainingPass()) != action) return false
        // Interrupt and window callbacks run on main. Check freshness again after all suspended reads.
        return withContext(Dispatchers.Main.immediate) {
            val current = preview.mayProtectNow() && latest === event &&
                isInteractive() && stillActive(event)
            if (!current || !performGlobalAction(GLOBAL_ACTION_BACK)) return@withContext false
            try {
                if (action == FeedAction.Pause) {
                    startActivity(Intent(PAUSE_ACTION).setPackage(packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            } catch (_: ActivityNotFoundException) {
                // The system already left the viewer even if the pause activity is unavailable.
            } finally {
                // Record the confirmed Back before dispatching to a worker that might have been cancelled.
                session.exited()
            }
            true
        }
    }

    private fun isInteractive(): Boolean = getSystemService(android.os.PowerManager::class.java)?.isInteractive == true

    private fun stillActive(event: WindowEvent): Boolean {
        val root = rootInActiveWindow ?: return false
        return try {
            root.windowId == event.window && root.packageName?.toString() == event.app.packageName
        } finally {
            root.recycle()
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.packageName?.toString() != ProtectedApp.YouTube.packageName) return
        val kind = when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> DetectionEvent.WindowStateChanged
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> DetectionEvent.ContentChanged
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> DetectionEvent.ViewScrolled
            else -> return
        }
        if (event.windowId != latest?.window || kind == DetectionEvent.WindowStateChanged) {
            generation.incrementAndGet()
        }
        val observed = WindowEvent(ProtectedApp.YouTube, event.windowId, kind, generation.get())
        latest = observed
        batch?.offer(observed)
    }

    private fun recheck() {
        val previous = latest ?: return
        latest = previous.copy(kind = DetectionEvent.ContentChanged)
        batch?.immediate(latest)
    }

    private fun invalidateWindow() {
        generation.incrementAndGet()
        latest = null
        batch?.immediate(null)
    }

    override fun onInterrupt() = invalidateWindow()

    override fun onUnbind(intent: Intent?): Boolean {
        disconnect()
        return super.onUnbind(intent)
    }
    override fun onDestroy() {
        disconnect()
        super.onDestroy()
    }

    private fun disconnect() {
        invalidateWindow()
        if (incoming != null) unregisterReceiver(deviceChanges)
        worker?.cancel()
        incoming?.close()
        incoming = null
        batch = null
        preview.connectionChanged(false)
    }

    private companion object {
        const val PAUSE_ACTION = "io.github.uveshm003.unreel.PAUSE_SHORTS"
        const val COOLDOWN_MS = 1_200L
    }
}
