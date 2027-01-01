plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.footyos.core.ui"
    compileSdk = 36
    defaultConfig { minSdk = 26 }
    buildFeatures { compose = true }
}

dependencies {
    // AmountBar takes an Amount, so whoever uses the controls needs the rules too.
    api(project(":logic"))
    api(platform("androidx.compose:compose-bom:2026.04.01"))
    api("androidx.compose.material3:material3")
    api("androidx.compose.material:material-icons-extended")
    api("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    api("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    api("androidx.lifecycle:lifecycle-viewmodel-ktx:2.10.0")
    testImplementation("junit:junit:4.13.2")
}

// DesignRulesTest reads the main sources of every module and the app's window themes,
// so a change to any of them has to run it again.
val designRuleSources = rootProject.subprojects.map { module ->
    fileTree(module.projectDir.resolve("src/main")) { include("**/*.kt", "res/values*/themes.xml") }
}
tasks.withType<Test>().configureEach {
    inputs.files(designRuleSources).withPropertyName("designRuleSources").withPathSensitivity(PathSensitivity.RELATIVE)
}
