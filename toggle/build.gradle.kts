import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

/*
 * 딸깍이 엔진(화면 없음). 화면과 버튼은 :app 에 있다.
 * targetSdk 를 22(안드로이드 5.1)로 두면 안드로이드가 하위 호환을 위해
 * 숨은 시스템 설정(셔터음 강제 키)을 앱이 직접 바꾸도록 허용한다.
 * 대신 안드로이드 14부터는 일반 설치가 막혀 'pm install --bypass-low-target-sdk-block' 으로만 설치된다.
 * 메인 앱이 무선 디버깅으로 이 APK 를 대신 설치해 준다.
 */
android {
    namespace = "com.gwchoi.cameramute.toggle"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.gwchoi.cameramute.toggle"
        minSdk = 21
        @Suppress("ExpiredTargetSdkVersion")
        targetSdk = 22
        versionCode = 5
        versionName = "2.1.1"
    }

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
    lint {
        // targetSdk 22 는 의도한 것
        disable += setOf("ExpiredTargetSdkVersion", "OldTargetApi")
        checkReleaseBuilds = false
    }
}
