plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.wisenhance.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.wisenhance.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 2
        versionName = "1.0.1"
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    signingConfigs {
        create("release") {
            storeFile = rootProject.file("keystore/wisenhance.jks")
            storePassword = "wisenhance"
            keyAlias = "wisenhance"
            keyPassword = "wisenhance"
        }
    }

    buildTypes {
        release {
            // R8 stays off: the native bridge binds by class + method name, and the
            // models/libs dominate the APK anyway.
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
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

    packaging {
        resources {
            excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/DEPENDENCIES", "/META-INF/INDEX.LIST")
        }
    }

    androidResources {
        noCompress += listOf("bin")
    }

    lint {
        // Release assembly must not fail on informational lint output.
        checkReleaseBuilds = false
        abortOnError = false
    }
}

// The five .bin weights are fetched, not committed (see scripts/fetch-models.sh).
// Fail loudly here instead of shipping an APK whose engine has nothing to load.
tasks.named("preBuild") {
    doFirst {
        val dir = file("src/main/assets/models")
        val bins = dir.listFiles { f -> f.extension == "bin" }?.size ?: 0
        val params = dir.listFiles { f -> f.extension == "param" }?.size ?: 0
        if (bins < 5 || params < 5) {
            throw GradleException(
                "Models missing: ${bins} .bin / ${params} .param in app/src/main/assets/models. " +
                    "Run ./scripts/fetch-models.sh first.",
            )
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.09.03"))
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
