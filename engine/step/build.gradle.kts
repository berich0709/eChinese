plugins { id("echinese.compose"); id("echinese.serialization") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":core:model")); api(project(":core:designsystem")); api(project(":core:platform"))
            // 图片加载：Coil + Ktor 网络模块（后端课程图片直接按 URL 加载，Coil 自带内存 / 磁盘缓存；12-10 产品决定）
            api(libs.coil.compose)
            implementation(libs.coil.network.ktor3)
        }
    }
}
