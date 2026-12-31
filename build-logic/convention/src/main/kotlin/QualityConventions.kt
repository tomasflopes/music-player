import com.android.build.api.dsl.Lint
import dev.detekt.gradle.extensions.DetektExtension
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask
import org.jlleitschuh.gradle.ktlint.KtlintExtension

internal fun Project.configureQuality() {
    pluginManager.apply("org.jlleitschuh.gradle.ktlint")
    pluginManager.apply("dev.detekt")

    tasks.withType<KotlinCompilationTask<*>>().configureEach { compilerOptions.allWarningsAsErrors.set(true) }
    extensions.configure<KtlintExtension> {
        ignoreFailures.set(false)
    }
    extensions.configure<DetektExtension> {
        buildUponDefaultConfig.set(true)
        config.setFrom(rootProject.file("config/detekt/detekt.yml"))
    }
}

internal fun Lint.failOnWarnings() {
    warningsAsErrors = true
    disable += // a new library release must not break the build
        listOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
}
