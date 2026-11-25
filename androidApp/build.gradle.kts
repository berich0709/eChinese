plugins { id("echinese.android.app") }

dependencies {
    implementation(project(":shell"))
    // 本地数据库的 Android 驱动（数据库定义在 core:data）
    implementation(project(":core:data"))
    implementation(libs.sqldelight.android.driver)
    implementation(libs.androidx.activity.compose)
    // 第三方登录与推送（需求池 15 / 17）。没有配置 client id / Firebase 参数时相关功能自动关闭，不影响演示包
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play)
    implementation(libs.googleid)
    implementation(libs.firebase.messaging)
    implementation(libs.androidx.fragment)
    // 崩溃上报（BUGLY_APP_ID 为空时不初始化，只保留本地崩溃记录）
    implementation(libs.tencent.bugly)
    testImplementation(kotlin("test-junit"))
}
