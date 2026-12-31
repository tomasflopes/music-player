plugins {
    id("musicplayer.kotlin.jvm")
    `java-test-fixtures`
}

dependencies {
    api(libs.kotlinx.coroutines.core)

    testFixturesApi(libs.archunit.junit5)
}
