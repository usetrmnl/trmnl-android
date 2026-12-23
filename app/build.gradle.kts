@file:OptIn(dev.zacsweers.metro.gradle.ExperimentalMetroGradleApi::class)

import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.parcelize)
    alias(libs.plugins.kotlinter)
    alias(libs.plugins.kotlinx.kover)
    alias(libs.plugins.ksp)
    alias(libs.plugins.metro)
}

// Load secret.properties file for local development
val secretPropsFile = rootProject.file("secret.properties")
if (secretPropsFile.exists()) {
    val secretProps = Properties()
    secretProps.load(secretPropsFile.inputStream())
    secretProps.forEach { key: Any, value: Any ->
        project.ext.set(key.toString(), value.toString())
    }
    logger.lifecycle("✅ Loaded `secret.properties` with ${secretProps.size} properties")
} else {
    logger.lifecycle("ℹ️ `secret.properties` file not found at ${secretPropsFile.absolutePath}")
}

android {
    namespace = "ink.trmnl.android"
    compileSdk = 37

    defaultConfig {
        // The application ID is the unique identifier for the app on the Play Store and other app stores.
        applicationId = "ink.trmnl.android"
        
        // Minimum SDK is Android 9.0 (Pie) with 94% Android devices coverage
        // Can't be lower than 28, See https://github.com/usetrmnl/trmnl-android/pull/56
        minSdk = 28

        // See https://apilevels.com/
        targetSdk = 37 // Android 17.0
        
        // ⚠️ App versioning update is required in multiple places.
        // 👇🏽 Use the following workflow to update versions everywhere automatically ♻️
        // https://github.com/usetrmnl/trmnl-android/actions/workflows/version-management.yml
        versionCode = 41
        versionName = "2.16.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        getByName("debug") {
            storeFile = file("${rootProject.projectDir}/keystore/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        
        create("release") {
            // Production keystore for release builds
            // The keystore file should be decoded from KEYSTORE_BASE64 secret in CI/CD
            storeFile = file("${rootProject.projectDir}/keystore/trmnl-app-release.keystore")

            // Values come from CI/CD secrets or local secret.properties file
            // Note: keyPassword is set to the same value as storePassword because this PKCS12 keystore
            // requires the store password to be used for both store and key access
            val storePass = System.getenv("KEYSTORE_PASSWORD") ?: project.findProperty("KEYSTORE_PASSWORD") as String?
            val keyAliasValue = System.getenv("KEY_ALIAS") ?: project.findProperty("KEY_ALIAS") as String?
            
            storePassword = storePass
            keyAlias = keyAliasValue
            keyPassword = storePass
        }
    }

    buildTypes {
        release {
            // Enables code shrinking, obfuscation, and optimization
            // See https://github.com/usetrmnl/trmnl-android/issues/199
            isMinifyEnabled = true

            // Enables resource shrinking, which is performed by the Android Gradle plugin.
            // See https://github.com/usetrmnl/trmnl-android/issues/199
            isShrinkResources = true

            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )

            // CI: Uses environment variables from secrets
            // Local: Uses `secret.properties` file (automatically loaded by Gradle)
            signingConfig = signingConfigs.getByName("release")
        }
        
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Disables dependency metadata to improve privacy
    // See https://developer.android.com/reference/tools/gradle-api/8.9/com/android/build/api/dsl/DependenciesInfo
    dependenciesInfo {
        // Disables dependency metadata when building APKs.
        includeInApk = false
        // Disables dependency metadata when building Android App Bundles.
        includeInBundle = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
    }
}

// Kotlin Code Coverage - https://github.com/Kotlin/kotlinx-kover
kover {
    // Configure reports for the debug build variant
    // Key tasks:
    // - koverHtmlReportDebug - Generates HTML coverage report for 'debug' variant
    // - koverXmlReportDebug - Generates XML coverage report for 'debug' variant
    // - koverVerifyDebug - Verifies coverage rules for 'debug' variant
    reports {
        // filters for all report types of all build variants
        filters {
            excludes {
                androidGeneratedClasses()
                // Exclude generated code and UI boilerplate to focus coverage on business logic
                classes(
                    // Metro / DI generated factories and binders
                    "*$$$*",
                    "*_Factory*",
                    "*Factory$*",
                    // Moshi generated adapters
                    "*JsonAdapter*",
                    // Circuit generated code
                    "*Circuit*",
                    // Compose UI Composables, screens, themes, and views
                    "*.ui.theme.*",
                    "*ScreenKt*",
                    "*ViewKt*",
                    "*ContentKt*",
                    "*ComponentsKt*",
                    "*BottomSheetKt*",
                    "*PreviewKt*",
                    "*ComposableSingletons*",
                    // Android UI entry points
                    "*Activity*",
                    "*Application*",
                )
                annotatedBy(
                    "androidx.compose.runtime.Composable",
                    "androidx.compose.ui.tooling.preview.Preview",
                    "*Composable",
                    "*Parcelize",
                    "*Preview",
                    "javax.annotation.processing.Generated",
                )
            }
        }

        variant("release") {
            // verification only for 'release' build variant
            verify {
                rule {
                    minBound(50)
                }
            }
        }
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.window)
    implementation(libs.androidx.work.runtime.ktx)

    implementation(libs.circuit.foundation)
    implementation(libs.circuit.overlay)
    implementation(libs.circuitx.adaptive)
    implementation(libs.circuitx.android)
    implementation(libs.circuitx.effects)
    implementation(libs.circuitx.gestureNav)
    implementation(libs.circuitx.overlays)
    implementation(libs.androidx.compose.materialWindow)
    implementation(libs.androidx.adaptive)
    implementation(libs.core.ktx)

    implementation(libs.metrox.android)

    // Timber
    implementation(libs.timber)

    // Retrofit
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.retrofit.converter.moshi)

    // WorkManager
    implementation(libs.androidx.work.runtime.ktx)

    // OkHttp
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging.interceptor)

    // Moshi
    implementation(libs.moshi.kotlin)
    ksp(libs.moshi.kotlin.codegen)

    // Coil
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    // EitherNet
    implementation(libs.eithernet)
    implementation(libs.eithernet.integration.retrofit)

    // Google Play In-App Review
    implementation(libs.play.review.ktx)

    // Testing
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.ui.test.junit4)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    debugImplementation(libs.androidx.ui.test.manifest)
    debugImplementation(libs.androidx.ui.tooling)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.test.mockk)
    testImplementation(libs.test.robolectric)
    testImplementation(libs.test.truth)
    testImplementation(libs.test.turbine)
}

// Generate Circuit Presenter/Ui factories with Metro's compiler plugin instead of Circuit's KSP processor
metro {
    enableCircuitCodegen.set(true)
}

// Enable dynamic agent loading for tests needed by MockK
// https://github.com/hossain-khan/android-trmnl-display/pull/106#issuecomment-2826350990
tasks.withType<Test> {
    jvmArgs("-XX:+EnableDynamicAgentLoading")
}
