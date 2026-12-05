package io.github.uveshm003.unreel.feature.apps

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import io.github.uveshm003.unreel.core.model.AppProtection
import io.github.uveshm003.unreel.core.model.ProtectedApp
import io.github.uveshm003.unreel.core.model.ProtectionLevel
import io.github.uveshm003.unreel.core.testing.HindiScreenshotSuite
import org.junit.Assert.assertEquals
import org.junit.Test
import org.robolectric.annotation.Config

class AppsScreenshotTest : HindiScreenshotSuite("apps") {
    @Composable
    override fun Screen() {
        var policies by remember {
            mutableStateOf(ProtectedApp.entries.associate { it.packageName to AppProtection(it.packageName) })
        }
        fun update(app: ProtectedApp, transform: (AppProtection) -> AppProtection) {
            policies = policies + (app.packageName to transform(policies.getValue(app.packageName)))
        }
        NavHost(rememberNavController(), startDestination = AppsRoute) {
            appsScreen {
                AppsScreen(
                    AppsUiState(policies, setOf(ProtectedApp.YouTube)),
                    { app, edit ->
                        update(app) {
                            when (edit) {
                                is PolicyEdit.Level -> it.copy(level = edit.value)
                                is PolicyEdit.Budget -> it.copy(dailyBudgetMinutes = edit.minutes)
                                is PolicyEdit.AllowOne -> it.copy(allowOneBlockScroll = edit.enabled)
                            }
                        }
                    },
                    {},
                )
            }
        }
    }

    @Test
    @Config(qualifiers = PHONE_LIGHT)
    fun largeFont() = capture("phone_light_large_font", darkTheme = false, fontScale = 2f)

    @Test
    @Config(qualifiers = PHONE_LIGHT, fontScale = 2f)
    fun retryNamesTheAppAndBudgetAndResubmitsTheOriginalChoice() {
        val youtube = ProtectedApp.YouTube
        val requested = PolicyEdit.Budget(35)
        val policies = ProtectedApp.entries.associate {
            it.packageName to
                AppProtection(it.packageName, ProtectionLevel.Budget)
        }
        val failure = FailedPolicyEdit(youtube, requested, R.string.apps_save_failed)
        var state by mutableStateOf(AppsUiState(policies, failedEdits = listOf(failure)))
        var submitted: Pair<ProtectedApp, PolicyEdit>? = null
        composeRule.setContent {
            AppsScreen(state, { app, edit ->
                submitted = app to edit
                state = state.copy(failedEdits = emptyList())
            }, {})
        }
        val message = composeRule.onNodeWithText("YouTube daily budget. The change could not be saved.")
        message.performScrollTo().assert(
            SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite),
        )
        composeRule.onNodeWithText("Retry saving YouTube daily budget (35 min)").performScrollTo().performClick()
        message.assertDoesNotExist()
        assertEquals(youtube to requested, submitted)
    }

    @Test
    fun budgetEditorIsAvailableOnlyForBudgetAndRejectsInvalidMinutes() {
        setScreenshotContent(false)
        composeRule.onNodeWithText("Instagram daily budget").assertDoesNotExist()
        composeRule.onNodeWithText("Instagram protection").performScrollTo().performClick()
        composeRule.onNodeWithText("Budget").performClick()
        composeRule.onNodeWithText("Instagram daily budget").performScrollTo().performClick()
        val field = composeRule.onNodeWithText("Minutes (1–240)")
        field.performTextReplacement("241")
        composeRule.onNodeWithText("Save").assertIsNotEnabled()
        val error = composeRule.activity.getString(R.string.apps_invalid_budget)
        field.assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, error))
        field.performImeAction()
        composeRule.onNodeWithText("Save").assertIsNotEnabled()
        field.performTextReplacement("४२")
        field.performImeAction()
        composeRule.onNodeWithText("42 min").assertExists()
        composeRule.onNodeWithText("YouTube daily budget").assertDoesNotExist()
    }
}
