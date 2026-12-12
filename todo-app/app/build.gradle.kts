plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

/*
 * Khoa ky APK (chu ky so cua app).
 * Android chi cho cai ban moi de len ban cu khi hai ban co cung chu ky.
 * - Neu co khoa rieng (bien moi truong TASKFLOW_KEYSTORE = duong dan file, kem
 *   TASKFLOW_KEYSTORE_PASSWORD, TASKFLOW_KEY_ALIAS, TASKFLOW_KEY_PASSWORD; tren GitHub Actions
 *   lay tu GitHub Secrets) thi ky bang khoa do -> cac ban sau cai de len nhau duoc.
 * - Neu khong co, ky bang khoa debug cua may dang build (tren GitHub moi lan build la mot khoa moi).
 * Khoa rieng KHONG duoc dua vao kho ma (kho ma nay cong khai).
 */
val privateKeystore: String? = System.getenv("TASKFLOW_KEYSTORE")
    ?.takeIf { it.isNotBlank() && file(it).exists() }

android {
    namespace = "com.dgnl.taskflow"
    compileSdk = 35

    defaultConfig {
        // Ten goi moi (ban 1.0 la com.dgnl.taskflow, ky bang khoa tam da mat): ban nay
        // cai song song voi ban cu, khong dong cham du lieu cu.
        applicationId = "com.dgnl.taskflow.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "1.1.0"
        vectorDrawables { useSupportLibrary = true }
    }

    signingConfigs {
        if (privateKeystore != null) {
            create("private") {
                storeFile = file(privateKeystore)
                storePassword = System.getenv("TASKFLOW_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("TASKFLOW_KEY_ALIAS")
                keyPassword = System.getenv("TASKFLOW_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.findByName("private") ?: signingConfigs.getByName("debug")
        }
        // Giong het ban release (cung thu gon ma bang R8) va them man hinh tu kiem tra
        // (src/selftest) de GitHub Actions chay thu tren may ao. Khong phat hanh ban nay.
        create("selftest") {
            initWith(getByName("release"))
            applicationIdSuffix = ".selftest"
            versionNameSuffix = "-selftest"
            matchingFallbacks += listOf("release")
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
        unitTests.isReturnDefaultValues = true
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/DEPENDENCIES",
                "/META-INF/INDEX.LIST",
                "/META-INF/LICENSE*",
                "/META-INF/NOTICE*",
                "/META-INF/versions/**",
                "/META-INF/native-image/**",
                "DebugProbesKt.bin",
                "kotlin-tooling-metadata.json"
            )
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.android)

    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)

    // Thu vien chinh thuc cua Anthropic de goi Claude.
    implementation(libs.anthropic.java)
    // Cung phien ban voi Kotlin cua app (thu vien tren keo ban cu hon).
    implementation(libs.kotlin.reflect)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    // Ban org.json day du cho kiem thu tren may tinh (ban trong android.jar chi la vo rong).
    testImplementation(libs.json)
}
