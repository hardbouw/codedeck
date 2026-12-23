import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

// Signing follows Toolify and DroidDeck: values come from the git-ignored
// android/local.properties (or environment variables). The keystore never lives in this repo.
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun propOrEnv(name: String): String? = localProps.getProperty(name) ?: System.getenv(name)

// Version code = number of commits, so every new build can replace the installed one.
// No fallback: a build with version code 1 could not update the app, and uninstalling
// would wipe the history. Set CODEDECK_VERSION_CODE when building outside a git checkout.
val gitCommitCount: Int? = runCatching {
    providers.exec { commandLine("git", "rev-list", "--count", "HEAD") }.standardOutput.asText.get().trim().toInt()
}.getOrNull()
val codedeckVersionCode: Int = propOrEnv("CODEDECK_VERSION_CODE")?.toInt() ?: gitCommitCount
    ?: throw GradleException(
        "No version code: `git rev-list --count HEAD` failed and CODEDECK_VERSION_CODE is not set."
    )

android {
    namespace = "za.co.hbit.codedeck"
    compileSdk = 37

    defaultConfig {
        applicationId = "za.co.hbit.codedeck"
        minSdk = 26
        targetSdk = 37
        versionCode = codedeckVersionCode
        versionName = "1.1.1"
        // Phones only: leaves the x86 copies of ML Kit and CameraX out of the APK.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    androidResources {
        // The app ships English and Afrikaans only.
        localeFilters += listOf("en", "af")
    }

    signingConfigs {
        create("release") {
            val storeFilePath = propOrEnv("TOOLIFY_ANDROID_KEYSTORE_FILE")
            val storePassword = propOrEnv("TOOLIFY_ANDROID_KEYSTORE_PASSWORD")
            val keyAlias = propOrEnv("TOOLIFY_ANDROID_KEY_ALIAS")
            val keyPassword = propOrEnv("TOOLIFY_ANDROID_KEY_PASSWORD")
            if (!storeFilePath.isNullOrBlank() && !storePassword.isNullOrBlank() &&
                !keyAlias.isNullOrBlank() && !keyPassword.isNullOrBlank()
            ) {
                storeFile = file(storeFilePath)
                this.storePassword = storePassword
                this.keyAlias = keyAlias
                this.keyPassword = keyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            val releaseSigning = signingConfigs.getByName("release")
            if (releaseSigning.storeFile != null) {
                signingConfig = releaseSigning
            } else if (gradle.startParameter.taskNames.any { it.contains("Release", ignoreCase = true) }) {
                throw GradleException(
                    "Release signing not configured. Set TOOLIFY_ANDROID_KEYSTORE_FILE/PASSWORD/KEY_ALIAS/KEY_PASSWORD " +
                        "in android/local.properties (see README.md)."
                )
            }
        }
        debug {
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures { compose = true }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.09.00")
    implementation(composeBom)
    implementation(project(":about"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.appcompat:appcompat:1.8.0")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")

    implementation("androidx.camera:camera-camera2:1.6.2")
    implementation("androidx.camera:camera-lifecycle:1.6.2")
    implementation("androidx.camera:camera-view:1.6.2")
    implementation("com.google.mlkit:barcode-scanning:17.3.0")
    // Second reader for codes ML Kit misses (see scan/Decoder.kt).
    implementation("io.github.zxing-cpp:android:3.2.1")
    implementation("com.google.zxing:core:3.5.4")

    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")
    implementation("androidx.datastore:datastore-preferences:1.3.0")

    testImplementation("junit:junit:4.13.2")
}
