plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.roborazzi) apply false
}

// `./gradlew prefetch`: download every dependency once (used by tools/claude-setup.sh) so later builds can run --offline.
tasks.register("prefetch") {
    notCompatibleWithConfigurationCache("resolves all configurations on purpose")
    doLast {
        allprojects.forEach { p ->
            p.configurations.filter { it.isCanBeResolved }.forEach { c ->
                runCatching { c.resolve() }.onFailure { logger.warn("prefetch: ${p.path}:${c.name} ${it.message}") }
            }
        }
    }
}
