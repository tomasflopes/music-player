plugins {
    id("musicplayer.kotlin.jvm")
    `java-test-fixtures`
}

dependencies {
    implementation(projects.core.model)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(testFixtures(projects.core.model))
    testFixturesImplementation(libs.kotlinx.coroutines.core)
    // FakeLibraryServer: tests and the debug screen only, never a release dependency (ADR 0127).
    testFixturesApi(libs.okhttp.mockwebserver)
}
