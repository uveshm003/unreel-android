package io.github.uveshm003.unreel

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import io.github.uveshm003.unreel.widget.observePinnedWidgets

@HiltAndroidApp
class UnreelApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        installDebugTools()
        observePinnedWidgets(this)
    }
}
