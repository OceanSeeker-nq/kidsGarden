plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.xiaoya.growth.tablet"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.xiaoya.growth.tablet"
        minSdk = 24
        targetSdk = 35
        // CI 通过 -PappVersionCode/-PappVersionName 注入递增版本；本地构建用默认值。
        versionCode = providers.gradleProperty("appVersionCode").orNull?.toIntOrNull() ?: 1
        versionName = providers.gradleProperty("appVersionName").orNull ?: "1.0.0"
    }
    buildFeatures { compose = true }
    sourceSets {
        getByName("main") {
            assets.srcDirs("src/main/assets", rootProject.projectDir.parentFile.resolve("content/english-basic/1.2.0"))
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation(project(":feature-tablet"))
    implementation(project(":feature:parent"))
    implementation(libs.androidx.compose.material3)
    implementation(project(":data"))
    implementation(project(":core:database"))
    implementation(libs.androidx.room.runtime)
    implementation(project(":engine:activity"))
    implementation(project(":engine:progress"))
    implementation(project(":engine:schedule"))
    implementation(project(":engine:packaging"))
    implementation(project(":engine:report"))
    implementation(project(":backup"))
    implementation(project(":activity-components"))
    implementation(project(":core:common"))
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)}