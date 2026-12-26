plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.footyos.core.player3d"
    compileSdk = 36
    defaultConfig { minSdk = 26 }
    buildFeatures { compose = true }
}

dependencies {
    api(project(":logic"))
    implementation(project(":core:ui"))
    implementation("io.github.sceneview:sceneview:2.3.0")
}
