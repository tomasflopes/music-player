plugins {
    id("musicplayer.kotlin.jvm")
}

dependencies {
    testImplementation(testFixtures(projects.core.model))
    api(projects.core.model)
    implementation(libs.kotlinx.serialization.json)
}
