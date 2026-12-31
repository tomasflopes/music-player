# 0177: Warnings fail the build

Date: 2026-12-31 · Status: proposed

**Context.** Kotlin and Android Lint warnings had piled up unread, and a new one looked like the old ones.
**Decision.** The convention plugins set Kotlin `allWarningsAsErrors` on every compile task of every module, tests included, and Lint `warningsAsErrors` in every Android module. A warning that has to stay is suppressed at its place, with the reason on the same line; `@OptIn` needs none.
Exempt: the Lint checks `GradleDependency`, `NewerVersionAvailable` and `AndroidGradlePluginVersion`, because a new library release must not break the build. Gradle's `--warning-mode fail` is not set, because detekt 2.0.0-alpha.6 calls a deprecated Gradle API itself.
**Alternatives.** A Lint baseline: it hides old findings instead of removing them. Failing only on CI: the same warnings would be found later.
**Consequences.** A version update of Kotlin, AGP or a library can stop the build until its new warnings are fixed or suppressed.
