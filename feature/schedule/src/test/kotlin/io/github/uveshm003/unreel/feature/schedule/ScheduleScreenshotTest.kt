package io.github.uveshm003.unreel.feature.schedule

import android.app.TimePickerDialog
import android.content.DialogInterface
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import io.github.uveshm003.unreel.core.data.FocusWindow
import io.github.uveshm003.unreel.core.testing.ScreenshotSuite
import java.time.DayOfWeek
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.shadows.ShadowDialog

class ScheduleScreenshotTest : ScreenshotSuite("schedule") {
    @Composable
    override fun Screen() {
        NavHost(rememberNavController(), startDestination = ScheduleRoute) { scheduleScreen() }
    }

    @Test
    fun repeatingDaysRequireOneSelectionAndOnlySaveAfterConfirmation() {
        val writes = mutableListOf<Set<DayOfWeek>>()
        val restore = StateRestorationTester(composeRule)
        restore.setContent {
            ScheduleScreen(FocusWindow(days = setOf(DayOfWeek.MONDAY)), {}, { _, _ -> }, writes::add)
        }
        composeRule.onNodeWithText("Repeat on").performScrollTo().performClick()
        composeRule.onNodeWithText("Monday").performScrollTo().performClick()
        composeRule.onNodeWithText("Save").assertIsNotEnabled()
        restore.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithText("Monday").assertIsOff()
        composeRule.onNodeWithText("Friday").performScrollTo().performClick()
        assertTrue(writes.isEmpty())
        composeRule.onNodeWithText("Save").performClick()
        assertEquals(listOf(setOf(DayOfWeek.FRIDAY)), writes)
    }

    @Test
    fun restoringAnOpenPickerKeepsTheDraftAndOnlyConfirmationWrites() {
        val writes = mutableListOf<Pair<Boolean, LocalTime>>()
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { ScheduleScreen(FocusWindow(), {}, { start, time -> writes.add(start to time) }) }
        composeRule.onNodeWithText("Ends at").performClick()
        val first = composeRule.runOnIdle {
            (ShadowDialog.getLatestDialog() as TimePickerDialog).apply { updateTime(11, 35) }
        }
        restoration.emulateSavedInstanceStateRestore()
        composeRule.runOnIdle {
            val restored = ShadowDialog.getLatestDialog() as TimePickerDialog
            assertNotSame(first, restored)
            assertFalse(first.isShowing)
            assertTrue(restored.isShowing)
            assertTrue(writes.isEmpty())
            restored.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        }
        composeRule.runOnIdle { assertEquals(listOf(false to LocalTime.of(11, 35)), writes) }
        composeRule.onNodeWithText("Starts at").performClick()
        composeRule.runOnIdle {
            (ShadowDialog.getLatestDialog() as TimePickerDialog).apply {
                updateTime(10, 20)
                cancel()
            }
        }
        composeRule.runOnIdle { assertEquals(1, writes.size) }
    }
}
