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
        // CI 通过 -PappVersionCode/-PappVersionName 注入递增版本；本地构建用默认值。
        versionCode = providers.gradleProperty("appVersionCode").orNull?.toIntOrNull() ?: 1
        versionName = providers.gradleProperty("appVersionName").orNull ?: "1.0.0"
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            // CI 无自有 keystore：release 复用 debug 签名，保证可安装覆盖升级
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
    buildFeatures { compose = true }
    sourceSets {
        getByName("main") {
            assets.srcDirs("src/main/assets", rootProject.projectDir.parentFile.resolve("content/builtin"))
        }
    }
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
    implementation(project(":core:database"))
    implementation(libs.androidx.room.runtime)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(project(":engine:activity"))
    implementation(project(":engine:progress"))
    implementation(project(":engine:schedule"))
    implementation(project(":engine:packaging"))
    implementation(project(":engine:report"))
    implementation(project(":backup"))
    implementation(project(":activity-components"))
    implementation(project(":media"))
    implementation(project(":core:common"))
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
}