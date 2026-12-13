plugins {
    alias(libs.plugins.android.library)
}

// SDK oficial OpenCV 4.14.0 recortado: solo Java de core, imgproc, imgcodecs, utils y el cargador
android {
    namespace = "org.opencv"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        minSdk = 26
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // Los .so ya vienen preparados por OpenCV
    packaging { jniLibs { keepDebugSymbols += "**/*.so" } }
}

// MatAt.kt de OpenCV usa tipos sin signo experimentales
kotlin { compilerOptions { optIn.add("kotlin.ExperimentalUnsignedTypes") } }
