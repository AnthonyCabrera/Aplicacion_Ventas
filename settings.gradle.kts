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

rootProject.name = "Aplicacion_Ventas"

include(":app")
// El código Android queda en app; su configuración Gradle se conserva junto a las librerías.
project(":app").buildFileName = "../librerias/gradle/app.gradle.kts"
