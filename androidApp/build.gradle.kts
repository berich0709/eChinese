plugins { id("echinese.android.app") }

dependencies {
    implementation(project(":shell"))
    // 本地数据库的 Android 驱动（数据库定义在 core:data）
    implementation(project(":core:data"))
    implementation(libs.sqldelight.android.driver)
    implementation(libs.androidx.activity.compose)
    testImplementation(kotlin("test-junit"))
}
