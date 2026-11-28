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

// Applis Android : incluses seulement si un SDK Android est configuré (ANDROID_HOME ou
// local.properties), pour que les modules JVM restent utilisables sans SDK.
val localProps = file("local.properties")
val hasAndroidSdk = System.getenv("ANDROID_HOME") != null ||
    System.getenv("ANDROID_SDK_ROOT") != null ||
    (localProps.exists() && localProps.readText().contains("sdk.dir"))
if (hasAndroidSdk) {
    include(":apps:android:terminus")
    include(":apps:android:recorder")
}
