plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
}
// Robolectric 跑 Compose UI 测试时要按需下载 android-all-instrumented 大 jar。
// Maven Central 在 CI 上会偶发 429，这里统一走镜像，失败也不影响业务代码。
subprojects {
    tasks.withType<Test>().configureEach {
        maxHeapSize = "2g"
        systemProperty("robolectric.dependency.repo.url", "https://maven.aliyun.com/repository/public")
        systemProperty("robolectric.dependency.repo.id", "aliyun")
    }
}