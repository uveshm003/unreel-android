package io.github.uveshm003.unreel.service.accessibility

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageInfo
import android.view.accessibility.AccessibilityManager
import androidx.test.core.app.ApplicationProvider
import io.github.uveshm003.unreel.core.data.PreviewCompatibility
import io.github.uveshm003.unreel.core.model.ProtectedApp
import kotlin.test.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class AndroidPreviewDeviceTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val device = AndroidPreviewDevice(context)

    @Test
    fun installingAndUpdatingYouTubeIsComparedWithTheShippedRule() {
        val verified = checkNotNull(device.rules?.rules?.maxOfOrNull { checkNotNull(it.versionCode?.min) })
        assertEquals(PreviewCompatibility.Missing, device.compatibility())
        install(verified)
        assertEquals(PreviewCompatibility.Supported(verified), device.compatibility())
        install(verified + 1)
        assertEquals(PreviewCompatibility.Unsupported("fixture", verified + 1), device.compatibility())
    }

    @Test
    fun onlyTheUnreelServiceCountsAsEnabled() {
        val manager = checkNotNull(context.getSystemService(AccessibilityManager::class.java))
        val shadow = shadowOf(manager)
        val own = ComponentName(context, UnreelAccessibilityService::class.java)
        fun service(component: ComponentName) = object : AccessibilityServiceInfo() {
            override fun getId(): String = component.flattenToShortString()
        }
        shadow.setEnabledAccessibilityServiceList(listOf(service(ComponentName(context, "other.Service"))))
        assertEquals(false, device.serviceEnabled())
        shadow.setEnabledAccessibilityServiceList(listOf(service(own)))
        assertEquals(true, device.serviceEnabled())
        shadow.setEnabledAccessibilityServiceList(emptyList())
        assertEquals(false, device.serviceEnabled())
    }

    @Test
    fun restrictedSettingsHelpDependsOnAndroidVersionAndInstaller() {
        val current = android.os.Build.VERSION_CODES.TIRAMISU
        val store = android.content.pm.PackageInstaller.PACKAGE_SOURCE_STORE
        val local = android.content.pm.PackageInstaller.PACKAGE_SOURCE_LOCAL_FILE
        assertEquals(false, needsInstallGuide(current - 1, null, local))
        assertEquals(true, needsInstallGuide(current, null, local))
        assertEquals(true, needsInstallGuide(current, "com.android.shell", null))
        assertEquals(false, needsInstallGuide(current, "com.android.vending", null))
        assertEquals(false, needsInstallGuide(current, "com.sec.android.app.samsungapps", local))
        assertEquals(false, needsInstallGuide(current, "another.store", store))
    }

    private fun install(code: Long) {
        shadowOf(context.packageManager).installPackage(
            PackageInfo().apply {
                packageName = ProtectedApp.YouTube.packageName
                versionName = "fixture"
                longVersionCode = code
            },
        )
    }
}
