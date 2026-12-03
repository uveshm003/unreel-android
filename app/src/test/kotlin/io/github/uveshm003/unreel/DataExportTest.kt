package io.github.uveshm003.unreel

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import io.github.uveshm003.unreel.core.data.AppearanceRepository
import io.github.uveshm003.unreel.core.data.ProtectionActivity
import io.github.uveshm003.unreel.core.data.ProtectionSettingsRepository
import java.io.ByteArrayOutputStream
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class DataExportTest {
    @get:Rule val hilt = HiltAndroidRule(this)

    @Inject lateinit var activity: ProtectionActivity

    @Inject lateinit var policies: ProtectionSettingsRepository

    @Inject lateinit var appearance: AppearanceRepository

    private val selected = Uri.parse("content://test.documents/document/selected")
    private val context = object : ContextWrapper(ApplicationProvider.getApplicationContext<Context>()) {
        override fun enforceUriPermission(uri: Uri, pid: Int, uid: Int, modeFlags: Int, message: String?) {
            if (uri != selected || modeFlags != Intent.FLAG_GRANT_WRITE_URI_PERMISSION) throw SecurityException()
        }
    }

    @Before fun inject() = hilt.inject()

    @Test
    fun writesPreferencesAndOnlySevenDaysToTheSelectedDocument() = runBlocking {
        val bytes = ByteArrayOutputStream()
        shadowOf(context.contentResolver).registerOutputStreamSupplier(selected) { bytes }
        activity.record(activity.today(), millis = 1500, exits = 2)
        activity.setDays(setOf(java.time.DayOfWeek.FRIDAY, java.time.DayOfWeek.MONDAY))
        export().write(selected)
        val document = JSONObject(bytes.toString(Charsets.UTF_8.name()))
        assertEquals(1, document.getInt("schemaVersion"))
        assertEquals("""["MONDAY","FRIDAY"]""", document.getJSONObject("schedule").getJSONArray("startDays").toString())
        assertEquals(7, document.getJSONArray("days").length())
        assertEquals(1500, document.getJSONArray("days").getJSONObject(0).getInt("viewingMillis"))
        assertEquals(2, document.getJSONArray("apps").length())
    }

    @Test
    fun requiresAContentUriWithAWriteGrant() {
        assertThrows(IOException::class.java) { runBlocking { export().write(Uri.EMPTY) } }
        assertThrows(SecurityException::class.java) {
            runBlocking { export().write(Uri.parse("content://test.documents/document/unselected")) }
        }
    }

    private fun export() = DataExport(context, activity, policies, appearance, Dispatchers.IO)
}
