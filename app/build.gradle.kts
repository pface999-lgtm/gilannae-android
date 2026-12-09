import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

/**
 * 공공데이터포털 인증키는 local.properties(깃에 올리지 않음)에만 두고, 컴파일할 때 APK 안에 넣습니다.
 * 키가 없으면 빈 문자열이 들어가고, 앱은 "인증키가 없어요" 안내만 보여 줍니다.
 */
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}
val tagoApiKey: String =
    (localProperties.getProperty("TAGO_API_KEY") ?: System.getenv("TAGO_API_KEY") ?: "").trim()

android {
    namespace = "com.gilannae.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.gilannae.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 13
        versionName = "0.8.1"

        buildConfigField("String", "TAGO_API_KEY", "\"$tagoApiKey\"")
        buildConfigField("String", "TAGO_CITY_CODE", "\"31050\"")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.02.00"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.8.9")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // 처방전·약 봉투 사진 글자 인식 (Google ML Kit 한국어, 기기 안에서만 동작하는 무료 온디바이스)
    implementation("com.google.mlkit:text-recognition-korean:16.0.1")

    // 순수 Kotlin 로직(약 이름 발음 보정 등) JVM 단위 테스트
    testImplementation("junit:junit:4.13.2")
    // 단위 테스트에서도 진짜 org.json 으로 식약처 응답을 파싱하도록 (Android 스텁 대신)
    testImplementation("org.json:json:20240303")
}
