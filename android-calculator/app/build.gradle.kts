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
        versionCode = 5
        versionName = "1.0.0"
    }

    androidResources {
        localeFilters += listOf("en")
    }

    // Release key from the environment (CI secrets). All four must be non-blank, else the debug key is used.
    signingConfigs {
        val env = { name: String ->
            providers.environmentVariable(name).orNull?.takeIf { it.isNotBlank() }
        }
        val path = env("SIGNING_STORE_FILE")
        val storeSecret = env("SIGNING_STORE_PASSWORD")
        val alias = env("SIGNING_KEY_ALIAS")
        val keySecret = env("SIGNING_KEY_PASSWORD")
        if (path != null && storeSecret != null && alias != null && keySecret != null) {
            create("release") {
                storeFile = file(path)
                storePassword = storeSecret
                keyAlias = alias
                keyPassword = keySecret
            }
        }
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
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    // Startup-profile driven DEX layout (needs a startup-prof.txt to have any effect).
    experimentalProperties["android.experimental.r8.dex-startup-optimization"] = true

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
