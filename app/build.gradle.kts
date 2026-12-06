plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// 更新检查以编译时的 git commit 为基准：GitHub 主分支出现新提交即认为有更新
val gitCommit = runCatching {
    providers.exec {
        commandLine("git", "rev-parse", "HEAD")
    }.standardOutput.asText.get().trim()
}.getOrDefault("unknown")

android {
    namespace = "com.bluetooth.carremote"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.bluetooth.carremote"
        minSdk = 26
        targetSdk = 36
        versionCode = 10
        versionName = "2.3.1"
        buildConfigField("String", "GIT_COMMIT", "\"$gitCommit\"")
    }

    signingConfigs {
        // 固定发布签名：随仓库提交，保证本地 / CI / 不同机器构建出的 APK 签名一致，
        // 避免“签名冲突”导致无法覆盖安装或升级。正式分发如需更高安全性，可改为 CI 密钥。
        create("release") {
            storeFile = rootProject.file("keystore/bluetooth-remote-assistant.jks")
            storePassword = "bluetoothremote"
            keyAlias = "bluetoothremote"
            keyPassword = "bluetoothremote"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        // debug 与 release 共用同一签名，确保 adb 安装的调试包与 GitHub 发布包可互相升级
        debug {
            signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    // Gradle toolchain: 自动下载 JDK 21（AGP 8.7.x 需要 JDK 17+）
    kotlin {
        jvmToolchain(21)
    }
    java {
        toolchain {
            languageVersion.set(JavaLanguageVersion.of(21))
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.4")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
    // 单元测试依赖
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
}
