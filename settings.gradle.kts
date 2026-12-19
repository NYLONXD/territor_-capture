pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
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

rootProject.name = "TerritoryConqueror"

// :core   - pure Kotlin game engine + network protocol, shared by the app and the server
// :server - online room server (Ktor), runs the authoritative simulation
// :app    - the Android game
include(":core")
include(":server")

// `-PserverOnly=true` builds the server without the Android module, so no Android SDK is needed
// (used by server/Dockerfile).
if (providers.gradleProperty("serverOnly").orNull != "true") {
    include(":app")
}
