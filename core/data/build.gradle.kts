plugins {
    id("com.android.library")
    id("com.google.devtools.ksp")
}

android {
    namespace = "app.footyos.core.data"
    compileSdk = 36
    defaultConfig { minSdk = 26 }
}

dependencies {
    api(project(":logic"))
    api("androidx.room:room-runtime:2.8.4")
    implementation("androidx.room:room-ktx:2.8.4")
    ksp("androidx.room:room-compiler:2.8.4")
    implementation("androidx.datastore:datastore-preferences:1.2.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.generateKotlin", "true")
}
