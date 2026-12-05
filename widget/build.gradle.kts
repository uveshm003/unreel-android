plugins {
    alias(libs.plugins.unreel.android.library.compose)
    alias(libs.plugins.unreel.hilt)
}

// Glance home-screen widget + Quick Settings tile.
dependencies {
    debugImplementation(libs.androidx.core.ktx)
    debugImplementation(libs.androidx.glance.appwidget)
    implementation(projects.core.data)
    implementation(projects.core.designsystem)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.robolectric)
}
