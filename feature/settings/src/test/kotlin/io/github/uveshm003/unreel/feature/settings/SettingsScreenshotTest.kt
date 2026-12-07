package io.github.uveshm003.unreel.feature.settings

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import io.github.uveshm003.unreel.core.testing.ScreenshotSuite
import org.junit.Assert.assertEquals
import org.junit.Test
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

class SettingsScreenshotTest : ScreenshotSuite("settings") {
    private var exportStatus by mutableStateOf(ExportStatus.Idle)

    @Composable
    override fun Screen() {
        NavHost(rememberNavController(), startDestination = SettingsRoute) {
            settingsScreen { SettingsScreen(SettingsUiState(), "1.2.3", {}, {}, {}, exportStatus = exportStatus) }
        }
    }

    @Test
    fun choosingALockDurationRequiresConfirmation() {
        val requests = mutableListOf<Int>()
        composeRule.setContent { CommitmentControls(null, { requests.add(it) }) }
        composeRule.onNodeWithText("Commitment lock").performClick()
        composeRule.onNodeWithText("1 h").performClick()
        assertEquals(emptyList<Int>(), requests)
        composeRule.onNodeWithText("Confirm lock").performClick()
        assertEquals(listOf(1), requests)
    }

    @Test
    fun exportStatusIsReadableAndAnotherSaveWaitsForTheFirst() {
        setScreenshotContent(darkTheme = false)
        val export = composeRule.onNodeWithText("Export data")
        composeRule.runOnIdle { exportStatus = ExportStatus.Saving }
        export.performScrollTo().assertIsNotEnabled()
        val live = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
        composeRule.onNodeWithText("Saving export…").assert(live)
        composeRule.runOnIdle { exportStatus = ExportStatus.Failed }
        composeRule.onNodeWithText("Could not write the export", substring = true).assert(live)
        export.assertIsEnabled()
        composeRule.runOnIdle { exportStatus = ExportStatus.Saved }
        composeRule.onNodeWithText("Export saved").assert(live)
    }

    @Test
    fun resetFailureKeepsTheConfirmationOpenAndAccessibleUntilRetry() {
        var requests = 0
        var dismissed by mutableStateOf(false)
        composeRule.setContent {
            if (!dismissed) {
                ResetDataDialog(onDismiss = { dismissed = true }) {
                    requests++
                    when (requests) {
                        1 -> throw SecurityException("Reset restricted")
                        2 -> false
                        else -> true
                    }
                }
            }
        }
        val confirm = composeRule.onNode(hasText("Reset all data") and hasClickAction())
        val message = composeRule.onNodeWithText(composeRule.activity.getString(R.string.settings_reset_error))
        val live = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
        message.assertDoesNotExist()
        repeat(2) {
            confirm.performClick()
            message.assert(live)
        }
        confirm.performClick()
        message.assertDoesNotExist()
        confirm.assertDoesNotExist()
        assertEquals(3, requests)
    }

    @Test
    @Config(qualifiers = PHONE_LIGHT)
    fun largeFont() = capture("phone_light_large_font", darkTheme = false, fontScale = 2f)

    @Test
    @Config(sdk = [30])
    fun android11HidesWallpaperColoursAndOpensPublishedPrivacyInformation() {
        setScreenshotContent(darkTheme = false)
        val activity = composeRule.activity
        composeRule.onNodeWithText(activity.getString(R.string.settings_dynamic)).assertDoesNotExist()
        composeRule.onNodeWithText(activity.getString(R.string.settings_privacy)).performScrollTo().performClick()
        val intent = shadowOf(activity).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("https://github.com/uveshm003/unreel-android#privacy", intent.dataString)
    }
}
