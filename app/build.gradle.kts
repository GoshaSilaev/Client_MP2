import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

fun String.toBuildConfigString(): String {
    return "\"" + replace("\\", "\\\\").replace("\"", "\\\"") + "\""
}

fun adbExecutablePath(): String {
    val executableName = if (System.getProperty("os.name").contains("Windows", ignoreCase = true)) {
        "adb.exe"
    } else {
        "adb"
    }
    val sdkDir = providers.environmentVariable("ANDROID_HOME").orNull
        ?: providers.environmentVariable("ANDROID_SDK_ROOT").orNull
        ?: providers.environmentVariable("LOCALAPPDATA").orNull?.let { "$it\\Android\\Sdk" }

    return sdkDir
        ?.let { file("$it/platform-tools/$executableName").absolutePath }
        ?: executableName
}

val releaseBackendBaseUrl: String =
    providers.gradleProperty("BACKEND_BASE_URL").orNull
        ?: "https://backend.example.invalid/"

val debugBackendBaseUrl: String =
    providers.gradleProperty("DEBUG_BACKEND_BASE_URL").orNull
        ?: providers.gradleProperty("BACKEND_BASE_URL").orNull
        ?: "http://10.0.2.2:8080/"

val debugBackendFallbackBaseUrls: String =
    providers.gradleProperty("DEBUG_BACKEND_FALLBACK_BASE_URLS").orNull
        ?: listOf(
            debugBackendBaseUrl,
            "http://10.0.2.2:8080/",
            "http://127.0.0.1:8080/",
        ).distinct().joinToString(",")

android {
    namespace = "com.example.myapplication"
    compileSdk {
        version = release(37)
    }
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "com.example.myapplication"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            buildConfigField(
                "String",
                "BACKEND_BASE_URL",
                debugBackendBaseUrl.toBuildConfigString()
            )
            buildConfigField(
                "String",
                "BACKEND_FALLBACK_BASE_URLS",
                debugBackendFallbackBaseUrls.toBuildConfigString()
            )
        }
        release {
            buildConfigField(
                "String",
                "BACKEND_BASE_URL",
                releaseBackendBaseUrl.toBuildConfigString()
            )
            buildConfigField(
                "String",
                "BACKEND_FALLBACK_BASE_URLS",
                "".toBuildConfigString()
            )
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        jniLibs {
            keepDebugSymbols += setOf(
                "**/libandroidx.graphics.path.so",
                "**/libdatastore_shared_counter.so",
            )
        }
    }
}

kotlin {
    jvmToolchain(25)
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
    }
}

val configureDebugBackendReverse by tasks.registering(Exec::class) {
    group = "android"
    description = "Forward emulator localhost:8080 to the host backend before installing debug builds."
    commandLine(adbExecutablePath(), "reverse", "tcp:8080", "tcp:8080")
    isIgnoreExitValue = true
}

tasks.configureEach {
    if (name == "installDebug") {
        dependsOn(configureDebugBackendReverse)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.org.json)
    implementation(libs.osmdroid)
    implementation(libs.androidx.security.crypto.ktx)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
    testImplementation(libs.junit)
    testImplementation(libs.org.json)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
