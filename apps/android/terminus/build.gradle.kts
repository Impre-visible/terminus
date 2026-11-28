plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Version : TERMINUS_VERSION (CalVer, ex. 2026.11.1) et TERMINUS_BUILD (numéro de run CI).
val appVersion = providers.environmentVariable("TERMINUS_VERSION").orElse("0.0.0").get()
val appBuild = providers.environmentVariable("TERMINUS_BUILD").orElse("1").get().toInt()

android {
    namespace = "dev.chevrier.terminus"
    // Compose 1.13 exige l'API 37.1 (version mineure, nouveau DSL d'AGP 9).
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
            // APK de test installable directement : signé avec la clé de debug.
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

// Réseau embarqué (même fichier que sur iOS) servi comme asset.
androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addStaticSourceDirectory("../../../data/networks")
    }
}
