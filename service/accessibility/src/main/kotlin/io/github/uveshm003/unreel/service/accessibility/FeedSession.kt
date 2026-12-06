package io.github.uveshm003.unreel.service.accessibility

import io.github.uveshm003.unreel.core.data.FeedDay
import io.github.uveshm003.unreel.core.data.ProtectionActivity
import io.github.uveshm003.unreel.core.data.ProtectionSettingsRepository
import io.github.uveshm003.unreel.core.model.AppProtection
import io.github.uveshm003.unreel.core.model.ProtectedApp
import io.github.uveshm003.unreel.core.model.ProtectionLevel
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import javax.inject.Inject
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

internal sealed interface FeedAction {
    data object Exit : FeedAction
    data object Pause : FeedAction
    data class Allow(val checkAfterMillis: Long) : FeedAction
}

/** Accessed only by the service's ordered event consumer. A reading never spans two window sessions. */
internal class FeedSession @Inject constructor(
    private val activity: ProtectionActivity,
    policies: ProtectionSettingsRepository,
    private val clock: Clock,
) {
    private data class Observation(val window: Long, val elapsed: Long, val time: ZonedDateTime)

    private val youtubePolicy = policies.settings.map { it.getValue(ProtectedApp.YouTube.packageName) }
        .distinctUntilChanged()
    val controls = combine(activity.window, youtubePolicy) { window, policy -> window to policy }
    private var lastSeen: Observation? = null
    private val pending = mutableMapOf<LocalDate, FeedDay>()

    suspend fun leave() {
        lastSeen = null
        persist()
    }

    suspend fun visit(id: Long, elapsed: Long, passRemaining: Long): FeedAction {
        val now = ZonedDateTime.now(clock)
        val current = Observation(id, elapsed, now)
        lastSeen?.let { previous ->
            if (previous.window == id && previous.time.zone == now.zone) {
                accumulate(previous, current)
            } else {
                leave()
            }
        }
        lastSeen = current
        if (pending.values.sumOf(FeedDay::viewingMillis) >= CHECKPOINT) persist()
        return decision(passRemaining)
    }

    private fun accumulate(previous: Observation, current: Observation) {
        val interval = (current.elapsed - previous.elapsed).coerceAtLeast(0)
        val today = current.time.toLocalDate()
        val earlier = previous.time.toLocalDate()
        when (earlier) {
            today -> add(today, interval)

            today.minusDays(1) -> {
                val midnight = today.atStartOfDay(current.time.zone)
                val afterMidnight = minOf(interval, Duration.between(midnight, current.time).toMillis())
                add(earlier, interval - afterMidnight)
                add(today, afterMidnight)
            }
        }
    }

    suspend fun decision(passRemaining: Long): FeedAction {
        val state = activity.snapshot()
        val policy = youtubePolicy.first()
        val now = ZonedDateTime.now(clock)
        val today = state.days.first()
        val used = today.viewingMillis + (pending[today.date]?.viewingMillis ?: 0L)
        if (state.window.contains(now)) return FeedAction.Exit
        val action = choose(policy, used, passRemaining)
        return if (action is FeedAction.Allow) {
            val midnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
            val nextDay = Duration.between(now, midnight).toMillis().coerceAtLeast(1)
            val focus = if (state.window.enabled) state.window.nextStartCheckMillis(now) else Long.MAX_VALUE
            FeedAction.Allow(minOf(action.checkAfterMillis, nextDay, focus))
        } else {
            action
        }
    }

    suspend fun exited() {
        lastSeen = null
        add(activity.today(), millis = 0, exits = 1)
        persist()
    }

    private fun add(day: LocalDate, millis: Long, exits: Int = 0) {
        if (millis == 0L && exits == 0) return
        val total = pending[day]
        pending[day] = FeedDay(day, (total?.exits ?: 0) + exits, (total?.viewingMillis ?: 0L) + millis)
    }

    private suspend fun persist() {
        if (pending.isEmpty()) return
        withContext(NonCancellable) {
            activity.record(pending.values)
            pending.clear()
        }
    }

    companion object {
        private const val CHECKPOINT = 15_000L
        fun choose(policy: AppProtection, usedMillis: Long, passRemaining: Long): FeedAction = when (policy.level) {
            ProtectionLevel.Off -> FeedAction.Allow(Long.MAX_VALUE)

            ProtectionLevel.HardBlock -> FeedAction.Exit

            ProtectionLevel.Pause -> if (passRemaining > 0) FeedAction.Allow(passRemaining) else FeedAction.Pause

            ProtectionLevel.Budget -> {
                val remaining = policy.remainingBudgetMillis(usedMillis)
                if (remaining > 0) FeedAction.Allow(remaining) else FeedAction.Exit
            }
        }
    }
}
