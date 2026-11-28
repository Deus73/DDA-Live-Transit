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
        maven { url = uri("https://jitpack.io") }
    }
}

rootProject.name = "DDA-Live-Transit"
include(":app")
include(":core:common")
include(":core:network")
include(":core:database")
include(":core:transit")
include(":core:maps")
include(":core:security")
include(":feature:livemap")
include(":feature:routes")
include(":feature:stops")
include(":feature:vehicles")
include(":feature:favorites")
include(":feature:alerts")
include(":feature:history")
include(":feature:settings")
