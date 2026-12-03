package io.github.uveshm003.unreel.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import java.io.File
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FeedPreviewRepositoryTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun failedWithdrawalVetoesPersistedConsentUntilTheChoiceCanBeSaved() = runTest {
        val store = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(folder.root, "consent.preferences_pb")
        }
        var diskAvailable = true
        val storage = object : DataStore<Preferences> by store {
            override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
                if (!diskAvailable) throw IOException("Storage unavailable")
                return store.updateData(transform)
            }
        }
        val clock = Clock.fixed(Instant.EPOCH, ZoneOffset.UTC)
        val preview = FeedPreviewRepository(storage, clock)
        preview.setEnabled(true)
        diskAvailable = false
        assertFailsWith<IOException> { preview.setEnabled(false) }
        assertTrue(preview.enabled.first())
        assertEquals(WithdrawalStatus.Unsaved, preview.withdrawalStatus.first())
        assertFalse(preview.protectionAllowed.first())
        assertFalse(preview.mayProtectNow())
        diskAvailable = true
        preview.setEnabled(false)
        assertEquals(WithdrawalStatus.Saved, preview.withdrawalStatus.first())
        assertFalse(FeedPreviewRepository(store, clock).mayProtectNow())
        preview.setEnabled(true)
        assertTrue(preview.mayProtectNow())
    }

    @Test
    fun cancellingAWithdrawalDuringStorageWriteKeepsProtectionOffAndAllowsRetry() = runTest {
        val store = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(folder.root, "interrupted-write.preferences_pb")
        }
        val writing = CompletableDeferred<Unit>()
        var stall = false
        val storage = object : DataStore<Preferences> by store {
            override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
                if (stall) {
                    writing.complete(Unit)
                    awaitCancellation()
                }
                return store.updateData(transform)
            }
        }
        val preview = FeedPreviewRepository(storage, Clock.fixed(Instant.EPOCH, ZoneOffset.UTC))
        preview.setEnabled(true)
        stall = true
        val request = launch { preview.setEnabled(false) }
        writing.await()
        assertFalse(preview.mayProtectNow())
        request.cancelAndJoin()
        assertEquals(WithdrawalStatus.Unsaved, preview.withdrawalStatus.first())
        assertFalse(preview.mayProtectNow())
        stall = false
        preview.setEnabled(false)
        assertFalse(preview.enabled.first())
        assertEquals(WithdrawalStatus.Saved, preview.withdrawalStatus.first())
    }

    @Test
    fun aQueuedWithdrawalBlocksImmediatelyAndAnOlderGrantCannotUndoItOnCompletion() = runTest {
        val store = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(folder.root, "queued-withdrawal.preferences_pb")
        }
        val storage = PausableWrites(store)
        val preview = FeedPreviewRepository(storage, Clock.fixed(Instant.EPOCH, ZoneOffset.UTC))
        preview.setEnabled(true)
        storage.pause = true
        val oldGrant = launch { preview.setEnabled(true) }
        storage.writing.await()
        val withdrawal = launch(start = CoroutineStart.UNDISPATCHED) { preview.setEnabled(false) }
        try {
            assertEquals(WithdrawalStatus.Saving, preview.withdrawalStatus.first())
            assertFalse(preview.mayProtectNow())
            assertFalse(preview.protectionAllowed.first())
            withdrawal.cancelAndJoin()
            assertEquals(WithdrawalStatus.Unsaved, preview.withdrawalStatus.first())
        } finally {
            storage.resume.complete(Unit)
            oldGrant.join()
        }
        assertTrue(preview.enabled.first())
        assertFalse(preview.mayProtectNow())
        assertEquals(WithdrawalStatus.Unsaved, preview.withdrawalStatus.first())
        preview.setEnabled(false)
        assertFalse(preview.enabled.first())
    }

    @Test
    fun aSupersededFirstGrantCannotCreatePersistedConsentWhenWithdrawalIsCancelledInTheQueue() = runTest {
        val store = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(folder.root, "first-grant.preferences_pb")
        }
        val storage = PausableWrites(store).apply { pause = true }
        val clock = Clock.fixed(Instant.EPOCH, ZoneOffset.UTC)
        val preview = FeedPreviewRepository(storage, clock)
        val grant = launch { preview.setEnabled(true) }
        storage.writing.await()
        val withdrawal = launch(start = CoroutineStart.UNDISPATCHED) { preview.setEnabled(false) }
        withdrawal.cancelAndJoin()
        storage.resume.complete(Unit)
        grant.join()
        assertFalse(FeedPreviewRepository(store, clock).mayProtectNow())
        preview.setEnabled(false)
        preview.setEnabled(true)
        assertTrue(FeedPreviewRepository(store, clock).mayProtectNow())
    }

    @Test
    fun aDuplicateWithdrawalCanBeCancelledWithoutPreventingTheOriginalFromSaving() = runTest {
        val store = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(folder.root, "two-withdrawals.preferences_pb")
        }
        val storage = PausableWrites(store)
        val clock = Clock.fixed(Instant.EPOCH, ZoneOffset.UTC)
        val preview = FeedPreviewRepository(storage, clock)
        preview.setEnabled(true)
        storage.pause = true
        val grant = launch { preview.setEnabled(true) }
        storage.writing.await()
        val first = launch(start = CoroutineStart.UNDISPATCHED) { preview.setEnabled(false) }
        val second = launch(start = CoroutineStart.UNDISPATCHED) { preview.setEnabled(false) }
        second.cancelAndJoin()
        storage.resume.complete(Unit)
        grant.join()
        first.join()
        assertFalse(FeedPreviewRepository(store, clock).mayProtectNow())
        assertEquals(WithdrawalStatus.Saved, preview.withdrawalStatus.first())
    }

    @Test
    fun aReadThatStartedBeforeWithdrawalCannotAuthorizeAnActionAfterward() = runTest {
        val store = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(folder.root, "pending-read.preferences_pb")
        }
        val captured = CompletableDeferred<Unit>()
        val resume = CompletableDeferred<Unit>()
        val delayedRead = object : DataStore<Preferences> by store {
            override val data = flow {
                val previous = store.data.first()
                captured.complete(Unit)
                resume.await()
                emit(previous)
            }
        }
        val preview = FeedPreviewRepository(delayedRead, Clock.fixed(Instant.EPOCH, ZoneOffset.UTC))
        preview.setEnabled(true)
        val decision = async { preview.mayProtectNow() }
        captured.await()
        preview.setEnabled(false)
        resume.complete(Unit)
        assertFalse(decision.await())
    }

    @Test
    fun activationRequiresCurrentConsentAndRevocationSurvivesReopening() = runTest {
        val store = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(folder.root, "setup.preferences_pb")
        }
        val clock = Clock.fixed(Instant.EPOCH, ZoneOffset.UTC)
        val repo = FeedPreviewRepository(store, clock)
        repo.connectionChanged(true)
        assertFalse(repo.enabled.first())
        repo.setEnabled(true)
        assertTrue(FeedPreviewRepository(store, clock).enabled.first())
        store.edit { it[intPreferencesKey("feed_preview_consent_version")] = 0 }
        assertFalse(repo.enabled.first())
        repo.setEnabled(true)
        repo.setEnabled(false)
        assertFalse(FeedPreviewRepository(store, clock).enabled.first())
    }
}

private class PausableWrites(private val store: DataStore<Preferences>) : DataStore<Preferences> by store {
    val writing = CompletableDeferred<Unit>()
    val resume = CompletableDeferred<Unit>()
    var pause = false

    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
        if (pause) {
            writing.complete(Unit)
            resume.await()
        }
        return store.updateData(transform)
    }
}
