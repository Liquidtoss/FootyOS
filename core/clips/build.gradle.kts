plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.footyos.core.clips"
    compileSdk = 36
    defaultConfig { minSdk = 26 }
    buildFeatures { compose = true }
}

dependencies {
    api(project(":logic"))
    implementation(project(":core:ui"))
    implementation("androidx.media3:media3-exoplayer:1.11.2")
    testImplementation("junit:junit:4.13.2")
}
