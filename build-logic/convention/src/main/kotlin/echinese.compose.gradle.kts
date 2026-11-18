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
