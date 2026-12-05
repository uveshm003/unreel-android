package io.github.uveshm003.unreel.feature.insights

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import io.github.uveshm003.unreel.core.data.FeedDay
import io.github.uveshm003.unreel.core.testing.HindiScreenshotSuite
import java.time.LocalDate
import org.junit.Test
import org.robolectric.annotation.Config

class InsightsScreenshotTest : HindiScreenshotSuite("insights") {
    private val today = LocalDate.of(2026, 11, 28)
    private var days by mutableStateOf<List<FeedDay>?>(
        listOf(45, 120, 0, 240, 60, 180, 0).mapIndexed { index, seconds ->
            FeedDay(today.minusDays(index.toLong()), index % 3, seconds * 1000L)
        },
    )

    @Composable
    override fun Screen() {
        NavHost(rememberNavController(), startDestination = InsightsRoute) {
            insightsScreen { days }
        }
    }

    @Test
    @Config(qualifiers = PHONE_LIGHT)
    fun largeText() = capture("phone_light_large_font", darkTheme = false, fontScale = 2f)

    @Test
    fun periodSelectionUpdatesTotalsWhenActivityChanges() {
        setScreenshotContent(darkTheme = false)
        composeRule.onNodeWithText("10 min 45 sec").assertExists()
        composeRule.onNodeWithText("Unreel closed Shorts 6 times").assertExists()
        composeRule.onNodeWithText("Today").performClick().assertIsSelected()
        composeRule.onNodeWithText("45 sec").assertExists()
        composeRule.onNodeWithText("Daily breakdown").assertDoesNotExist()
        composeRule.runOnIdle { days = listOf(FeedDay(today, 1, 500)) }
        composeRule.onNodeWithText("<1 sec").assertExists()
        composeRule.onNodeWithText("Unreel closed Shorts 1 time").assertExists()
    }

    @Test
    fun emptyStateReflectsTheSelectedPeriodOnlyAfterDataArrives() {
        days = null
        setScreenshotContent(darkTheme = false)
        composeRule.onNodeWithText("No Shorts activity", substring = true).assertDoesNotExist()
        composeRule.runOnIdle {
            days = listOf(FeedDay(today, 0, 0), FeedDay(today.minusDays(1), 1, 0))
        }
        composeRule.onNodeWithText("Daily breakdown").assertExists()
        composeRule.onNodeWithText("Today").performClick()
        composeRule.onNodeWithText("No Shorts activity recorded today.").assertExists()
        composeRule.runOnIdle { days = emptyList() }
        composeRule.onNodeWithText("Last 7 days").performClick()
        composeRule.onNodeWithText("No Shorts activity recorded in the last 7 days.").assertExists()
    }
}
