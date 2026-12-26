import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.androidx.baseline.profile)
    alias(libs.plugins.compose.compiler)
}

// Debug and release builds are signed with this app's own key, so every machine produces the same
// signature and installs update in place. The key lives in the git-ignored .signing/ directory.
// .signing/signing.properties describes it (file names are relative to .signing/):
//   storeFile, storePassword, keyAlias, keyPassword   this app's key
// Without the file, builds fall back to the machine's own debug key, which Android rejects as an
// update to the installed app.
val signing = rootProject.file(".signing/signing.properties")
    .takeIf { it.isFile }
    ?.let { file -> Properties().apply { file.inputStream().use(::load) } }

fun signingFile(key: String): File? =
    signing?.getProperty(key)?.let { rootProject.file(".signing/$it") }

android {
    namespace = "com.local.rewardcards"
    compileSdk { version = release(37) { minorApiLevel = 1 } }

    defaultConfig {
        applicationId = "com.local.rewardcards"
        minSdk = 26
        targetSdk = 36
        versionCode = 4
        versionName = "1.2.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (signing != null) {
            create("project") {
                storeFile = signingFile("storeFile")
                storePassword = signing.getProperty("storePassword")
                keyAlias = signing.getProperty("keyAlias")
                keyPassword = signing.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            if (signing != null) {
                signingConfig = signingConfigs.getByName("project")
            }
        }
        release {
            if (signing != null) {
                signingConfig = signingConfigs.getByName("project")
            }
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

kotlin {
    jvmToolchain(17)
}

baselineProfile {
    automaticGenerationDuringBuild = false
    mergeIntoMain = true
    saveInSrc = true
    filter { include("com.local.rewardcards.**") }
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.compose.runtime)
    implementation(libs.compose.ui)
    implementation(libs.androidx.profileinstaller)

    debugImplementation(libs.androidx.compose.ui.test.manifest)
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.uiautomator)
    baselineProfile(project(":baselineprofile"))
}
