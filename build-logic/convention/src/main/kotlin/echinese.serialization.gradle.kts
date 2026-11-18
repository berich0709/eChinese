// 需要 JSON 协议的模块。
plugins {
    id("echinese.kmp")
    id("org.jetbrains.kotlin.plugin.serialization")
}

val catalog = extensions.getByType<VersionCatalogsExtension>().named("libs")

kotlin {
    sourceSets {
        commonMain.dependencies { implementation(catalog.findLibrary("kotlinx-serialization-json").get()) }
    }
}
