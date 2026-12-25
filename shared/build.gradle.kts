plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
}

kotlin {
    androidLibrary {
        namespace = "com.local.rewardcards.shared"
        compileSdk { version = release(37) { minorApiLevel = 1 } }
        minSdk = 26
    }
    jvm("desktop")
    jvmToolchain(17)

    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.animation)
            implementation(libs.coroutines.core)
        }
        // ZXing is a Java library, so the cards and the screens are compiled into both JVM targets.
        listOf("androidMain", "desktopMain").forEach { name ->
            getByName(name) {
                kotlin.srcDir("src/jvmShared/kotlin")
                dependencies { api(libs.zxing.core) }
            }
        }
    }
}
