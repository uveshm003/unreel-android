package io.github.uveshm003.unreel.widget

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.uveshm003.unreel.core.data.FeedDay
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class WidgetLabelsTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val day = LocalDate.parse("2026-11-30")

    @Test
    @Config(qualifiers = "en-rUS")
    fun recordedDayAndSubminuteViewingRemainDistinguishableFromZero() {
        val empty = WidgetLabels.from(context, FeedDay(day, 0, 0))
        assertEquals("0 min", empty.duration)
        assertEquals("0 exits", empty.exits)
        val brief = WidgetLabels.from(context, FeedDay(day, 1, 1))
        assertEquals("<1 min", brief.duration)
        assertEquals("1 exit", brief.exits)
        assertContains(brief.title, "Nov 30")
        assertContains(brief.description, brief.title)
        assertContains(brief.description, "1 exit")
        val full = WidgetLabels.from(context, FeedDay(day, 2, TimeUnit.MINUTES.toMillis(2)))
        assertEquals("2 min", full.duration)
    }

    @Test
    @Config(qualifiers = "hi-rIN")
    fun unavailableStorageAndCompactSummariesHaveHindiReaderLabels() {
        val failure = WidgetLabels.from(context, null)
        assertNull(failure.exits)
        assertContains(failure.description, "गतिविधि उपलब्ध नहीं है")
        assertContains(failure.description, "Unreel खोलें")
        val recorded = WidgetLabels.from(context, FeedDay(day, 2, 1))
        assertEquals("1 मिनट से कम", recorded.duration)
        assertContains(recorded.description, "बार बाहर निकले")
    }
}
