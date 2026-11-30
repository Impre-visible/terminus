rootProject.name = "terminus"

pluginManagement {
    repositories {
        google()
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

include(":shared")
include(":tools:inspect")
include(":tools:gtfs")

// Android apps: included only when an Android SDK is configured (ANDROID_HOME or
// local.properties), so the JVM modules stay usable without an SDK.
val localProps = file("local.properties")
val hasAndroidSdk = System.getenv("ANDROID_HOME") != null ||
    System.getenv("ANDROID_SDK_ROOT") != null ||
    (localProps.exists() && localProps.readText().contains("sdk.dir"))
if (hasAndroidSdk) {
    include(":apps:android:terminus")
    include(":apps:android:recorder")
}
