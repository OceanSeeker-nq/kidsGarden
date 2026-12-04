pluginManagement {
    repositories {
        google()
        // Maven Central 在 CI 上偶发 429（限流），镜像在前、官方在后兜底
        maven("https://maven.aliyun.com/repository/google")
        maven("https://maven.aliyun.com/repository/public")
        maven("https://maven.aliyun.com/repository/gradle-plugin")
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
