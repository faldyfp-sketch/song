buildscript {
    dependencies {
        // AGP 9 membawa Kotlin sendiri; baris ini menaikkan versinya agar sama dengan plugin Compose.
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.21")
    }
}
plugins {
    id("com.android.application") version "9.4.1" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
}