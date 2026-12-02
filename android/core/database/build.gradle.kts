plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.xiaoya.growth.core.database"
    compileSdk = 35
    defaultConfig { minSdk = 23 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    testOptions { unitTests { isIncludeAndroidResources = true } }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// 唯一建库来源：仓库根 database/*.sql → assets/schema（构建时复制，产物不入库）
val copySchemaAssets by tasks.registering(Copy::class) {
    from(rootProject.layout.projectDirectory.dir("../database"))
    include("*.sql")
    into(layout.projectDirectory.dir("src/main/assets/schema"))
}
tasks.named("preBuild") { dependsOn(copySchemaAssets) }

dependencies {
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}