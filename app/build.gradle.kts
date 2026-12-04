plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.tomatotimer.app"
    // Google Play: 2026-08-31부터 새 앱과 업데이트는 Android 16(API 36) 이상을 대상으로 해야 해요.
    compileSdk = 36

    defaultConfig {
        // 스토어 등록 ID. 한 번 올리면 바꿀 수 없어요. (코드 패키지 이름인 namespace는 그대로 둬도 돼요)
        applicationId = "com.tomatotimer.app"
        minSdk = 26 // PIP(작은 창)는 Android 8.0부터 지원
        targetSdk = 36
        versionCode = 5
        versionName = "1.2"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests {
            // 화면 그림 테스트(ScreenshotTest)가 앱 리소스를 쓰도록
            isIncludeAndroidResources = true
            all {
                it.systemProperty("roborazzi.test.record", "true")
            }
        }
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    // 화면 그림 테스트: 실제 폰 없이 화면을 PNG로 그려서 확인해요 (app/build/screens)
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.32.2")
    testImplementation("androidx.test:core:1.6.1")
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
