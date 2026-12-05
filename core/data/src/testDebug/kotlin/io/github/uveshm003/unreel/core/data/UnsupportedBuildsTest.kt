package io.github.uveshm003.unreel.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import io.github.uveshm003.unreel.core.model.ProtectedApp
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class UnsupportedBuildsTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun recordsOnlyTheLatestUnsupportedVersionForTheSelectedPackage() = runTest {
        val store = PreferenceDataStoreFactory.create(scope = backgroundScope) {
            File(folder.root, "history.preferences_pb")
        }
        val history = UnsupportedBuilds(store)
        val device = object : PreviewDevice {
            var installed: PreviewCompatibility = PreviewCompatibility.Unsupported("example", 10L)
            override fun compatibility() = installed
            override fun serviceEnabled() = false
            override fun mayHaveRestrictedSettings() = false
        }
        device.checkYouTubeBuild(history)
        device.installed = PreviewCompatibility.Unsupported("example", LATEST_UNSUPPORTED)
        device.checkYouTubeBuild(history)
        device.installed = PreviewCompatibility.Supported(LATEST_UNSUPPORTED + 1)
        device.checkYouTubeBuild(history)
        val reopened = UnsupportedBuilds(store)
        assertEquals(LATEST_UNSUPPORTED, reopened.last(ProtectedApp.YouTube.packageName))
        assertNull(reopened.last(ProtectedApp.Instagram.packageName))
    }
}

private const val LATEST_UNSUPPORTED = 11L
