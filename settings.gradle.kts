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
rootProject.name = "InspectorWidget"
include(":app")

// Kit graphisme commun (sous-module Git, voir kit-graphisme-app/BRANCHER-LE-KIT.md) :
// couleurs, police Outfit et textes communs. Inspector Widget ne prend que kit-base.
include(":kit-base")
project(":kit-base").projectDir = file("kit-graphisme-app/kit-base")
