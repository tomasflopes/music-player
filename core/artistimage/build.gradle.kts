plugins {
    id("musicplayer.kotlin.jvm")
}

dependencies {
    testImplementation(testFixtures(projects.core.model))
    api(projects.core.model)
    testImplementation(projects.core.search)
    implementation(libs.kotlinx.serialization.json)
}
