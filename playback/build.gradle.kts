plugins {
    id("musicplayer.android.library")
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "dev.tomasflopes.musicplayer.playback"
    sourceSets.getByName("androidTest").assets.srcDir(rootProject.file("testdata/transitions"))
    listOf("test", "androidTest").forEach {
        sourceSets
            .getByName(it)
            .kotlin.directories
            .add("src/sharedTest/kotlin")
    }
}

detekt {
    source.from("src/sharedTest/kotlin")
}

dependencies {
    testImplementation(testFixtures(projects.core.model))
    testImplementation(libs.kotlinx.coroutines.test)
    implementation(projects.core.model)
    implementation(projects.core.taste)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.kotlinx.coroutines.test)
}
