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
    signingConfigs {
        // 自有 release 签名：环境变量未提供时留空，release 回退 debug 签名（保证 CI/本地都能出包）。
        // 变量：XIAOYA_KEYSTORE_FILE / XIAOYA_KEYSTORE_PASSWORD / XIAOYA_KEY_ALIAS / XIAOYA_KEY_PASSWORD
        create("xiaoya") {
            val ks = System.getenv("XIAOYA_KEYSTORE_FILE")
            if (!ks.isNullOrBlank()) {
                storeFile = rootProject.file(ks).let { if (it.exists()) it else file(ks) }
                storePassword = System.getenv("XIAOYA_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("XIAOYA_KEY_ALIAS") ?: "xiaoya"
                keyPassword = System.getenv("XIAOYA_KEY_PASSWORD")
                    ?: System.getenv("XIAOYA_KEYSTORE_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            // 有自有 keystore 用自有签名，否则回退 debug（沿用统一签名，可直接覆盖升级）
            val hasOwnKey = !System.getenv("XIAOYA_KEYSTORE_FILE").isNullOrBlank()
            signingConfig = signingConfigs.getByName(if (hasOwnKey) "xiaoya" else "debug")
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
    implementation(project(":media"))
    implementation(project(":core:common"))
    implementation(project(":brand-ui"))
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)}