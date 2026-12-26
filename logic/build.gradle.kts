import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Plain Kotlin rules. No Android dependency belongs here.
plugins {
    id("org.jetbrains.kotlin.jvm")
}

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

kotlin {
    compilerOptions { jvmTarget = JvmTarget.JVM_11 }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
