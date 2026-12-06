import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

val keystoreProps = Properties().apply {
    val propsFile = rootProject.file("keystore.properties")
    if (propsFile.isFile) {
        propsFile.inputStream().use(::load)
    }
}

fun signingProp(envKey: String, propKey: String): String? =
    System.getenv(envKey)?.takeIf { it.isNotBlank() }
        ?: keystoreProps.getProperty(propKey)?.takeIf { it.isNotBlank() }

val releaseKeystorePath = signingProp("BUYLIST_KEYSTORE_PATH", "storeFile")
val releaseKeystorePassword = signingProp("BUYLIST_KEYSTORE_PASSWORD", "storePassword")
val releaseKeyAlias = signingProp("BUYLIST_KEY_ALIAS", "keyAlias")
val releaseKeyPassword = signingProp("BUYLIST_KEY_PASSWORD", "keyPassword")
val hasReleaseSigning = !releaseKeystorePath.isNullOrBlank() &&
    !releaseKeystorePassword.isNullOrBlank() &&
    !releaseKeyAlias.isNullOrBlank() &&
    !releaseKeyPassword.isNullOrBlank() &&
    file(releaseKeystorePath).isFile

val hostOsName = System.getProperty("os.name").lowercase()
val hostOsArch = System.getProperty("os.arch").lowercase()
val hostRustRuntime = when {
    hostOsName.contains("win") -> "win32-x86-64" to ":core-ffi:jarJvmRustRuntimeWindowsX64Debug"
    hostOsName.contains("mac") && (hostOsArch.contains("aarch64") || hostOsArch.contains("arm64")) ->
        "darwin-aarch64" to ":core-ffi:jarJvmRustRuntimeMacOSArm64Debug"
    hostOsName.contains("mac") -> "darwin-x86-64" to ":core-ffi:jarJvmRustRuntimeMacOSX64Debug"
    hostOsArch.contains("aarch64") || hostOsArch.contains("arm64") ->
        "linux-aarch64" to ":core-ffi:jarJvmRustRuntimeLinuxArm64Debug"
    else -> "linux-x86-64" to ":core-ffi:jarJvmRustRuntimeLinuxX64Debug"
}

android {
    namespace = "com.buylist.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.buylist.app"
        minSdk = 26
        targetSdk = 35
        versionCode = (findProperty("buylistVersionCode") as? String)?.toIntOrNull() ?: 1
        versionName = (findProperty("buylistVersionName") as? String)?.takeIf { it.isNotBlank() } ?: "0.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseKeystorePath!!)
                storePassword = releaseKeystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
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
        buildConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    lint {
        disable += "NullSafeMutableLiveData"
    }
}

dependencies {
    implementation(project(":core-ffi"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.jna.aar) {
        artifact {
            type = "aar"
        }
    }

    testImplementation(libs.junit)
    testImplementation(libs.jna)
    testRuntimeOnly(
        files(rootProject.project(":core-ffi").layout.buildDirectory.file("libs/core-ffi-${hostRustRuntime.first}-debug.jar")) {
            builtBy(hostRustRuntime.second)
        },
    )
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.androidx.sqlite.bundled)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core.ktx)
}
