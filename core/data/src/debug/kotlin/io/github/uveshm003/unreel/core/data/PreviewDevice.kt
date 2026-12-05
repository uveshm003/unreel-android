package io.github.uveshm003.unreel.core.data

import io.github.uveshm003.unreel.core.model.ProtectedApp

sealed interface PreviewCompatibility {
    data class Supported(val versionCode: Long) : PreviewCompatibility
    data class Unsupported(val versionName: String?, val versionCode: Long) : PreviewCompatibility
    data object Missing : PreviewCompatibility
    data object Unavailable : PreviewCompatibility
}

/** Read on the IO dispatcher. The service and setup screen use the same packaged rules. */
interface PreviewDevice {
    fun compatibility(): PreviewCompatibility
    fun serviceEnabled(): Boolean?
    fun mayHaveRestrictedSettings(): Boolean
}

/** The setup check and service observe the same version even if the store is unavailable. */
suspend fun PreviewDevice.checkYouTubeBuild(history: UnsupportedBuilds): PreviewCompatibility {
    val status = compatibility()
    if (status is PreviewCompatibility.Unsupported) {
        history.remember(ProtectedApp.YouTube, status.versionCode)
    }
    return status
}
