package io.github.uveshm003.unreel.core.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged

class DeviceDates @Inject constructor(@ApplicationContext context: Context, clock: Clock) {
    val changes = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(LocalDate.now(clock))
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        // This receiver subscribes exclusively to system calendar broadcasts.
        context.registerReceiver(receiver, filter)
        try {
            send(LocalDate.now(clock))
            awaitClose()
        } finally {
            context.unregisterReceiver(receiver)
        }
    }.conflate().distinctUntilChanged()
}
