package io.github.uveshm003.unreel.feature.apps

import android.content.ContextWrapper
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import io.github.uveshm003.unreel.core.common.result.StorageReading
import io.github.uveshm003.unreel.core.data.PreviewCompatibility
import io.github.uveshm003.unreel.core.testing.ScreenshotSuite
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

class FeedPreviewUiTest : ScreenshotSuite("shorts_preview") {
    private var deviceStatus by mutableStateOf<PreviewStatus?>(PreviewStatus(PreviewCompatibility.Supported(1), false))
    private var consent by mutableStateOf<Boolean?>(false)
    private var failed by mutableStateOf(false)
    private var writeError by mutableStateOf<ConsentWriteNotice?>(null)
    private var connected by mutableStateOf(false)
    private var retries = 0

    @Composable
    override fun Screen() {
        PreviewPanel(StorageReading(consent, failed), connected, writeError, deviceStatus, { retries++ }) {
            writeError = null
            consent = it
            failed = false
        }
    }

    @Test
    fun unreadableConsentAllowsRetryOrRevocationAndKeepsSetupClosed() {
        consent = null
        failed = true
        setScreenshotContent(darkTheme = false)
        composeRule.onNodeWithText("Set up Shorts protection").assertDoesNotExist()
        composeRule.onNodeWithText("Open accessibility settings").assertDoesNotExist()
        composeRule.onNodeWithText("Try again").performClick()
        composeRule.runOnIdle { org.junit.Assert.assertEquals(1, retries) }
        composeRule.onNodeWithText("Turn off Shorts protection").performClick()
        composeRule.runOnIdle { org.junit.Assert.assertEquals(false, consent) }
        composeRule.onNodeWithText("Set up Shorts protection").assertExists()
    }

    @Test
    fun queuedWithdrawalAnnouncesThatProtectionHasStoppedWhileTheSaveIsPending() {
        consent = true
        connected = true
        writeError = ConsentWriteNotice.Stopping
        setScreenshotContent(darkTheme = false)
        val message = composeRule.onNodeWithText(composeRule.activity.getString(R.string.preview_stopping))
        org.junit.Assert.assertEquals(
            LiveRegionMode.Polite,
            message.fetchSemanticsNode().config[SemanticsProperties.LiveRegion],
        )
        composeRule.onNodeWithText("Turn off Shorts protection").assertIsNotEnabled()
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.preview_disable_settings)).assertExists()
        composeRule.onNodeWithText("Service connected").assertDoesNotExist()
        composeRule.onNodeWithText("Set up Shorts protection").assertDoesNotExist()
    }

    @Test
    fun failedRevocationRemainsVisibleWhenTheConsentReadAlsoFails() {
        consent = null
        failed = true
        writeError = ConsentWriteNotice.Disable
        deviceStatus = PreviewStatus(PreviewCompatibility.Supported(1), true)
        setScreenshotContent(darkTheme = false)
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.preview_disable_error)).assertExists()
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.preview_disable_settings)).performClick()
        val intent = org.robolectric.Shadows.shadowOf(composeRule.activity).nextStartedActivity
        org.junit.Assert.assertEquals(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS, intent.action)
        composeRule.onNodeWithText("Try again").assertExists()
        composeRule.onNodeWithText("Set up Shorts protection").assertDoesNotExist()
    }

    @Test
    fun inaccessibleAndroidSettingsShowPersistentInstructionsUntilTheNextSuccessfulAttempt() {
        var denied = true
        val activity = composeRule.activity
        val context = object : ContextWrapper(activity) {
            override fun startActivity(intent: Intent) {
                if (denied) throw SecurityException("Settings unavailable")
            }
        }
        composeRule.setContent {
            CompositionLocalProvider(LocalContext provides context) {
                AccessibilitySettingsButton(R.string.preview_settings)
            }
        }
        val open = composeRule.onNodeWithText(activity.getString(R.string.preview_settings))
        val instructions = composeRule.onNodeWithText(activity.getString(R.string.preview_open_manually))
        open.performClick()
        instructions.assertIsDisplayed()
        org.junit.Assert.assertEquals(
            LiveRegionMode.Polite,
            instructions.fetchSemanticsNode().config[SemanticsProperties.LiveRegion],
        )
        composeRule.runOnIdle { denied = false }
        open.performClick()
        instructions.assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w320dp-h360dp-notnight-mdpi", fontScale = 2f)
    fun theWholeDisclosureIsReachableWithLargeTextBeforeAgreeing() {
        setScreenshotContent(darkTheme = false, fontScale = 2f)
        composeRule.onNodeWithText("Set up Shorts protection").performClick()
        val disclosure = composeRule.onNode(hasScrollAction())
        val scroll = disclosure.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        assertTrue(scroll.maxValue() > 0f)
        disclosure.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, scroll.maxValue()) }
        composeRule.waitForIdle()
        assertTrue(scroll.value() == scroll.maxValue())
        composeRule.onNodeWithText("Not now").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Open accessibility settings").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = PHONE_LIGHT)
    fun settingsRequireConsentAndRevokingRemovesTheShortcut() {
        setScreenshotContent(darkTheme = false, fontScale = 2f)
        composeRule.onNodeWithText("Set up Shorts protection").performClick()
        composeRule.onNodeWithText("Not now").performClick()
        composeRule.onNodeWithText("Open accessibility settings").assertDoesNotExist()
        composeRule.onNodeWithText("Set up Shorts protection").performClick()
        composeRule.onNodeWithText("I agree").performClick()
        composeRule.onNodeWithText("Open accessibility settings").assertExists()
        composeRule.onNodeWithText("Turn off Shorts protection").performClick()
        composeRule.onNodeWithText("Open accessibility settings").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = PHONE_LIGHT)
    fun sideloadHelpOpensOnlyThisAppsSettingsAfterConsent() {
        deviceStatus = PreviewStatus(PreviewCompatibility.Supported(1), false, true)
        setScreenshotContent(darkTheme = false)
        val help = composeRule.onNodeWithText("Accessibility switch unavailable?")
        help.assertDoesNotExist()
        composeRule.onNodeWithText("Set up Shorts protection").performClick()
        composeRule.onNodeWithText("I agree").performClick()
        help.performClick()
        captureCurrentScreen("sideload_help")
        composeRule.onNodeWithText("Open Unreel app info").performClick()
        val context = composeRule.activity
        val intent = org.robolectric.Shadows.shadowOf(context).nextStartedActivity
        org.junit.Assert.assertEquals(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intent.action)
        org.junit.Assert.assertEquals("package:" + context.packageName, intent.dataString)
        deviceStatus = PreviewStatus(PreviewCompatibility.Supported(1), true, true)
        composeRule.onNodeWithText("Open Unreel app info").assertDoesNotExist()
        deviceStatus = PreviewStatus(PreviewCompatibility.Supported(1), false, false)
        help.assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = PHONE_LIGHT)
    fun unsupportedInstallShowsItsBuildAndStillAllowsRevocation() {
        consent = true
        deviceStatus = PreviewStatus(PreviewCompatibility.Unsupported("99.0", 1), true)
        setScreenshotContent(darkTheme = false)
        composeRule.onNodeWithText("YouTube 99.0 (build 1)", substring = true).assertExists()
        composeRule.onNodeWithText("Open accessibility settings").assertDoesNotExist()
        composeRule.onNodeWithText("Turn off Shorts protection").performClick()
        composeRule.onNodeWithText("Set up Shorts protection").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = PHONE_LIGHT)
    fun enabledServiceCanWaitForConnectionWithoutRepeatingSetup() {
        consent = true
        deviceStatus = PreviewStatus(PreviewCompatibility.Supported(1), true)
        setScreenshotContent(darkTheme = false)
        composeRule.onNodeWithText("Waiting for the service to connect", substring = true).assertExists()
        composeRule.onNodeWithText("Open accessibility settings").assertDoesNotExist()
    }
}
