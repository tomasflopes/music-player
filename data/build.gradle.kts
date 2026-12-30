plugins {
    id("musicplayer.android.library")
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "dev.tomasflopes.musicplayer.data"
    // For BuildConfig.DEBUG: timings are logged in debug builds only (ADR 0140).
    buildFeatures.buildConfig = true
    // Room's exported schemas, read by MigrationTestHelper in the instrumented tests.
    sourceSets.getByName("androidTest").assets.srcDir("$projectDir/schemas")
    // Generated MP3s and their reference, shared with :tools:analyser's ffmpeg test (ADR 0053).
    sourceSets.getByName("androidTest").assets.srcDir(rootProject.file("testdata/analysis"))
    // The model fixtures bring JUnit 5 jars, which repeat their licence files.
    packaging.resources.excludes += listOf("META-INF/LICENSE*.md", "META-INF/NOTICE*.md")
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    testImplementation(testFixtures(projects.core.model))
    testImplementation(testFixtures(projects.core.taste))
    testImplementation(libs.kotlinx.coroutines.test)
    implementation(projects.core.model)
    implementation(projects.core.sync)
    implementation(projects.core.analysis)
    implementation(projects.core.tags)
    implementation(projects.core.search)
    implementation(projects.core.artistimage)
    implementation(projects.core.taste)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.work)
    ksp(libs.hilt.work.compiler)

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.room.testing)
    androidTestImplementation(libs.androidx.work.testing)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(testFixtures(projects.core.model))
    androidTestImplementation(testFixtures(projects.core.sync))
    androidTestImplementation(testFixtures(projects.core.tags))
    androidTestImplementation(testFixtures(projects.core.analysis))
    androidTestImplementation(testFixtures(projects.core.taste))
}
