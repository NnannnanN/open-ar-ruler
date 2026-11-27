plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

fun resolveNonBlank(
    propertyName: String,
    envName: String,
): String? {
    val fromProperty = providers.gradleProperty(propertyName).orNull
    if (!fromProperty.isNullOrBlank()) {
        return fromProperty
    }
    val fromEnv = System.getenv(envName)
    return if (!fromEnv.isNullOrBlank()) fromEnv else null
}

val appVersionName = resolveNonBlank("versionName", "APP_VERSION_NAME") ?: "0.1.0"
val rawVersionCode = resolveNonBlank("versionCode", "APP_VERSION_CODE")
val appVersionCode =
    if (rawVersionCode != null) {
        val parsed = rawVersionCode.toIntOrNull()
        if (parsed == null || parsed <= 0) {
            throw GradleException("Invalid versionCode '$rawVersionCode'. Must be a positive integer.")
        }
        parsed
    } else {
        1
    }

val releaseKeystorePath = System.getenv("RELEASE_KEYSTORE_PATH")?.takeIf { it.isNotBlank() }
val releaseKeystorePassword = System.getenv("RELEASE_KEYSTORE_PASSWORD")?.takeIf { it.isNotBlank() }
val releaseKeyAlias = System.getenv("RELEASE_KEY_ALIAS")?.takeIf { it.isNotBlank() }
val releaseKeyPassword = System.getenv("RELEASE_KEY_PASSWORD")?.takeIf { it.isNotBlank() }

val signingInputs =
    listOf(
        releaseKeystorePath,
        releaseKeystorePassword,
        releaseKeyAlias,
        releaseKeyPassword,
    )
val configuredSigningInputs = signingInputs.count { it != null }
if (configuredSigningInputs in 1..3) {
    throw GradleException("Incomplete release signing configuration ($configuredSigningInputs/4).")
}
val hasReleaseSigning = configuredSigningInputs == 4
if (hasReleaseSigning && !file(releaseKeystorePath!!).isFile) {
    throw GradleException("Release keystore file not found at '$releaseKeystorePath'.")
}

android {
    namespace = "com.openarruler"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.openarruler"
        minSdk = 26
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseKeystorePath!!)
                storePassword = releaseKeystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig =
                if (hasReleaseSigning) {
                    signingConfigs.getByName("release")
                } else {
                    signingConfigs.getByName("debug")
                }
        }
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    kotlinOptions {
        jvmTarget = "21"
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    lint {
        warningsAsErrors = false
        abortOnError = true
        fatal.add("MissingTranslation")
        fatal.add("ExtraTranslation")
    }
}

androidComponents {
    beforeVariants(selector().withBuildType("release")) { variantBuilder ->
        variantBuilder.enableUnitTest = false
    }
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:ar"))
    implementation(project(":feature:ruler"))

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    testImplementation(libs.junit4)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)

    debugImplementation(libs.compose.material.icons.extended)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)
}
