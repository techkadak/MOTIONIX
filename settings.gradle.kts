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

rootProject.name = "MOTIONIX"

include(":app")
include(":core:common")
include(":core:projectmodel")
include(":core:database")
include(":core:storage")
include(":core:designsystem")
include(":core:auth")
include(":core:updater")
include(":engine:timeline")
include(":engine:media")
include(":engine:rendering")
include(":engine:audio")
include(":engine:ai")
