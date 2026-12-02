plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.xiaoya.growth.tv"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.xiaoya.growth.tv"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation(project(":feature-tv"))
    implementation(libs.androidx.tv.material)
    implementation(project(":data"))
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
    implementation(libs.androidx.compose.material3)
}