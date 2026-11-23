// Android 壳：只放 Application、Activity 和第三方 SDK 的实现。
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val catalog = extensions.getByType<VersionCatalogsExtension>().named("libs")
fun version(name: String) = catalog.findVersion(name).get().requiredVersion

android {
    namespace = "com.echinese.app"
    compileSdk { version = release(version("android-compileSdk").toInt()) { minorApiLevel = version("android-compileSdkMinor").toInt() } }
    defaultConfig {
        applicationId = "com.echinese.app"
        minSdk = version("android-minSdk").toInt()
        targetSdk = version("android-targetSdk").toInt()
        // 每次发版（docs/发版说明.md）同时改这两行：versionCode 递增，versionName 与 git 标签一致
        versionCode = 3
        versionName = "0.3.0"
    }
    buildTypes {
        debug {
            // 开发版与旧版 eChinese（com.echinese.app）共存，互不覆盖
            applicationIdSuffix = ".v2dev"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin { jvmToolchain(17) }
