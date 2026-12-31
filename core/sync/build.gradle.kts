plugins {
    id("musicplayer.kotlin.jvm")
    `java-test-fixtures`
}

dependencies {
    implementation(projects.core.model)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(testFixtures(projects.core.model))
    testFixturesImplementation(libs.kotlinx.coroutines.core)
    testFixturesApi(libs.okhttp.mockwebserver)
}
