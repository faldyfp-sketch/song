plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "id.pembersihhp"
    compileSdk = 37

    defaultConfig {
        applicationId = "id.pembersihhp"
        minSdk = 26
        targetSdk = 37
        versionCode = 5
        versionName = "1.4"
        // Alamat rules.json di GitHub, diatur di gradle.properties. Kosong berarti tanpa pembaruan.
        val rulesUrl = providers.gradleProperty("rulesUrl").getOrElse("")
        buildConfigField("String", "RULES_URL", "\"$rulesUrl\"")
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    sourceSets["main"].assets.directories.add("../rules")
    packaging.resources.excludes += setOf(
        "META-INF/{AL2.0,LGPL2.1,DEPENDENCIES,INDEX.LIST}",
        "META-INF/{LICENSE,NOTICE}*",
        "META-INF/versions/9/OSGI-INF/MANIFEST.MF",
    )
    testOptions { unitTests.isIncludeAndroidResources = true }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.06.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.12.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.10.0")
    implementation("com.anthropic:anthropic-java:3.27.0")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20250517")
    testImplementation("org.robolectric:robolectric:4.16")
    testImplementation(platform("androidx.compose:compose-bom:2026.06.01"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
}