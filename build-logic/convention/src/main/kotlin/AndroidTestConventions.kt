import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.android.build.api.variant.HostTestBuilder
import org.gradle.api.Project
import org.gradle.api.file.RegularFile
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.kotlin.dsl.configure
import org.gradle.process.CommandLineArgumentProvider

internal const val MERGED_MANIFEST_PROPERTY = "musicplayer.mergedManifest"

internal const val RELEASE_MANIFEST_PROPERTY = "musicplayer.releaseManifest"

internal fun Project.configureAndroidUnitTests() {
    configureUnitTests()
}

internal fun Project.exposeMergedManifestToUnitTests() {
    extensions.configure<ApplicationAndroidComponentsExtension> {
        val releaseManifest = objects.fileProperty()
        onVariants(selector().withBuildType("release")) { variant ->
            releaseManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
        }
        onVariants { variant ->
            val mergedManifest = variant.artifacts.get(SingleArtifact.MERGED_MANIFEST)
            variant.hostTests[HostTestBuilder.UNIT_TEST_TYPE]?.configureTestTask { test ->
                test.jvmArgumentProviders.add(ManifestArgument(MERGED_MANIFEST_PROPERTY, mergedManifest))
                test.jvmArgumentProviders.add(ManifestArgument(RELEASE_MANIFEST_PROPERTY, releaseManifest))
            }
        }
    }
}

private class ManifestArgument(
    @get:Input
    val property: String,
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    val manifest: Provider<RegularFile>,
) : CommandLineArgumentProvider {
    override fun asArguments(): Iterable<String> =
        listOf("-D$property=${manifest.get().asFile.absolutePath}")
}
