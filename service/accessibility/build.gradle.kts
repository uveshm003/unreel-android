plugins {
    alias(libs.plugins.unreel.android.library)
    alias(libs.plugins.unreel.hilt)
}

// Thin AccessibilityService adapter: builds NodeSnapshots, calls :core:detection and injected policy classes,
// runs actions. No business logic here (docs/PROJECT_BRIEF.md §2).
dependencies {
    implementation(projects.core.common)
    implementation(projects.core.data)
    implementation(projects.core.detection)
    testImplementation(testFixtures(projects.core.common))
    testImplementation(libs.androidx.dataStore.preferences)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}

val ruleAssets = layout.buildDirectory.dir("generated/ruleAssets/main")
val stageRules = tasks.register<Sync>("stageRules") {
    from(rootProject.file("core/detection/src/main/rules")) {
        include("*.json")
        into("rules")
    }
    into(ruleAssets)
}

android.sourceSets.getByName("main").assets.srcDir(ruleAssets.get().asFile)
tasks.matching { it.name == "preBuild" }.configureEach { dependsOn(stageRules) }
