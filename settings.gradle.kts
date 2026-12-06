pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "kapsula"

include(":app")

include(":core:model")
include(":core:data")
include(":core:ui")
include(":core:common")
include(":core:render")
include(":core:platform")
include(":core:testing")

include(":service:accessibility")
include(":service:listener")
include(":service:overlay")
include(":service:media")
include(":service:sources")
include(":service:actions")
include(":service:reliability")
include(":service:widget")

include(":feature:home")
include(":feature:island")
include(":feature:behavior")
include(":feature:settings")
include(":feature:rules")
include(":feature:backup")
include(":feature:onboarding")
include(":feature:about")
include(":feature:support")
