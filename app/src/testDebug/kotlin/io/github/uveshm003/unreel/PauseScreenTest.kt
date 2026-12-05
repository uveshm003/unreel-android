package io.github.uveshm003.unreel

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.uveshm003.unreel.core.testing.HindiScreenshotSuite
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PauseScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun actionsKeepTheirNamesAndTheReadyStateIsAnnounced() {
        var remaining by mutableLongStateOf(INITIAL_WAIT_MILLIS)
        var passes = 0
        compose.setContent { PauseScreen(remaining, leave = {}, allow = { passes++ }) }
        val pass = compose.onNodeWithText("Allow 5 minutes")
        pass.assertIsNotEnabled()
        compose.onNodeWithText("Go back").assertIsEnabled()
        compose.onNodeWithText("Wait 10 s").assertDoesNotExist()
        compose.runOnIdle { remaining = 0L }
        compose.onNodeWithText("The five-minute pass is available.").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite),
        )
        pass.assertIsEnabled().performClick()
        assertEquals(1, passes)
    }
}

private const val INITIAL_WAIT_MILLIS = 10_000L

class PauseScreenshotTest : HindiScreenshotSuite("pause") {
    @Composable
    override fun Screen() = PauseScreen(INITIAL_WAIT_MILLIS, leave = {}, allow = {})
}
