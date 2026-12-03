package io.github.uveshm003.unreel

import android.content.Intent
import android.text.SpannableString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
class SharedShortTest {
    @Test
    fun acceptsStyledShareTextAndChecksTheIntentContract() {
        val id = "k31_U7Y1-H8"
        val share = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, SpannableString("https://youtube.com/shorts/$id"))
        assertEquals(id, sharedShortId(share))
        assertNull(sharedShortId(Intent(share).setAction(Intent.ACTION_VIEW)))
        assertNull(sharedShortId(Intent(share).setType("image/png")))
        assertNull(sharedShortId("https://youtube.com/shorts/$id?" + "a".repeat(LONG_QUERY_LENGTH)))
    }

    @Test
    fun acceptsOnlyOneShortFromYouTube() {
        val id = "k31_U7Y1-H8"
        assertEquals(id, sharedShortId("https://www.youtube.com/shorts/$id?si=example"))
        assertEquals(id, sharedShortId(" https://m.youtube.com/shorts/$id "))
        for (input in listOf(
            null,
            "https://other.test/shorts/$id",
            "https://youtube.com.evil.test/shorts/$id",
            "https://youtube.com/watch?v=$id",
            "https://youtube.com/shorts/$id extra",
        )) {
            assertNull(sharedShortId(input))
        }
    }
}

private const val LONG_QUERY_LENGTH = 8192
