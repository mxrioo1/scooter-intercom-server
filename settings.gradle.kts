pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PRESERVE_MAVEN_CENTRAL) // Cambiado para evitar conflictos de repositorios
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "ScooterIntercom"
include(":app")
