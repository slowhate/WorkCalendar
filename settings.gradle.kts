pluginManagement {
    // Подключаем общий convention-плагин
    includeBuild("gradle-base/build-logic")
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

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
    // Единый каталог версий — общий для всех проектов
    versionCatalogs {
        create("libs") {
            from(files("gradle-base/shared/libs.versions.toml"))
        }
    }
}

rootProject.name = "WorkCalendar"
include(":app")
include(":core")
project(":core").projectDir = file("gradle-base/core")
include(":sync")
project(":sync").projectDir = file("gradle-base/sync")
include(":icons")
project(":icons").projectDir = file("gradle-base/icons")

 