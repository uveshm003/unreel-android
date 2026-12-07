package io.github.uveshm003.unreel.core.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import io.github.uveshm003.unreel.core.common.result.Outcome
import io.github.uveshm003.unreel.core.database.ProtectionDatabase
import io.github.uveshm003.unreel.core.model.AppProtection
import io.github.uveshm003.unreel.core.model.ProtectedApp
import io.github.uveshm003.unreel.core.model.ProtectionLevel
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class RoomProtectionSettingsRepositoryTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val name = "test-protection-${UUID.randomUUID()}.db"
    private var database = ProtectionDatabase.open(context, name)
    private val activity = CommitmentLock(
        PreferenceDataStoreFactory.create { context.cacheDir.resolve("$name.preferences_pb") },
        Clock.fixed(Instant.EPOCH, ZoneOffset.UTC),
    )
    private var repo = RoomProtectionSettingsRepository(database.protection(), activity)
    private val instagram = ProtectedApp.Instagram.packageName
    private val youtube = ProtectedApp.YouTube.packageName

    @After
    fun close() {
        database.close()
        context.deleteDatabase(name)
    }

    @Test
    fun commitmentRejectsWeakerPoliciesAndPermitsStrongerOnes() = runBlocking {
        activity.extendCommitment(1)
        assertTrue(repo.setLevel(youtube, ProtectionLevel.HardBlock).isSuccess)
        assertTrue(repo.setBudget(youtube, 5).isSuccess)
        assertTrue(repo.setAllowOne(youtube, false).isSuccess)
        val locked = Outcome.Failure(ProtectionChangeError.CommitmentLocked)
        assertEquals(locked, repo.setLevel(youtube, ProtectionLevel.Off))
        assertEquals(locked, repo.setBudget(youtube, 6))
        assertEquals(locked, repo.setAllowOne(youtube, true))
        assertEquals(AppProtection(youtube, ProtectionLevel.HardBlock, 5, false), repo.settings.first()[youtube])
    }

    @Test
    fun defaultsAndIndependentEditsSurviveClosingAndReopening() = runBlocking {
        assertEquals(
            mapOf(instagram to AppProtection(instagram), youtube to AppProtection(youtube)),
            repo.settings.first(),
        )
        val edits = listOf(
            async { repo.setLevel(instagram, ProtectionLevel.Budget) },
            async { repo.setBudget(instagram, 240) },
            async { repo.setAllowOne(instagram, false) },
            async { repo.setBudget(youtube, 1) },
        ).awaitAll()
        assertTrue(edits.all { it.isSuccess })
        reopen()
        assertEquals(
            mapOf(
                instagram to AppProtection(instagram, ProtectionLevel.Budget, 240, false),
                youtube to AppProtection(youtube, dailyBudgetMinutes = 1),
            ),
            repo.settings.first(),
        )
    }

    @Test
    fun invalidEditsReturnTypedErrorsWithoutCreatingRows() = runBlocking {
        for (minutes in listOf(-1, 0, 241, Int.MAX_VALUE)) {
            assertEquals(Outcome.Failure(ProtectionChangeError.InvalidBudget), repo.setBudget(instagram, minutes))
        }
        assertEquals(Outcome.Failure(ProtectionChangeError.UnknownPackage), repo.setAllowOne("unknown", false))
        assertEquals(emptyList<Any>(), database.protection().observe().first())
    }

    @Test
    fun aRejectedDatabaseWriteReportsStorageFailureAndTheStoredBudgetCanBeRetried() = runBlocking {
        repo.setLevel(youtube, ProtectionLevel.Budget)
        val sqlite = database.openHelper.writableDatabase
        sqlite.execSQL(
            "CREATE TRIGGER reject_budget BEFORE UPDATE ON app_protection " +
                "BEGIN SELECT RAISE(ABORT, 'test write failure'); END",
        )
        val failure = runCatching { repo.setBudget(youtube, 35) }.exceptionOrNull()
        assertTrue(failure is IOException)
        assertEquals(AppProtection(youtube, ProtectionLevel.Budget), repo.settings.first().getValue(youtube))
        sqlite.execSQL("DROP TRIGGER reject_budget")
        assertTrue(repo.setBudget(youtube, 35).isSuccess)
        reopen()
        assertEquals(35, repo.settings.first().getValue(youtube).dailyBudgetMinutes)
    }

    @Test
    fun anUnreadableFileIsPreservedAndARestoredBackupRecoversTheLastPolicy() = runBlocking {
        repo.setLevel(youtube, ProtectionLevel.HardBlock)
        database.close()
        val file = context.getDatabasePath(name)
        val backup = file.readBytes()
        val damaged = backup.clone().apply { "damaged database".toByteArray().copyInto(this) }
        file.writeBytes(damaged)
        reopen()
        val error = runCatching { repo.settings.first() }.exceptionOrNull()
        assertTrue("Consumers must receive a recoverable storage error", error is IOException)
        database.close()
        assertArrayEquals(damaged, file.readBytes())
        file.writeBytes(backup)
        reopen()
        assertEquals(ProtectionLevel.HardBlock, repo.settings.first().getValue(youtube).level)
    }

    private fun reopen() {
        database.close()
        database = ProtectionDatabase.open(context, name)
        repo = RoomProtectionSettingsRepository(database.protection(), activity)
    }
}
