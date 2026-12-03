package io.github.uveshm003.unreel

import android.app.Application

/** Release builds: no debug tooling. */
internal fun Application.installDebugTools() = Unit
