package io.github.uveshm003.unreel.feature.apps

import android.content.Context
import android.content.pm.PackageInfo
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import io.github.uveshm003.unreel.core.common.result.Outcome
import io.github.uveshm003.unreel.core.data.ProtectionChangeError
import io.github.uveshm003.unreel.core.data.ProtectionSettingsRepository
import io.github.uveshm003.unreel.core.model.AppProtection
import io.github.uveshm003.unreel.core.model.ProtectedApp
import io.github.uveshm003.unreel.core.model.ProtectionLevel
import io.github.uveshm003.unreel.core.testing.MainDispatcherRule
import java.io.IOException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class AppsViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val repo = FakePolicies()
    private val instagram = ProtectedApp.Instagram

    @Test
    fun updatesTheSelectedAppAndReflectsInstalledPackagesOnResume() = runTest {
        val vm = AppsViewModel(repo, InstalledApps(context, main.testDispatcher))
        try {
            vm.uiState.test {
                assertEquals(AppProtection(instagram.packageName), awaitItem().policies[instagram.packageName])
                shadowOf(context.packageManager).installPackage(
                    PackageInfo().apply {
                        packageName =
                            instagram.packageName
                    },
                )
                vm.refreshInstalled()
                assertEquals(setOf(instagram), awaitItem().installed)
                vm.save(instagram, PolicyEdit.Level(ProtectionLevel.Budget))
                assertEquals(ProtectionLevel.Budget, awaitItem().policies.getValue(instagram.packageName).level)
                vm.save(instagram, PolicyEdit.Budget(35))
                assertEquals(35, awaitItem().policies.getValue(instagram.packageName).dailyBudgetMinutes)
                vm.save(instagram, PolicyEdit.AllowOne(false))
                val last = awaitItem()
                assertFalse(last.policies.getValue(instagram.packageName).allowOneBlockScroll)
                assertEquals(
                    AppProtection(ProtectedApp.YouTube.packageName),
                    last.policies[ProtectedApp.YouTube.packageName],
                )
            }
        } finally {
            vm.viewModelScope.cancel()
        }
    }

    @Test
    fun readCanBeRetriedAndValidationKeepsTheStoredBudget() = runTest {
        repo.readFails = true
        val vm = AppsViewModel(repo, InstalledApps(context, main.testDispatcher))
        try {
            assertTrue(vm.uiState.value.readFailed)
            repo.readFails = false
            vm.retry()
            assertFalse(vm.uiState.value.readFailed)
            val invalid = PolicyEdit.Budget(241)
            vm.save(instagram, invalid)
            assertEquals(
                FailedPolicyEdit(instagram, invalid, R.string.apps_invalid_budget),
                vm.uiState.value.failedEdits.single(),
            )
            assertEquals(15, vm.uiState.value.policies.getValue(instagram.packageName).dailyBudgetMinutes)
        } finally {
            vm.viewModelScope.cancel()
        }
    }

    @Test
    fun aFailedWriteRetainsItsValueUntilThatSettingIsSaved() = runTest {
        val vm = AppsViewModel(repo, InstalledApps(context, main.testDispatcher))
        try {
            val budget = PolicyEdit.Budget(35)
            repo.budgetWriteFails = true
            vm.save(instagram, budget)
            val failure = vm.uiState.value.failedEdits.single()
            assertEquals(FailedPolicyEdit(instagram, budget, R.string.apps_save_failed), failure)
            vm.save(instagram, PolicyEdit.AllowOne(false))
            vm.save(ProtectedApp.YouTube, PolicyEdit.Level(ProtectionLevel.Pause))
            assertEquals(listOf(failure), vm.uiState.value.failedEdits)
            repo.budgetWriteFails = false
            vm.save(failure.app, failure.edit)
            assertTrue(vm.uiState.value.failedEdits.isEmpty())
            assertEquals(35, vm.uiState.value.policies.getValue(instagram.packageName).dailyBudgetMinutes)
        } finally {
            vm.viewModelScope.cancel()
        }
    }

    private class FakePolicies : ProtectionSettingsRepository {
        private val values = MutableStateFlow(
            ProtectedApp.entries.associate {
                it.packageName to
                    AppProtection(it.packageName)
            },
        )
        var readFails = false
        var budgetWriteFails = false
        override val settings = flow {
            if (readFails) throw IOException()
            emitAll(values)
        }
        override suspend fun setBudget(packageName: String, minutes: Int): Outcome<Unit, ProtectionChangeError> {
            if (budgetWriteFails) throw IOException()
            if (minutes !in AppProtection.budgetRange) return Outcome.Failure(ProtectionChangeError.InvalidBudget)
            return update(packageName) { it.copy(dailyBudgetMinutes = minutes) }
        }
        override suspend fun setLevel(packageName: String, level: ProtectionLevel) =
            update(packageName) { it.copy(level = level) }
        override suspend fun setAllowOne(packageName: String, enabled: Boolean) =
            update(packageName) { it.copy(allowOneBlockScroll = enabled) }

        private fun update(
            name: String,
            change: (AppProtection) -> AppProtection,
        ): Outcome<Unit, ProtectionChangeError> {
            values.value = values.value + (name to change(values.value.getValue(name)))
            return Outcome.Success(Unit)
        }
    }
}
