plugins { id("echinese.compose") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":core:model"))
            // 日期工具（i18n/Dates.kt）的签名里有 TimeZone，调用方也要能用
            api(libs.kotlinx.datetime)
        }
    }
}
