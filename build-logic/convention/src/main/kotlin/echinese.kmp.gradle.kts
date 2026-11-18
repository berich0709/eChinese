// 纯 Kotlin 多平台模块的基础约定：Android + JVM（单测、截图测试）+ iOS（-Pechinese.ios=true 时）。
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
}

val catalog = extensions.getByType<VersionCatalogsExtension>().named("libs")
fun version(name: String) = catalog.findVersion(name).get().requiredVersion
fun library(name: String) = catalog.findLibrary(name).get()

// :feature:class → com.echinese.feature.classroom（class 是 Kotlin 关键字）
val moduleNamespace = "com.echinese." + path.trim(':').split(':')
    .joinToString(".") { if (it == "class") "classroom" else it }

kotlin {
    jvmToolchain(17)
    androidLibrary {
        namespace = moduleNamespace
        compileSdk { version = release(version("android-compileSdk").toInt()) { minorApiLevel = version("android-compileSdkMinor").toInt() } }
        minSdk = version("android-minSdk").toInt()
    }
    jvm()
    if (providers.gradleProperty("echinese.ios").orNull == "true") {
        iosArm64()
        iosSimulatorArm64()
    }
    sourceSets {
        commonMain.dependencies { implementation(library("kotlinx-coroutines-core")) }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(library("kotlinx-coroutines-test"))
        }
    }
}
