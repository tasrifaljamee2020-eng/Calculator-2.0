import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    // AGP 9+ has built-in Kotlin: do NOT apply org.jetbrains.kotlin.android here.
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.tasri.calculator"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.tasri.calculator"
        minSdk = 26
        targetSdk = 37
        versionCode = 3
        versionName = "0.8.0"
    }

    buildTypes {
        release {
            // R8 full mode: code shrinking, optimisation and obfuscation + resource shrinking.
            // This is what removes the multi-second cold start of the unoptimised debug build.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // No private keystore in CI: sign with the debug key so app-release.apk is installable.
            // Fine for sideloading/testing; use a real upload key before any store release.
            signingConfig = signingConfigs.getByName("debug")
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

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.11.01")
    implementation(composeBom)

    // Compose UI + Material 3 (1.5.x via the BOM)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // Activity / lifecycle (not managed by the Compose BOM)
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")

    // Local-only storage (calculation history + customization). No network libraries anywhere.
    implementation("androidx.datastore:datastore-preferences:1.3.0")

    // Installs the Baseline Profile (src/main/baseline-prof.txt) on the first launch. Sideloaded APKs have no Play
    // delivery, so without this the profile would sit unused inside the APK. Adds no permissions.
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")

    testImplementation("junit:junit:4.13.2")
}
