import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room3)
    alias(libs.plugins.baselineprofile)
}

// Release key from env (CI) or local.properties (dev machine). Without one, release builds use the
// debug key, which is fine for local benchmarks but cannot update an installed CI build.
val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use(::load)
}
fun signingValue(env: String, local: String): String? =
    providers.environmentVariable(env).orNull ?: localProps.getProperty(local)
val releaseKeystore = signingValue("LIFTBOOK_KEYSTORE", "liftbook.keystore")

android {
    namespace = "app.liftbook"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "app.liftbook"
        minSdk = 35
        targetSdk = 37
        versionCode = 1
        versionName = "0.1"
        // Only arm64 phones are targeted; skips three unused copies of the bundled native libs.
        ndk { abiFilters += "arm64-v8a" }
    }

    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = signingValue("LIFTBOOK_KEYSTORE_PASSWORD", "liftbook.keystorePassword")
                keyAlias = signingValue("LIFTBOOK_KEY_ALIAS", "liftbook.keyAlias")
                keyPassword = signingValue("LIFTBOOK_KEY_PASSWORD", "liftbook.keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
    }
}

// Benchmarks and Baseline Profile runs install their own copy of the app, so they never touch real training data.
androidComponents {
    onVariants(selector().withBuildType("benchmarkRelease")) { it.applicationId.set("app.liftbook.bench") }
    onVariants(selector().withBuildType("nonMinifiedRelease")) { it.applicationId.set("app.liftbook.bench") }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
        optIn.add("androidx.compose.material3.ExperimentalMaterial3ExpressiveApi")
    }
}

room3 {
    schemaDirectory("$projectDir/schemas")
}

baselineProfile {
    saveInSrc = true
    automaticGenerationDuringBuild = false
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.room3.runtime)
    implementation(libs.sqlite.bundled)
    ksp(libs.room3.compiler)
    implementation(libs.datastore.preferences)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.health.connect)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.work.runtime)
    implementation(libs.reorderable)
    implementation(libs.kotlinx.serialization.core)

    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.metrics.performance)
    baselineProfile(project(":benchmark"))

    testImplementation(libs.junit)
}
