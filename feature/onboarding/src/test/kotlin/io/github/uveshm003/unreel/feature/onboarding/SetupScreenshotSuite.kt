package io.github.uveshm003.unreel.feature.onboarding

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.Lifecycle
import io.github.uveshm003.unreel.core.model.SetupStep
import io.github.uveshm003.unreel.core.testing.HindiScreenshotSuite
import org.junit.Assert.assertEquals
import org.junit.Test
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowBuild

abstract class SetupScreenshotSuite(private val step: SetupStep) : HindiScreenshotSuite("setup_${step.key}") {
    @Composable
    override fun Screen() = SetupScreen(step, advance = {}, back = {}, skipTips = {})

    @Test
    @Config(qualifiers = PHONE_LIGHT)
    fun largeFont() = capture("phone_light_large_font", darkTheme = false, fontScale = 2f)
}

class WelcomeScreenshotTest : SetupScreenshotSuite(SetupStep.Welcome)

class DisclosureScreenshotTest : SetupScreenshotSuite(SetupStep.Disclosure)

class ServiceScreenshotTest : SetupScreenshotSuite(SetupStep.Service)

class GuidesScreenshotTest : SetupScreenshotSuite(SetupStep.Guides) {
    @Test
    @Config(qualifiers = PHONE_LIGHT)
    fun xiaomiGuideOpensManufacturerPage() {
        ShadowBuild.setManufacturer("Xiaomi")
        capture("xiaomi_phone_light", darkTheme = false)
        click(R.string.battery_learn_more)
        val intent = shadowOf(composeRule.activity).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("https://dontkillmyapp.com/xiaomi", intent.dataString)
    }

    @Test
    fun systemSettingsRoundTripRefreshesExemption() {
        setScreenshotContent(darkTheme = false)
        val activity = composeRule.activity
        composeRule.onNodeWithText(activity.getString(R.string.battery_optimised)).assertExists()
        click(R.string.battery_open_settings)
        assertEquals(
            Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS,
            shadowOf(activity).nextStartedActivity.action,
        )
        val scenario = composeRule.activityRule.scenario
        scenario.moveToState(Lifecycle.State.CREATED)
        shadowOf(checkNotNull(activity.getSystemService(PowerManager::class.java)))
            .setIgnoringBatteryOptimizations(activity.packageName, true)
        scenario.moveToState(Lifecycle.State.RESUMED)
        composeRule.onNodeWithText(activity.getString(R.string.battery_exempt)).assertExists()
    }

    @Test
    @Config(qualifiers = PHONE_LIGHT, fontScale = 2f)
    fun unavailableBatteryServiceAndShortcutsKeepInstructionsAndFinishReachable() {
        val activity = composeRule.activity
        val context = object : ContextWrapper(activity) {
            override fun getSystemService(name: String): Any? = if (name ==
                Context.POWER_SERVICE
            ) {
                null
            } else {
                super.getSystemService(name)
            }

            override fun startActivity(intent: Intent) {
                if (intent.action == Intent.ACTION_VIEW) throw ActivityNotFoundException()
                throw SecurityException()
            }
        }
        var finished = false
        composeRule.setContent {
            CompositionLocalProvider(LocalContext provides context) {
                SetupScreen(SetupStep.Guides, advance = { finished = true }, back = {}, skipTips = {})
            }
        }
        composeRule.onNodeWithText(activity.getString(R.string.battery_status_unknown)).assertExists()
        val live = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
        click(R.string.battery_open_settings)
        composeRule.onNodeWithText(activity.getString(R.string.battery_no_settings)).performScrollTo().assert(live)
        click(R.string.battery_learn_more)
        composeRule.onNodeWithText(activity.getString(R.string.battery_no_browser)).performScrollTo().assert(live)
        click(R.string.setup_finish)
        org.junit.Assert.assertTrue(finished)
    }

    private fun click(label: Int) {
        composeRule.onNodeWithText(composeRule.activity.getString(label)).performScrollTo().performClick()
    }
}
