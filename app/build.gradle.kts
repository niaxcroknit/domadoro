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
        versionCode = 6
        versionName = "1.4"
    }

    buildTypes {
        release {
            // 코드 줄이기·난독화(R8). Play Console의 "DEX 코드 최적화" 기준(2027년 2월)을 맞춰요.
            isMinifyEnabled = true
            isShrinkResources = true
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

    buildFeatures {
        compose = true
        // ▶ 실행이면 테스트 광고, 출시용이면 진짜 광고를 고르기 위해 필요
        buildConfig = true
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

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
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

    // 하단 배너 광고(AdMob)
    implementation("com.google.android.gms:play-services-ads:25.5.0")
    // 광고 SDK가 끌고 오는 옛 fragment 때문에 생기는 출시 검사 오류 방지 (알림 권한 요청에 1.3.0+ 필요)
    implementation("androidx.fragment:fragment:1.8.5")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
