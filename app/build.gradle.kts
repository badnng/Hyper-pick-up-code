import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.androidx.baselineprofile)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    id("com.google.devtools.ksp")
}

// 将当前提交写入安装包，Provider 会在提交变化后使配置缓存失效。
val buildGitHash = runCatching {
    providers.exec {
        workingDir(rootProject.projectDir)
        commandLine("git", "rev-parse", "--verify", "HEAD")
        isIgnoreExitValue = true
    }.standardOutput.asText.get().trim()
}.getOrDefault("").ifBlank {
    providers.environmentVariable("GITHUB_SHA").orNull.orEmpty()
}.let { hash ->
    if (hash.matches(Regex("[0-9a-fA-F]{40}|[0-9a-fA-F]{64}"))) hash.take(7).lowercase() else "unknown"
}

val generatedPrivacyAssetsDir = layout.buildDirectory.dir("generated/privacy-assets")
val generatePrivacyAssets by tasks.registering(Copy::class) {
    from(rootProject.file("PRIVACY.md"))
    into(generatedPrivacyAssetsDir)
}

android {
    namespace = "com.Badnng.moe"
    compileSdk = 37
    // Miuix 0.9.5-rc06 要求 minCompileSdk=37.2，Google SDK 仓库对应 android-37.2。
    compileSdkMinor = 2

    lint {
        checkReleaseBuilds = false
    }

    defaultConfig {
        applicationId = "com.Badnng.moe"
        minSdk = 35
        targetSdk = 37
        versionCode = 20261024_01
        versionName = "26.10.24.C01"
        buildConfigField("String", "GIT_HASH", "\"$buildGitHash\"")
        buildConfigField("boolean", "ENABLE_LOGCAT_CAPTURE", "true")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk {
            // 项目只发布 arm64；避免 OpenCV/ONNX/ML Kit 的其它 ABI 进入 APK。
            abiFilters.add("arm64-v8a")
        }
        externalNativeBuild {
            cmake {
                arguments("-DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON")
            }
        }
    }

    signingConfigs {
        val localProperties = Properties().apply {
            val localFile = rootProject.file("local.properties")
            if (localFile.exists()) {
                load(localFile.inputStream())
            }
        }

        val keyStorePath = System.getenv("KEY_STORE_PATH")?.let {
            rootProject.file(it)    // ← 相对根目录
        } ?: localProperties.getProperty("key.store.path")?.let {
            file(it)
        }

        val keyStorePassword = System.getenv("STORE_PASSWORD")
            ?: localProperties.getProperty("key.store.password")
        val keyAlias = System.getenv("KEY_ALIAS")
            ?: localProperties.getProperty("key.alias")
        val keyPassword = System.getenv("KEY_PASSWORD")
            ?: localProperties.getProperty("key.alias.password")

        if (keyStorePath != null) {
            create("release") {
                storeFile = keyStorePath
                storePassword = keyStorePassword ?: ""
                this.keyAlias = keyAlias ?: ""
                this.keyPassword = keyPassword ?: ""
            }

            getByName("debug") {
                storeFile = keyStorePath
                storePassword = keyStorePassword ?: ""
                this.keyAlias = keyAlias ?: ""
                this.keyPassword = keyPassword ?: ""
            }
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            // PR / fork 没有发布密钥时仍可配置项目；正式分发由 CI 校验签名。
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro")
        }
        getByName("debug") {
            isMinifyEnabled = false
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
        create("benchmark") {
            initWith(getByName("release"))
            matchingFallbacks += listOf("release")
            isDebuggable = false
            signingConfig = signingConfigs.getByName("debug")
            buildConfigField("boolean", "ENABLE_LOGCAT_CAPTURE", "false")
        }
    }

    compileOptions {
        // Miuix 0.9.5-rc06 的 miuix-nav 使用 JVM 21 编译，Android 编译链需保持一致。
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    sourceSets.getByName("main").assets.directories.add(
        generatedPrivacyAssetsDir.get().asFile.absolutePath
    )

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
        jniLibs {
            // 保持 .so 非压缩，交给 zip 对齐；与 16KB ELF 页对齐配合使用。
            useLegacyPackaging = false
            // 再加一层打包侧保险，防止依赖 AAR 带入模拟器 ABI。
            excludes += setOf(
                "**/armeabi-v7a/**",
                "**/x86/**",
                "**/x86_64/**",
            )
        }
    }

    androidResources {
        noCompress += "onnx"
    }
}

tasks.named("preBuild").configure {
    dependsOn(generatePrivacyAssets)
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    baselineProfile(project(":baselineprofile"))
    implementation(libs.androidx.profileinstaller)
    implementation(files("libs/xms-wearable-lib_1.4_release.aar"))
    val shizuku_version = "13.1.5"
    // LocalBroadcastManager
    implementation("androidx.localbroadcastmanager:localbroadcastmanager:1.1.0")
    // OkHttp for update checking
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("dev.rikka.shizuku:provider:${shizuku_version}")
    implementation("dev.rikka.shizuku:api:${shizuku_version}")
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.material)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.navigation.compose)
    // Miuix 0.9.5-rc06 的导航事件 API 在源码中被直接引用；其发布元数据标为 runtime，
    // 因此需要显式加入编译 classpath。
    implementation(libs.androidx.navigationevent.compose)
    implementation(libs.androidx.window)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    // PaddleOCR v6 Tiny 本地精简推理后端（arm64-only，自定义构建）
    // 使用 QNN 变体(1.29.0)替代 slim(1.21.1),支持 CPU+NPU 双后端
    implementation(files("libs/onnxruntime-qnn.aar"))
    implementation(files("libs/opencv-slim.aar"))
    // Miuix Material (RuntimeShader / RenderEffect / EdgeStroke / DeviceTilt，替代已移除的 miuix-shader)
    implementation(libs.miuix.material)
    // Miuix Blur (毛玻璃模糊效果)
    implementation(libs.miuix.blur)
    // Miuix UI 组件库 (Card, Button, Switch, SmallTitle 等)
    implementation(libs.miuix.ui)
    // Miuix Preference 组件 (ArrowPreference, SwitchPreference 等)
    implementation(libs.miuix.preference)
    // Miuix Glass (OS4 玻璃材质组件库，供后续视觉迁移使用)
    implementation(libs.miuix.glass)
    // Miuix 0.9.5-rc06 自研导航运行时，替代已移除的 miuix-navigation3-ui。
    implementation(libs.miuix.nav)
    // Miuix 内置可变符号图标库 (MiuixIcons.Symbol.*)；0.9.5-rc03 起取代
    // 已移除的 miuix-icons / miuix-glass-icons，且只出现在 miuix-ui 的 runtime 变体中，
    // 必须显式加入编译 classpath。
    implementation(libs.miuix.icons.symbol)
    // 保留 ML Kit 条码扫描
    implementation(libs.mlkit.barcode.scanning)
    implementation(libs.zxing.core)
    implementation(libs.coil.compose)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)
    testImplementation(libs.junit)
    // 本地 JVM 单元测试需要真实的 org.json 实现；Android SDK 的 org.json
    // 仅提供未实现的桩方法，会让协议编码/解析测试全部报 "not mocked"。
    testImplementation("org.json:json:20250517")
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
