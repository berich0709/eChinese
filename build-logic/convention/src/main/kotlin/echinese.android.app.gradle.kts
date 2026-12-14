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
        versionCode = 6
        versionName = "0.6.0"
        // API_BASE_URL 为空时登录走 Mock；API_ORIGIN 是后端 TRUSTED_ORIGINS 里的一项（后端只认 Cookie + 可信 Origin，见 sop/22）。
        // 第三方服务参数来自 local.properties / 环境变量，不进仓库；为空时对应功能关闭（Google 登录按钮不显示、推送不初始化）
        for (key in listOf("API_BASE_URL", "API_ORIGIN", "JPUSH_APPKEY", "COURSE_SLOTS", "GOOGLE_WEB_CLIENT_ID", "FIREBASE_PROJECT_ID", "FIREBASE_APP_ID", "FIREBASE_API_KEY", "FIREBASE_SENDER_ID", "BUGLY_APP_ID")) {
            buildConfigField("String", key, "\"${secret(key)}\"")
        }
    }
    // 只打包真机与模拟器常用的 ABI：第三方 native 库（Bugly）不带 armeabi / x86 32 位，省包体
    defaultConfig { ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") } }
    buildFeatures { buildConfig = true }
    // 极光 SDK 从 manifest 占位符读 AppKey（AppKey 不是密钥；Master Secret 只给后端，不进 App）
    defaultConfig { manifestPlaceholders += mapOf("JPUSH_PKGNAME" to "\${applicationId}", "JPUSH_APPKEY" to secret("JPUSH_APPKEY"), "JPUSH_CHANNEL" to "developer") }
    buildTypes {
        // 数据模式（sop/28 RB-2）：DATA_MODE=demo|real（local.properties / 环境变量）；没配时 debug=demo、release=real
        debug {
            // 开发版与旧版 eChinese（com.echinese.app）共存，互不覆盖
            applicationIdSuffix = ".v2dev"
            buildConfigField("String", "DATA_MODE", "\"${secret("DATA_MODE").ifBlank { "demo" }}\"")
        }
        release {
            buildConfigField("String", "DATA_MODE", "\"${secret("DATA_MODE").ifBlank { "real" }}\"")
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
