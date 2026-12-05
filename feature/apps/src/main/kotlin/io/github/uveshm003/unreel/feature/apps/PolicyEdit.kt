package io.github.uveshm003.unreel.feature.apps

import io.github.uveshm003.unreel.core.model.ProtectedApp
import io.github.uveshm003.unreel.core.model.ProtectionLevel

internal sealed class PolicyEdit(val label: Int) {
    data class Level(val value: ProtectionLevel) : PolicyEdit(R.string.apps_level)
    data class Budget(val minutes: Int) : PolicyEdit(R.string.apps_budget)
    data class AllowOne(val enabled: Boolean) : PolicyEdit(R.string.apps_allow_one)
}

internal data class FailedPolicyEdit(val app: ProtectedApp, val edit: PolicyEdit, val message: Int)
