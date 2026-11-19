plugins {
    id("echinese.serialization")
    id("app.cash.sqldelight")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":core:model"))
            implementation(project(":core:platform"))
            // 本地数据库（模块设计 6.1）；驱动由壳传入：Android 用 android-driver，测试用 JVM sqlite-driver
            api(libs.sqldelight.runtime)
            implementation(libs.sqldelight.coroutines)
            // 学习统计按设备时区算「今天」与连续天数
            implementation(libs.kotlinx.datetime)
        }
        jvmTest.dependencies {
            implementation(libs.sqldelight.sqlite.driver)
        }
        commonMain { kotlin.srcDir(layout.buildDirectory.dir("generated/mock/commonMain/kotlin")) }
    }
}

// Mock 数据：协议示例（core:model）+ 仅 Mock 使用的数据（core/data/mock），生成为 Kotlin 常量。
val generateMockJson = tasks.register<GenerateMockJsonTask>("generateMockJson") {
    sources.from(rootProject.file("core/model/src/commonTest/resources"), file("mock"))
    packageName.set("com.echinese.core.data.mock")
    outputDir.set(layout.buildDirectory.dir("generated/mock/commonMain/kotlin"))
}
tasks.matching { it.name.startsWith("compile") && it.name.contains("Kotlin") || it.name == "compileAndroidMain" }
    .configureEach { dependsOn(generateMockJson) }

sqldelight {
    databases {
        create("EchineseDb") {
            packageName.set("com.echinese.core.data.db")
            // 表结构只做加法：内容以 JSON 列存储，新增题型不需要迁移
            verifyMigrations.set(false)
        }
    }
}
