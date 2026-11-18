plugins { id("echinese.serialization") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":core:model"))
            implementation(project(":core:platform"))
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
