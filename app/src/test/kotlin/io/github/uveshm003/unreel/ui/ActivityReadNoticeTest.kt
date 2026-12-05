package io.github.uveshm003.unreel.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.uveshm003.unreel.R
import io.github.uveshm003.unreel.core.ui.TopLevelDestination
import io.github.uveshm003.unreel.feature.home.HomeRoute
import io.github.uveshm003.unreel.feature.schedule.ScheduleRoute
import io.github.uveshm003.unreel.feature.settings.SettingsRoute
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ActivityReadNoticeTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun failedSourcesAreAnnouncedOnAffectedTabsAndTheButtonInvokesRetry() {
        var tab by mutableStateOf<TopLevelDestination>(SettingsRoute)
        var failed by mutableStateOf(true)
        compose.setContent { ActivityReadNotice(tab, failed, policyFailed = true) { failed = false } }
        val schedule = compose.onNodeWithText(compose.activity.getString(R.string.schedule_retry))
        val policy = compose.onNodeWithText(compose.activity.getString(R.string.policy_retry))
        schedule.assertDoesNotExist()
        policy.assertDoesNotExist()
        compose.runOnIdle { tab = ScheduleRoute }
        schedule.assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        schedule.performClick()
        schedule.assertDoesNotExist()
        compose.runOnIdle { tab = HomeRoute }
        policy.assertExists()
    }
}
