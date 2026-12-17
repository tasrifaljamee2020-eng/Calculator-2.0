// Top-level build file.
//
// AGP 9+ ships built-in Kotlin support, so `org.jetbrains.kotlin.android` must NOT be applied.
// Only the Compose compiler plugin is added (its version matches the Kotlin version AGP 9.2 bundles).
plugins {
    id("com.android.application") version "9.2.1" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.3.10" apply false
}
