plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

/*
 * Khóa ký APK (chữ ký số của app). Android chỉ cho bản mới cài đè lên bản cũ khi hai bản cùng một chữ ký.
 * - Có khóa riêng (biến môi trường HETHONG_KEYSTORE = đường dẫn file khóa, kèm HETHONG_KEYSTORE_PASSWORD,
 *   HETHONG_KEY_ALIAS, HETHONG_KEY_PASSWORD) thì ký bằng khóa đó.
 * - Không có thì ký bằng khóa tạm của máy đang đóng gói: cài được, nhưng bản sau có thể không cài đè được.
 * Khóa riêng không bao giờ được đưa vào kho mã.
 */
val privateKey: String? = System.getenv("HETHONG_KEYSTORE")?.takeIf { it.isNotBlank() && file(it).exists() }

android {
    namespace = "vn.hethong.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "vn.hethong.kimloai"
        minSdk = 26
        targetSdk = 35
        versionCode = 450
        versionName = "4.5.0"
        // App chỉ có tiếng Việt, bỏ bản dịch của thư viện cho nhẹ.
        resourceConfigurations += "vi"
        // Phần đo dáng người có mã riêng cho từng loại chip. Điện thoại thật chỉ dùng 2 loại đầu; máy ảo thì thêm -PmayAo.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") + if (project.hasProperty("mayAo")) listOf("x86_64") else emptyList() }
    }

    signingConfigs {
        if (privateKey != null) create("rieng") {
            storeFile = file(privateKey)
            storePassword = System.getenv("HETHONG_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("HETHONG_KEY_ALIAS")
            keyPassword = System.getenv("HETHONG_KEY_PASSWORD")
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("rieng") ?: signingConfigs.getByName("debug")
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
            isReturnDefaultValues = true
            isIncludeAndroidResources = true
        }
    }
    // Mô hình đo dáng người được đọc thẳng từ trong APK nên không nén.
    androidResources { noCompress += "task" }
    packaging {
        // Nén mã máy cho file APK nhẹ, lúc cài Android tự bung ra.
        jniLibs.useLegacyPackaging = true
        // Giữ các file /kotlin/** vì thư viện Claude đọc chúng lúc chạy.
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/DEPENDENCIES", "/META-INF/INDEX.LIST", "/META-INF/LICENSE*", "/META-INF/NOTICE*", "/META-INF/licenses/**", "/META-INF/maven/**", "/META-INF/native-image/**", "/META-INF/versions/**", "DebugProbesKt.bin", "kotlin-tooling-metadata.json")
    }
}

dependencies {
    implementation(project(":core"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.animation)
    // Thư viện chính thức để hỏi Claude.
    implementation(libs.anthropic)
    // Camera và phần đo dáng người. Bỏ hẳn gói tự gửi số liệu sử dụng về Google, xem com/google/android/datatransport.
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.mediapipe.vision) { exclude(group = "com.google.android.datatransport") }
    implementation(libs.guava)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
