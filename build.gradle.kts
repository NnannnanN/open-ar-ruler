plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.spotless)
}

spotless {
    kotlinGradle {
        target("*.gradle.kts")
        ktlint("1.3.1")
    }
}

subprojects {
    afterEvaluate {
        if (subprojects.isEmpty()) {
            apply(plugin = "com.diffplug.spotless")
            configure<com.diffplug.gradle.spotless.SpotlessExtension> {
                kotlin {
                    target("**/*.kt")
                    targetExclude("**/build/**")
                    ktlint("1.3.1").editorConfigOverride(
                        mapOf(
                            "ktlint_standard_filename" to "disabled",
                            "ktlint_standard_function-naming" to "disabled",
                        ),
                    )
                }
                kotlinGradle {
                    target("*.gradle.kts")
                    ktlint("1.3.1")
                }
            }
        }
    }
}
