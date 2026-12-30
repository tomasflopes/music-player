plugins {
    id("musicplayer.android.application")
}

android {
    namespace = "dev.tomasflopes.musicplayer"
    defaultConfig {
        applicationId = "dev.tomasflopes.musicplayer"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    // The debug write spike puts the commit in its report header.
    buildFeatures { resValues = true }
    buildTypes {
        debug {
            val commit = providers.exec { commandLine("git", "rev-parse", "--short", "HEAD") }.standardOutput.asText
            resValue("string", "git_commit", commit.get().trim())
        }
        // Personal use: the release build is signed with the debug key so `installRelease` works without a keystore.
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("debug")
        }
    }
}

dependencies {
    implementation(projects.core.model)
    implementation(projects.core.sync)
    debugImplementation(testFixtures(projects.core.sync))
    implementation(projects.core.taste)
    implementation(projects.core.search)
    implementation(projects.core.artistimage)
    implementation(projects.core.analysis)
    implementation(projects.data)
    implementation(projects.playback)
    implementation(libs.androidx.work.runtime)
    // Artist photos, the one network use (ADR 0028): Coil with its OkHttp fetcher, allowed in :app only.
    implementation(libs.coil.compose)
    implementation(libs.reorderable)
    implementation(libs.coil.network.okhttp)
    implementation(libs.okhttp)
    implementation(libs.hilt.work)
    ksp(libs.hilt.work.compiler)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.hilt.lifecycle.viewmodel.compose)

    implementation(projects.core.tags)
    // Debug write spike: it reads song and play_event, and writes tags into its own test files.
    debugImplementation(libs.room.runtime)
    // Debug label screen: its session file and export are JSON.
    debugImplementation(libs.kotlinx.serialization.json)
    // Its own short-lived player; the app itself only reaches Media3 through :playback.
    debugImplementation(libs.media3.exoplayer)
    debugImplementation(testFixtures(projects.core.tags))
    testImplementation(testFixtures(projects.core.model))
    testImplementation(testFixtures(projects.core.sync))
    testImplementation(testFixtures(projects.core.analysis))
    testImplementation(testFixtures(projects.core.taste))
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.work.testing)
    androidTestImplementation(testFixtures(projects.core.sync))
    androidTestImplementation(libs.media3.session)
    androidTestImplementation(libs.hilt.android)
    kspAndroidTest(libs.hilt.compiler)
    androidTestImplementation(testFixtures(projects.core.tags))
}
