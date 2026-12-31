plugins {
    id("musicplayer.kotlin.jvm")
    `java-test-fixtures`
}

dependencies {
    testImplementation(testFixtures(projects.core.model))
    testImplementation(projects.core.model)
}

val samplesDir = layout.buildDirectory.dir("samples")

val generateSamples by tasks.registering(JavaExec::class) {
    group = "verification"
    description = "Writes the generated sample MP3 library to build/samples."
    classpath = sourceSets["testFixtures"].runtimeClasspath
    mainClass = "dev.tomasflopes.musicplayer.core.tags.SampleLibraryGenerator"
    argumentProviders.add(CommandLineArgumentProvider { listOf(samplesDir.get().asFile.absolutePath) })
    outputs.dir(samplesDir)
    doFirst { delete(samplesDir) }
}

val auditLibrary by tasks.registering(JavaExec::class) {
    group = "verification"
    description = "Reads the tags of every MP3 under -Proot=<music folder> and writes build/tag-audit."
    classpath = sourceSets["test"].runtimeClasspath
    mainClass = "dev.tomasflopes.musicplayer.core.tags.audit.LibraryAudit"
    val root = providers.gradleProperty("root")
    val albums = providers.gradleProperty("albums").orElse("")
    val auditDir = layout.buildDirectory.dir("tag-audit")
    argumentProviders.add(
        CommandLineArgumentProvider { listOf(root.get(), auditDir.get().asFile.absolutePath, albums.get()) },
    )
    outputs.upToDateWhen { false }
}
