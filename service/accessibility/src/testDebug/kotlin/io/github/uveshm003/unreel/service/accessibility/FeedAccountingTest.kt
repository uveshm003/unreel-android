package io.github.uveshm003.unreel.service.accessibility

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import io.github.uveshm003.unreel.core.common.time.TestClock
import io.github.uveshm003.unreel.core.data.FeedDay
import io.github.uveshm003.unreel.core.data.ProtectionActivity
import io.github.uveshm003.unreel.core.data.ProtectionSettingsRepository
import io.github.uveshm003.unreel.core.model.AppProtection
import io.github.uveshm003.unreel.core.model.ProtectedApp
import io.github.uveshm003.unreel.core.model.ProtectionLevel
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toJavaDuration
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FeedAccountingTest {
    @get:Rule val folder = TemporaryFolder()
    private val clock = TestClock(Instant.parse("2026-11-29T18:29:58Z"), ZoneId.of("Asia/Kolkata"))
    private val beforeMidnight = 2.seconds
    private val afterMidnight = 3.seconds
    private val observed = beforeMidnight + afterMidnight
    private val budget = 1.minutes
    private val youtube = ProtectedApp.YouTube.packageName
    private val policy = AppProtection(youtube, level = ProtectionLevel.Budget, dailyBudgetMinutes = 1)
    private val policies = object : ProtectionSettingsRepository {
        override val settings = MutableStateFlow(mapOf(youtube to policy))
        override suspend fun setLevel(packageName: String, level: ProtectionLevel) = error("Read-only fixture")
        override suspend fun setBudget(packageName: String, minutes: Int) = error("Read-only fixture")
        override suspend fun setAllowOne(packageName: String, enabled: Boolean) = error("Read-only fixture")
    }

    private fun TestScope.store() = PreferenceDataStoreFactory.create(scope = backgroundScope) {
        File(folder.root, "activity.preferences_pb")
    }

    @Test
    fun localMidnightSplitsUsageAndResetsTheBudgetWhileTheViewerIsOpen() = runTest {
        val activity = ProtectionActivity(store(), clock)
        val session = FeedSession(activity, policies, clock)
        val firstDay = activity.today()
        activity.record(firstDay, (budget - beforeMidnight).inWholeMilliseconds)
        assertEquals(FeedAction.Allow(beforeMidnight.inWholeMilliseconds), session.visit(1, 0, 0))
        clock.advanceBy(observed.toJavaDuration())
        val next = session.visit(1, observed.inWholeMilliseconds, 0)
        assertEquals(FeedAction.Allow((budget - afterMidnight).inWholeMilliseconds), next)
        session.exited()
        session.leave()
        val days = activity.snapshot().days
        assertEquals(FeedDay(firstDay, 0, budget.inWholeMilliseconds), days[1])
        assertEquals(FeedDay(firstDay.plusDays(1), 1, afterMidnight.inWholeMilliseconds), days.first())
    }

    @Test
    fun changingGenerationLeavingOrChangingZoneDoesNotChargeUnobservedTime() = runTest {
        val activity = ProtectionActivity(store(), clock)
        val session = FeedSession(activity, policies, clock)
        var elapsed = 0L
        suspend fun visit(window: Long, gap: Duration) {
            elapsed += gap.inWholeMilliseconds
            clock.advanceBy(gap.toJavaDuration())
            session.visit(window, elapsed, 0)
        }
        session.visit(1, elapsed, 0)
        visit(1, beforeMidnight)
        visit(2, budget)
        visit(2, afterMidnight)
        session.leave()
        visit(2, budget)
        clock.setZone(ZoneOffset.UTC)
        visit(2, budget)
        session.leave()
        clock.setZone(ZoneId.of("Asia/Kolkata"))
        assertEquals(observed.inWholeMilliseconds, activity.snapshot().days.sumOf { it.viewingMillis })
    }

    @Test
    fun failedCheckpointCanBeRetriedAfterDisconnectWithoutDuplicatingTheExit() = runTest {
        val store = store()
        val interrupted = object : DataStore<Preferences> by store {
            var failNextWrite = true
            override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
                if (failNextWrite) {
                    failNextWrite = false
                    throw IOException("Checkpoint unavailable")
                }
                return store.updateData(transform)
            }
        }
        val activity = ProtectionActivity(interrupted, clock)
        val session = FeedSession(activity, policies, clock)
        session.visit(1, 0, 0)
        clock.advanceBy(observed.toJavaDuration())
        session.visit(1, observed.inWholeMilliseconds, 0)
        assertFailsWith<IOException> { session.exited() }
        session.leave()
        session.leave()
        val days = activity.snapshot().days
        assertEquals(afterMidnight.inWholeMilliseconds, days.first().viewingMillis)
        assertEquals(beforeMidnight.inWholeMilliseconds, days[1].viewingMillis)
        assertEquals(1, days.sumOf { it.exits })
    }

    @Test
    fun disconnectWhileSavingAnExitFinishesTheWriteExactlyOnce() = runTest {
        val underlying = store()
        val writing = CompletableDeferred<Unit>()
        val releaseWrite = CompletableDeferred<Unit>()
        val slowStore = object : DataStore<Preferences> by underlying {
            override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
                writing.complete(Unit)
                releaseWrite.await()
                return underlying.updateData(transform)
            }
        }
        val activity = ProtectionActivity(slowStore, clock)
        val session = FeedSession(activity, policies, clock)
        session.visit(1, 0, 0)
        clock.advanceBy(observed.toJavaDuration())
        session.visit(1, observed.inWholeMilliseconds, 0)
        val worker = launch { session.exited() }
        writing.await()
        worker.cancel()
        releaseWrite.complete(Unit)
        worker.join()
        session.leave()
        val days = activity.snapshot().days
        assertEquals(1, days.sumOf { it.exits })
        assertEquals(observed.inWholeMilliseconds, days.sumOf { it.viewingMillis })
    }

    @Test
    fun recheckingPolicyAndFocusUsesFreshSettingsWithoutRecordingAnotherVisit() = runTest {
        val activity = ProtectionActivity(store(), clock)
        val session = FeedSession(activity, policies, clock)
        session.visit(1, 0, 0)
        policies.settings.value = mapOf(youtube to policy.copy(level = ProtectionLevel.Pause))
        assertEquals(ProtectionLevel.Pause, session.controls.first().second.level)
        assertEquals(FeedAction.Pause, session.decision(0))
        activity.setEnabled(true)
        assertEquals(FeedAction.Exit, session.decision(observed.inWholeMilliseconds))
        session.leave()
        assertEquals(0L, activity.snapshot().days.sumOf { it.viewingMillis })
    }
}
