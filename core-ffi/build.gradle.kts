import gobley.gradle.cargo.dsl.jvm
import gobley.gradle.rust.targets.RustWindowsTarget
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.atomicfu)
    alias(libs.plugins.gobley.cargo)
    alias(libs.plugins.gobley.uniffi)
}

android {
    namespace = "com.buylist.coreffi"
    compileSdk = 35
    ndkVersion = "29.0.14206865"

    defaultConfig {
        minSdk = 26
        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    androidTarget {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }
    jvm()
}

cargo {
    packageDirectory = rootProject.layout.projectDirectory.dir("buylist-core")
    builds.jvm {
        androidUnitTest = (rustTarget == RustWindowsTarget.X64)
    }
}

uniffi {
    generateFromLibrary {
        namespace = "buylist_core"
    }
}
