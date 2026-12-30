import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
    id("com.diffplug.spotless")
}

val appVersionName = "0.2.21"
val appVersionCode = 93

val localProperties =
    Properties().apply {
        val file = rootProject.file("local.properties")
        if (file.isFile) {
            file.inputStream().use(::load)
        }
    }

fun signingProperty(name: String): String? =
    System.getenv(name)
        ?: providers.gradleProperty(name).orNull
        ?: localProperties.getProperty(name)

val releaseStoreFile =
    signingProperty("GIGA_PISAR_RELEASE_STORE_FILE")
val releaseStorePassword =
    signingProperty("GIGA_PISAR_RELEASE_STORE_PASSWORD")
val releaseKeyAlias =
    signingProperty("GIGA_PISAR_RELEASE_KEY_ALIAS")
val releaseKeyPassword =
    signingProperty("GIGA_PISAR_RELEASE_KEY_PASSWORD")

val releaseSigningConfigured =
    listOf(
        releaseStoreFile,
        releaseStorePassword,
        releaseKeyAlias,
        releaseKeyPassword,
    ).all { it != null }

val releaseSigningPartiallyConfigured =
    listOf(
        releaseStoreFile,
        releaseStorePassword,
        releaseKeyAlias,
        releaseKeyPassword,
    ).any { it != null } &&
        !releaseSigningConfigured

check(!releaseSigningPartiallyConfigured) {
    "Release signing is partially configured. " +
        "Set all GIGA_PISAR_RELEASE_* properties or none of them."
}

spotless {
    kotlin {
        target("src/**/*.kt")
        ktlint("1.5.0")
    }
    kotlinGradle {
        target("*.gradle.kts")
        ktlint("1.5.0")
    }
}

android {
    namespace = "ru.gigapisar"
    compileSdk = 36
    defaultConfig {
        applicationId = "ru.pisyagigar"
        minSdk = 24
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
        // Target phone is arm64; keep the APK to that ABI.
        ndk { abiFilters += listOf("arm64-v8a") }
        externalNativeBuild {
            cmake {
                arguments +=
                    listOf(
                        "-DTINYASR_LIB=${layout.buildDirectory.get().asFile}/tinyasr/arm64-v8a/libtinyasr.a",
                        "-DTINYASR_INCLUDE=${rootProject.file("third_party/tinyasr/include")}",
                    )
            }
        }
        // SHA-256 of the signing certificates of our other apps that may share speech recognition
        // (comma-separated). Apps signed with this app's own key are trusted without it.
        buildConfigField("String", "TRUSTED_CERTS", "\"${(signingProperty("GIGA_PISAR_TRUSTED_CERTS") ?: "").replace("\"", "")}\"")
    }

    if (releaseSigningConfigured) {
        signingConfigs {
            create("release") {
                storeFile = file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    // Two shops: the APK from GitHub updates itself; the Play build leaves updates to Google Play,
    // which does not allow apps to install their own updates.
    flavorDimensions += "store"
    productFlavors {
        create("github") {
            dimension = "store"
            buildConfigField("boolean", "SELF_UPDATE", "false")
        }
        create("play") {
            dimension = "store"
            buildConfigField("boolean", "SELF_UPDATE", "false")
        }
    }

    buildTypes {
        debug {
            // -PdebugIdSuffix=.dev installs the debug build next to the released app (their
            // signatures differ, so one cannot replace the other). Empty by default.
            providers.gradleProperty("debugIdSuffix").orNull?.let { applicationIdSuffix = it }
        }
        release {
            if (releaseSigningConfigured) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        aidl = false
        buildConfig = true
        shaders = false
    }
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
        }
    }
    ndkVersion = "27.2.12479018"

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    jvmToolchain(17)
}

val tinyasrRoot = rootProject.file("third_party/tinyasr")
val tinyasrLib = layout.buildDirectory.file("tinyasr/arm64-v8a/libtinyasr.a")

tasks.register("buildTinyasrArm64") {
    notCompatibleWithConfigurationCache("Runs cargo to build the TinyASR static library")
    outputs.file(tinyasrLib)
    doLast {
        val sdk = System.getenv("ANDROID_HOME") ?: System.getenv("ANDROID_SDK_ROOT") ?: "/opt/android-sdk"
        val ndk = File(sdk, "ndk/27.2.12479018")
        val bin = File(ndk, "toolchains/llvm/prebuilt/linux-x86_64/bin")
        val clang = File(bin, "aarch64-linux-android24-clang")
        val process =
            ProcessBuilder("cargo", "build", "--release", "--features", "c-api", "--target", "aarch64-linux-android")
                .directory(tinyasrRoot)
                .inheritIO()
                .apply {
                    environment()["CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER"] = clang.absolutePath
                    environment()["CC_aarch64-linux-android"] = clang.absolutePath
                    environment()["AR_aarch64-linux-android"] = File(bin, "llvm-ar").absolutePath
                }.start()
        check(process.waitFor() == 0) { "TinyASR Android build failed" }
        val dest = tinyasrLib.get().asFile
        dest.parentFile.mkdirs()
        File(tinyasrRoot, "target/aarch64-linux-android/release/libtinyasr.a").copyTo(dest, overwrite = true)
    }
}

tasks.configureEach {
    if (name.contains("CMake") || name.contains("externalNative") || name == "preBuild") {
        dependsOn("buildTinyasrArm64")
    }
}

tasks.matching { it.name == "assembleGithubRelease" }.configureEach {
    notCompatibleWithConfigurationCache(
        "Renames the generated APK after the release task completes",
    )
    doLast {
        val apkDirectory =
            layout.buildDirectory
                .dir("outputs/apk/github/release")
                .get()
                .asFile
        val defaultApk =
            apkDirectory.resolve("app-github-release.apk")
        val unsignedApk =
            apkDirectory.resolve("app-github-release-unsigned.apk")
        val namedApk =
            apkDirectory.resolve("pisya-gigar-v$appVersionName-release.apk")
        val sourceApk =
            when {
                defaultApk.isFile -> defaultApk
                unsignedApk.isFile -> unsignedApk
                else -> null
            }

        if (sourceApk != null && sourceApk != namedApk) {
            check(sourceApk.renameTo(namedApk)) {
                "Could not rename ${sourceApk.name} to ${namedApk.name}"
            }
        }
    }
}

dependencies {
    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)

    // Core Android dependencies
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    // Arch Components
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // Compose
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation("androidx.compose.material:material-icons-extended:1.7.8")

    // Tooling
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Navigation
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)

    implementation("androidx.datastore:datastore-preferences:1.2.1")
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.30.0")

    testImplementation(libs.junit)
}
