package io.github.uveshm003.unreel.service.accessibility

import android.view.accessibility.AccessibilityNodeInfo
import io.github.uveshm003.unreel.core.model.ProtectedApp
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class WindowSnapshotTest {
    @Test
    fun keepsStructureAndOmitsScreenContentAtEveryDepth() {
        val root = node()
        shadowOf(root).addChild(node())
        val snapshot = assertNotNull(WindowSnapshot(limit = 2, depthLimit = 1).read(root))
        assertEquals("android.view.View", snapshot.className)
        assertNull(snapshot.contentDescription)
        assertNull(snapshot.children.single().contentDescription)
    }

    @Test
    fun rejectsTheWholeWindowWhenAChildIsOutsideTheCaptureBoundary() {
        val root = node()
        shadowOf(root).addChild(node())
        assertNull(WindowSnapshot(limit = 1).read(root))
        assertNull(WindowSnapshot(depthLimit = 0).read(root))
        shadowOf(root).addChild(node("test.other"))
        assertNull(WindowSnapshot().read(root))
    }

    private fun node(app: String = ProtectedApp.YouTube.packageName): AccessibilityNodeInfo =
        AccessibilityNodeInfo.obtain().apply {
            packageName = app
            className = "android.view.View"
            text = "Example caption"
            contentDescription = "Example description"
        }
}
