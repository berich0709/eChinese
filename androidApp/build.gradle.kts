plugins { id("echinese.android.app") }

// 推送通道（sop/23）：PUSH_PROVIDER=jpush（国内测试）| fcm（默认，印尼正式）。用产品变体 push，一个包只打一家 SDK，
// 只启用选中的那个变体，所以 assembleDebug / assembleRelease 仍然只出一个包。通道代码与 manifest 分别在 src/fcm、src/jpush。
val pushProvider: String = (rootProject.file("local.properties").takeIf { it.exists() }?.readLines()
    ?.firstOrNull { it.trim().startsWith("PUSH_PROVIDER=") }?.substringAfter("=")?.trim()
    ?: System.getenv("PUSH_PROVIDER") ?: "").ifBlank { "fcm" }
android {
    flavorDimensions += "push"
    productFlavors {
        create("fcm") { dimension = "push"; buildConfigField("String", "PUSH_PROVIDER", "\"fcm\"") }
        create("jpush") { dimension = "push"; buildConfigField("String", "PUSH_PROVIDER", "\"jpush\"") }
    }
}
androidComponents { beforeVariants { it.enable = it.flavorName == pushProvider } }

// 把选课表里的后端课程打进安装包（docs/sop/24 第 9 节）：第一次打开不用先下载。拉取失败时保留上一次的内容，不影响构建。
val bundleLearnContent by tasks.registering(Exec::class) {
    workingDir = rootProject.projectDir
    commandLine("python3", "tools/content/bundle.py")
    isIgnoreExitValue = true
}
tasks.named("preBuild") { dependsOn(bundleLearnContent) }

dependencies {
    implementation(project(":shell"))
    // 本地数据库的 Android 驱动（数据库定义在 core:data）
    implementation(project(":core:data"))
    implementation(libs.sqldelight.android.driver)
    implementation(libs.androidx.activity.compose)
    // 媒体离线预取（CT-8）：图片用与界面同一个 Coil 单例 ImageLoader 预取进磁盘缓存
    implementation(libs.coil.compose)
    // 音视频播放与缓存（sop/26）：ExoPlayer + HLS（后端以后转码自适应码率时不用发版）+ OkHttp 数据源 + Compose 画面
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.datasource.okhttp)
    implementation(libs.media3.ui.compose)
    // 第三方登录与推送（需求池 15 / 17）。没有配置 client id / Firebase 参数时相关功能自动关闭，不影响演示包
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play)
    implementation(libs.googleid)
    "fcmImplementation"(libs.firebase.messaging)
    "jpushImplementation"(libs.jpush)
    "jpushImplementation"(libs.jcore)
    implementation(libs.androidx.fragment)
    // 崩溃上报（BUGLY_APP_ID 为空时不初始化，只保留本地崩溃记录）
    implementation(libs.tencent.bugly)
    testImplementation(kotlin("test-junit"))
}
