plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "dev.falsis.vessel.core"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    buildFeatures {
        compose = true
    }

    sourceSets {
        getByName("main") {
            assets.srcDirs("src/main/assets", "../../../locales")
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.05.00")
    api(composeBom)

    api("androidx.core:core-ktx:1.16.0")
    api("androidx.activity:activity-compose:1.10.1")
    api("androidx.lifecycle:lifecycle-runtime-ktx:2.9.0")
    api("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    api("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")

    api("androidx.compose.ui:ui")
    api("androidx.compose.ui:ui-graphics")
    api("androidx.compose.ui:ui-tooling-preview")
    api("androidx.compose.material3:material3")
    api("androidx.compose.material:material-icons-extended")

    // UniFFI JNA bridge + Android TLS platform verifier for Rust rustls
    api("net.java.dev.jna:jna:5.17.0@aar")
    api("org.rustls:rustls-platform-verifier:0.2.0")

    // Serialization + Coroutines + Image loading
    api("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
    api("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    api("io.coil-kt.coil3:coil-compose:3.1.0")
    api("io.coil-kt.coil3:coil-network-okhttp:3.1.0")

    // Media3 ExoPlayer + FFmpeg Audio Extension (AC3 / EAC3 / DDP / DTS / TrueHD)
    val media3Version = "1.6.1"
    api("androidx.media3:media3-exoplayer:$media3Version")
    api("androidx.media3:media3-exoplayer-hls:$media3Version")
    api("androidx.media3:media3-exoplayer-dash:$media3Version")
    api("androidx.media3:media3-ui:$media3Version")
    api("androidx.media3:media3-session:$media3Version")
    api("org.jellyfin.media3:media3-ffmpeg-decoder:1.6.1+1")

    // libmpv + libass Android player backend (VOD / MKV / styled ASS subtitles)
    api("io.github.abdallahmehiz:mpv-android-lib:0.1.12")
}
