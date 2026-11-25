// Android 壳：只放 Application、Activity 和第三方 SDK 的实现。
import java.util.Properties
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val catalog = extensions.getByType<VersionCatalogsExtension>().named("libs")
fun version(name: String) = catalog.findVersion(name).get().requiredVersion

/** local.properties（不进仓库）或环境变量里的第三方参数；都没有时为空串。 */
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun secret(key: String): String = (localProps.getProperty(key) ?: System.getenv(key) ?: "").trim()

android {
    namespace = "com.echinese.app"
    compileSdk { version = release(version("android-compileSdk").toInt()) { minorApiLevel = version("android-compileSdkMinor").toInt() } }
    defaultConfig {
        applicationId = "com.echinese.app"
        minSdk = version("android-minSdk").toInt()
        targetSdk = version("android-targetSdk").toInt()
        // 每次发版（docs/发版说明.md）同时改这两行：versionCode 递增，versionName 与 git 标签一致
        versionCode = 4
        versionName = "0.4.0"
        // 第三方服务参数来自 local.properties / 环境变量，不进仓库；为空时对应功能关闭（Google 登录按钮不显示、推送不初始化）
        for (key in listOf("GOOGLE_WEB_CLIENT_ID", "FIREBASE_PROJECT_ID", "FIREBASE_APP_ID", "FIREBASE_API_KEY", "FIREBASE_SENDER_ID")) {
            buildConfigField("String", key, "\"${secret(key)}\"")
        }
    }
    buildFeatures { buildConfig = true }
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
