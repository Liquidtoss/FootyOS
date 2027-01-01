plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.footyos"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.footyos"
        minSdk = 26
        targetSdk = 36
        // tools/demo.sh gives each demo a higher number, so that it updates the one before it.
        val demo = providers.gradleProperty("demoVersion").orNull
        versionCode = demo?.toInt() ?: 1
        versionName = if (demo == null) "0.1.0" else "0.1.0-demo.$demo"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    sourceSets.getByName("androidTest").assets.srcDir("../core/data/schemas")

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.04.01")
    androidTestImplementation(composeBom)

    implementation(project(":core:data"))
    implementation(project(":core:clips"))
    implementation(project(":core:ui"))
    implementation(project(":feature:schedule"))
    implementation(project(":feature:progress"))
    implementation(project(":feature:football"))
    implementation(project(":feature:nutrition"))
    implementation(project(":feature:training"))

    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.10.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.10.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    // Contrast and tap-size checks on the drawn screens, for LooksTest.
    androidTestImplementation("androidx.compose.ui:ui-test-junit4-accessibility")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
