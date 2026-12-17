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
rootProject.name = "TheFridgeDoor"
include(":app")

// Kit graphisme commun (sous-module Git, voir kit-graphisme-app/BRANCHER-LE-KIT.md) :
// couleurs, police Outfit et textes communs. The Fridge Door ne prend que kit-base.
include(":kit-base")
project(":kit-base").projectDir = file("kit-graphisme-app/kit-base")
