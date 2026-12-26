pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "FootyOS"
include(":app", ":logic", ":core:data", ":core:ui", ":core:player3d")
include(":feature:training")
include(":feature:nutrition")
include(":feature:football")
include(":feature:progress")
include(":feature:schedule")
