plugins {
    id("musicplayer.kotlin.jvm")
}

dependencies {
    implementation(projects.core.model)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(testFixtures(projects.core.model))
}
