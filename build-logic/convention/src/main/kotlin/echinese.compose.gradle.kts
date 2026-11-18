// 带界面的模块：在 echinese.kmp 基础上加 Compose Multiplatform。
plugins {
    id("echinese.kmp")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
    id("io.github.takahirom.roborazzi")
}

val catalog = extensions.getByType<VersionCatalogsExtension>().named("libs")
fun library(name: String) = catalog.findLibrary(name).get()

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(library("compose-runtime"))
            implementation(library("compose-foundation"))
            implementation(library("compose-ui"))
        }
        jvmTest.dependencies {
            implementation(compose.desktop.currentOs)
            implementation(library("compose-ui-test"))
            implementation(library("roborazzi-compose-desktop"))
        }
    }
}

// skiko（桌面截图测试的原生图形库）默认解压到 ~/.skiko 并加文件锁；DeepSeek 的沙箱里那里不可写。
// 统一放到工程根目录 build/ 下（每个工作区一份，沙箱内可写），沙箱内外行为一致。
val skikoDataDir = rootProject.layout.buildDirectory.dir("skiko-data")
tasks.withType<Test>().configureEach {
    val dir = skikoDataDir.get().asFile
    doFirst { dir.mkdirs() }
    systemProperty("skiko.data.path", dir.absolutePath)
}
