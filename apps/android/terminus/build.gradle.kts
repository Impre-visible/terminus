plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Version: TERMINUS_VERSION (CalVer, e.g. 2026.11.1) and TERMINUS_BUILD (CI run number).
val appVersion = providers.environmentVariable("TERMINUS_VERSION").orElse("0.0.0").get()
val appBuild = providers.environmentVariable("TERMINUS_BUILD").orElse("1").get().toInt()

android {
    namespace = "dev.chevrier.terminus"
    // Compose 1.13 requires API 37.1 (minor version, new AGP 9 DSL).
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "dev.chevrier.terminus"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.compileSdk.get().toInt()
        versionCode = appBuild
        versionName = appVersion
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Test APK installable directly: signed with the debug key.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    // Per-app language picker (Android 13+), from the generated values-xx folders.
    androidResources {
        generateLocaleConfig = true
    }
}

kotlin {
    jvmToolchain(libs.versions.jvm.get().toInt())
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.core)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.billing.ktx)
}

// Bundled network (same file as on iOS) served as an asset.
androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addStaticSourceDirectory("../../../data/networks")
    }
}
