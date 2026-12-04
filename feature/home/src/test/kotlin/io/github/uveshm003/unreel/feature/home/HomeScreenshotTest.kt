package io.github.uveshm003.unreel.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import io.github.uveshm003.unreel.core.data.FeedDay
import io.github.uveshm003.unreel.core.model.AppProtection
import io.github.uveshm003.unreel.core.model.ProtectedApp
import io.github.uveshm003.unreel.core.model.ProtectionLevel
import io.github.uveshm003.unreel.core.testing.HindiScreenshotSuite
import java.time.LocalDate
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeScreenshotTest : HindiScreenshotSuite("home") {
    private var day by mutableStateOf(FeedDay(LocalDate.of(2026, 11, 28), 3, 150_000))
    private var policy by mutableStateOf(AppProtection(ProtectedApp.YouTube.packageName, ProtectionLevel.Budget, 10))
    private var insightsOpened = false

    @Composable
    override fun Screen() {
        NavHost(rememberNavController(), startDestination = HomeRoute) {
            homeScreen(today = { day }, policy = { policy }, openInsights = { insightsOpened = true })
        }
    }

    @Test
    fun budgetAndActivityRefreshAndOpenInsights() {
        setScreenshotContent(darkTheme = false, fontScale = 2f)
        composeRule.onNodeWithText("2 min 30 sec").assertExists()
        composeRule.onNodeWithText("Daily budget remaining: 7 min 30 sec").assertExists()
        composeRule.runOnIdle { day = day.copy(viewingMillis = 660_000) }
        composeRule.onNodeWithText("Daily budget remaining: 0 min").assertExists()
        composeRule.runOnIdle { policy = policy.copy(level = ProtectionLevel.HardBlock) }
        composeRule.onNodeWithText("Daily budget remaining", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("View insights").performScrollTo().performClick()
        assertTrue(insightsOpened)
    }
}
