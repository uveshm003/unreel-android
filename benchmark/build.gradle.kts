plugins {
    alias(libs.plugins.unreel.android.test)
}

android {
    buildTypes.getByName("debug").isDebuggable = false
    experimentalProperties["android.experimental.self-instrumenting"] = true
    defaultConfig.testInstrumentationRunner = "androidx.benchmark.junit4.AndroidBenchmarkRunner"
    sourceSets.getByName("debug").assets.srcDir(rootProject.file("core/detection/src/test/resources"))
}

dependencies {
    debugImplementation(projects.service.accessibility)
    debugImplementation(libs.androidx.test.core)
    implementation(projects.core.detection)
    implementation(libs.androidx.benchmark.micro)
    implementation(libs.androidx.test.runner)
}
