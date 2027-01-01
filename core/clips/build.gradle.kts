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

// Some clips are for personal use and stay out of git. Without them the moves on the pitch have none.
androidComponents.onVariants { variant ->
    val private = file("private/res/raw").isDirectory
    variant.sources.kotlin?.addStaticSourceDirectory(if (private) "src/privateClips/kotlin" else "src/publicClips/kotlin")
    if (private) variant.sources.res?.addStaticSourceDirectory("private/res")
}

dependencies {
    api(project(":logic"))
    implementation(project(":core:ui"))
    implementation("androidx.media3:media3-exoplayer:1.11.2")
    testImplementation("junit:junit:4.13.2")
}
