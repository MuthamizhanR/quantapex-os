plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.chaquopy)
}

android {
    namespace = "com.quantapex.os"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.quantapex.os"
        minSdk = 28
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0-apex"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Target Samsung Galaxy Tab S7 FE (ARM64) directly to minimize APK size and RAM footprint
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    signingConfigs {
        create("release") {
            storeFile = file("quantapex-signing.p12")
            storeType = "PKCS12"
            storePassword = System.getenv("QUANTAPEX_KEYSTORE_PASS") ?: "quantapex2026"
            keyAlias = System.getenv("QUANTAPEX_KEY_ALIAS") ?: "quantapex_release"
            keyPassword = System.getenv("QUANTAPEX_KEY_PASS") ?: "quantapex2026"
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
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
            signingConfig = signingConfigs.getByName("release")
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

    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi",
            "-opt-in=androidx.compose.foundation.layout.ExperimentalLayoutApi",
            "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi",
            "-opt-in=kotlinx.serialization.ExperimentalSerializationApi"
        )
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

chaquopy {
    defaultConfig {
        version = "3.12"
        buildPython("python3")
        pip {
            install("numpy")
        }
    }
}

tasks.matching { it.name.startsWith("generate") && it.name.endsWith("PythonRequirements") }.configureEach {
    doFirst {
        fileTree(layout.buildDirectory.dir("python/env")) {
            include("**/site-packages/distutils-precedence.pth")
        }.files.forEach { pthFile ->
            pthFile.writeText(
                "import os; h = __import__('_distutils_hack'); setattr(h.DistutilsMetaFinder, 'spec_for_pip', lambda self: None); h.add_shim(); d = __import__('pip._vendor.distro', fromlist=['linux_distribution']); setattr(d, 'linux_distribution', lambda *a, **k: ('Linux', '', ''))\n"
            )
        }
    }
}

ksp {
    arg("room.generateKotlin", "true")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.window.size)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.webkit)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.okhttp)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.android.youtube.player)
    implementation(libs.lucide.icons)

    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
}
