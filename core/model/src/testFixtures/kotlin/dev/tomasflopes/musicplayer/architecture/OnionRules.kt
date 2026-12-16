package dev.tomasflopes.musicplayer.architecture

import com.tngtech.archunit.core.domain.JavaClasses
import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses

/**
 * The onion rules from CLAUDE.md, written once and run by every module's own `ArchitectureTest` (ADR 0013).
 *
 * - `:core:*` is pure Kotlin: no Android types, nothing from the outer layers.
 * - `:core:model` is the centre: it depends on no other core module. Every other core module may use `:core:model`
 *   and nothing else from core.
 * - `:data` and `:playback` depend inward only: never on each other, on `:app` code, or on a sibling outer layer.
 * - `:tools:*` (JVM command-line tools, ADR 0053) depend on `:core:*` only; nothing depends on a tool.
 */
object OnionRules {
    private const val ROOT = "dev.tomasflopes.musicplayer"
    private const val MODEL = "model"
    private const val TOOLS = "tools"
    private val coreModules = listOf(MODEL, "tags", "search", "taste", "analysis", "artistimage", "sync")
    private val libraryPackages = listOf("java..", "javax..", "kotlin..", "kotlinx..", "org.jetbrains..")
    private val outerLayers = listOf("data", "playback", "ui", "di", TOOLS)

    /** Checks one `:core:<module>`; call it from that module's tests. */
    fun checkCore(module: String) {
        val classes = import("$ROOT.core.$module")
        noClasses()
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("android..", "androidx..", *packages(outerLayers.map { "$ROOT.$it.." }))
            .because(":core:$module is pure Kotlin and must not know Android or the outer layers")
            .check(classes)

        val forbiddenCore = coreModules.filter { it != module && it != MODEL }
        noClasses()
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(*packages(forbiddenCore.map { "$ROOT.core.$it.." }))
            .because(":core:$module may depend on :core:$MODEL only, never on a sibling core module")
            .check(classes)

        if (module == MODEL) {
            noClasses()
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(*packages(coreModules.filter { it != MODEL }.map { "$ROOT.core.$it.." }))
                .because(":core:$MODEL is the centre of the onion and depends on nothing outward")
                .check(classes)
        }
    }

    /** Checks an outer module (`data` or `playback`): it may use core, never a sibling outer layer. */
    fun checkOuter(layer: String) {
        require(layer in outerLayers) { "Unknown layer $layer" }
        val classes = import("$ROOT.$layer")
        noClasses()
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(*packages(outerLayers.filter { it != layer }.map { "$ROOT.$it.." }))
            .because(":$layer depends inward on :core:* only, never on a sibling or on :app")
            .check(classes)
    }

    /**
     * Checks one `:tools:<tool>`: its own package, `:core:*` and the JDK and Kotlin libraries are all it may use.
     * No Android, no outer layer, no other tool. The core and outer rules above keep every other layer off tools.
     */
    fun checkTool(tool: String) {
        val toolPackage = "$ROOT.$TOOLS.$tool"
        val imported = import(toolPackage)
        val allowed = listOf("$toolPackage..", "$ROOT.core..") + libraryPackages
        classes()
            .that()
            .resideInAPackage("$toolPackage..")
            .should()
            .onlyDependOnClassesThat()
            .resideInAnyPackage(*packages(allowed))
            .because(":tools:$tool depends on :core:* only: no Android, no outer layer, no other tool")
            .check(imported)
    }

    private fun import(modulePackage: String): JavaClasses =
        ClassFileImporter()
            .withImportOption(ImportOption.DoNotIncludeTests())
            .importPackages(modulePackage)
            .also { check(it.isNotEmpty()) { "No classes found under $modulePackage; the rule would pass vacuously" } }

    private fun packages(names: List<String>): Array<String> = names.toTypedArray()
}
