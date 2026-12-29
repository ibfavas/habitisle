plugins {
    kotlin("multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("org.jetbrains.compose")
    kotlin("plugin.compose")
    kotlin("plugin.serialization")
}

kotlin {
    jvmToolchain(17)
    android {
        namespace = "com.ibfavas.habitisle.shared"
        androidResources { enable = true }
        compileSdk {
            version = release(37) { minorApiLevel = 1 }
        }
        minSdk = 24
    }
    jvm()
    sourceSets {
        commonMain.dependencies {
            implementation("org.jetbrains.compose.components:components-resources:1.13.0")
            implementation("org.jetbrains.compose.ui:ui-backhandler:1.13.0")
            implementation("org.jetbrains.compose.runtime:runtime:1.13.0")
            api("org.jetbrains.compose.ui:ui:1.13.0")
            implementation("org.jetbrains.compose.foundation:foundation:1.13.0")
            implementation("org.jetbrains.compose.material3:material3:1.13.0")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
            api("org.jetbrains.kotlinx:kotlinx-datetime:0.9.1")
        }
        commonTest.dependencies { implementation(kotlin("test")) }
    }
}

compose.resources {
    packageOfResClass = "com.ibfavas.habitisle.resources"
}
