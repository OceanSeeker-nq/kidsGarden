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
        maven("https://maven.aliyun.com/repository/google")
        maven("https://maven.aliyun.com/repository/public")
        mavenCentral()
    }
}
rootProject.name = "xiaoya-growth"

include(":app-tablet", ":app-tv")
include(":core:common", ":core:database", ":core:file", ":core:json")
include(":domain", ":data")
include(":engine:activity", ":engine:progress", ":engine:schedule", ":engine:packaging", ":engine:report")
include(":feature:today", ":feature:learning", ":feature:childselect", ":feature:parent")
include(":feature-tablet", ":feature-tv", ":activity-components", ":media", ":backup", ":brand-ui")
