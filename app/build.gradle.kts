import java.util.Properties
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Зчитуємо дані підпису з keystore.properties (не комітьте цей файл!)
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

fun signingValue(propKey: String, envKey: String): String? =
    keystoreProps.getProperty(propKey) ?: System.getenv(envKey)

android {
    namespace = "com.rodnen.vydko"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.rodnen.vydko"
        minSdk = 26
        targetSdk = 35
        versionCode = 4
        versionName = "1.0.3"

        // Залишає тільки потрібні мови (менший APK)
        androidResources.localeFilters += listOf("en", "uk")
    }

    signingConfigs {
        // Release-ключ створюється лише якщо задано дані підпису
        val storePath = signingValue("storeFile", "KEYSTORE_FILE")
        if (storePath != null) {
            create("release") {
                storeFile = rootProject.file(storePath)
                storePassword = signingValue("storePassword", "KEYSTORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true        // R8: shrink + optimize + obfuscate
            isShrinkResources = true      // прибирає невикористані ресурси
            isDebuggable = false
            isJniDebuggable = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Тільки справжній release-ключ. Якщо keystore.properties немає,
            // APK буде НЕпідписаний (app-release-unsigned.apk), і його неможливо встановити.
            signingConfig = signingConfigs.findByName("release")
        }

        debug {
            isMinifyEnabled = false       // швидка збірка, без R8
            isShrinkResources = false
            isDebuggable = true           // доступні дебагер, breakpoints, Layout Inspector
            applicationIdSuffix = ".debug"   // можна ставити поруч із release
            versionNameSuffix = "-debug"
            signingConfig = signingConfigs.getByName("debug")
        }

        create("alpha") {
            initWith(getByName("release"))
            applicationIdSuffix = ".alpha"
            versionNameSuffix = "-alpha"
            matchingFallbacks += listOf("release")
        }

        create("beta") {
            initWith(getByName("release"))
            applicationIdSuffix = ".beta"
            versionNameSuffix = "-beta"
            matchingFallbacks += listOf("release")
        }

        create("pre") {
            initWith(getByName("release"))
            applicationIdSuffix = ".pre"
            versionNameSuffix = "-pre"
            matchingFallbacks += listOf("release")
        }
    }

    applicationVariants.all {
        val variant = this
        outputs.all {
            val output = this as com.android.build.gradle.internal.api.BaseVariantOutputImpl
            val currentDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            val typeSuffix = if (variant.buildType.name == "release") "-release" else ""
            output.outputFileName = "vydko-v${variant.versionName}$typeSuffix-$currentDate.apk"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf(
            "-Xno-param-assertions",
            "-Xno-call-assertions",
            "-Xno-receiver-assertions"
        )
    }

    buildFeatures {
        compose = true
        buildConfig = false
        aidl = false
        renderScript = false
        shaders = false
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/DEPENDENCIES",
                "/META-INF/LICENSE*",
                "/META-INF/NOTICE*",
                "/META-INF/*.kotlin_module",
                "/kotlin/**",
                "/*.properties",
                "DebugProbesKt.bin"
            )
        }
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    // Baseline Profiles: суттєво пришвидшує холодний старт (потрібен файл профілю)
    implementation(libs.androidx.profileinstaller)
}