import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.gwchoi.cameramute"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.gwchoi.cameramute"
        minSdk = 30          // 무선 디버깅(페어링 코드)은 안드로이드 11부터
        targetSdk = 35
        versionCode = 7
        versionName = "2.1.3"
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    // 서명 키는 저장소에 올리지 않는다(keystore.properties, release.jks 는 .gitignore)
    val keystoreFile = rootProject.file("keystore.properties")
    if (keystoreFile.exists()) {
        val props = Properties().apply { keystoreFile.inputStream().use { load(it) } }
        signingConfigs.create("release") {
            storeFile = rootProject.file(props.getProperty("storeFile"))
            storePassword = props.getProperty("storePassword")
            keyAlias = props.getProperty("keyAlias")
            keyPassword = props.getProperty("keyPassword")
        }
    }

    buildTypes {
        release {
            signingConfigs.findByName("release")?.let { signingConfig = it }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    sourceSets["main"].assets.srcDir(layout.buildDirectory.dir("generated/toggleApk"))
}

// 딸깍이 엔진(:toggle)을 빌드해 assets/toggle.apk 로 넣는다. 무선 디버깅으로 대신 설치해 주기 위함.
val copyToggleApk by tasks.registering(Copy::class) {
    dependsOn(":toggle:assembleRelease")
    from(project(":toggle").layout.buildDirectory.file("outputs/apk/release/toggle-release.apk"))
    into(layout.buildDirectory.dir("generated/toggleApk"))
    rename { "toggle.apk" }
}
tasks.named("preBuild") { dependsOn(copyToggleApk) }

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    // TLS 1.3 + exportKeyingMaterial (무선 디버깅 페어링에 필요). Apache License 2.0
    implementation("org.conscrypt:conscrypt-android:2.5.3")
}
