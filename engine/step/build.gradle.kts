plugins { id("echinese.compose"); id("echinese.serialization") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":core:model")); api(project(":core:designsystem")); api(project(":core:platform"))
            // 图片加载：只用 Coil 核心库（图片由下载管理器缓存到本地后再加载，不引入网络模块）
            implementation(libs.coil.compose)
        }
    }
}
