plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.footyos.feature.football"
    compileSdk = 36
    defaultConfig { minSdk = 26 }
    buildFeatures { compose = true }
}

dependencies {
    implementation(project(":logic"))
    implementation(project(":core:clips"))
    implementation(project(":core:data"))
    implementation(project(":core:ui"))
}
