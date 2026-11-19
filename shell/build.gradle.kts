plugins { id("echinese.compose"); id("echinese.serialization") }

// shell 是唯一可以同时引用 interactions 和 feature 的模块（规则 R7）。
kotlin {
    sourceSets {
        commonMain.dependencies {
            listOf(
                ":core:model", ":core:data", ":core:designsystem", ":core:platform",
                ":engine:step", ":engine:scoring", ":engine:lesson", ":engine:exam",
                ":interactions:objective", ":interactions:cards", ":interactions:speaking",
                ":feature:account", ":feature:learn", ":feature:practice", ":feature:exam",
                ":feature:class", ":feature:commerce", ":feature:profile", ":feature:ai",
            ).forEach { api(project(it)) }
        }
        // 整机测试用内存 SQLite 验证「重启后数据还在」
        jvmTest.dependencies { implementation(libs.sqldelight.sqlite.driver) }
    }
}
