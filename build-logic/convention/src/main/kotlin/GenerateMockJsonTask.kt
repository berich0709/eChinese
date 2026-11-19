import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File

/**
 * 把 Mock / 示例 JSON 生成为 Kotlin 常量（MockJson.files），运行时不需要读文件。
 * 输入目录里的每个 .json 以「相对路径」为键，例如 "course/tree.json"。
 */
abstract class GenerateMockJsonTask : DefaultTask() {
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @get:Input abstract val packageName: Property<String>

    @get:OutputDirectory abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val entries = sortedMapOf<String, String>()
        sources.files.filter { it.isDirectory }.forEach { root ->
            root.walkTopDown().filter { it.isFile && it.extension == "json" }.forEach { f ->
                entries[f.relativeTo(root).invariantSeparatorsPath] = f.readText()
            }
        }
        val pkg = packageName.get()
        val out = outputDir.get().asFile.resolve(pkg.replace('.', '/')).apply { mkdirs() }
        // JVM 单个字符串常量上限 64KB（按修改版 UTF-8 计，中文 3 字节）：长文件切块，运行时拼接
        val body = entries.entries.joinToString(",\n") { (k, v) ->
            val chunks = v.chunked(15_000).joinToString(", ") { "\"\"\"" + it.replace("$", "\${'$'}") + "\"\"\"" }
            "        \"$k\" to listOf($chunks).joinToString(\"\")"
        }
        File(out, "MockJson.kt").writeText(
            """
            |// 自动生成，请勿手改。来源：core/model 的协议示例 + core/data/mock。
            |package $pkg
            |
            |internal object MockJson {
            |    val files: Map<String, String> = mapOf(
            |$body,
            |    )
            |
            |    operator fun get(path: String): String = files[path] ?: error("找不到 Mock 数据：${'$'}path")
            |}
            |""".trimMargin(),
        )
    }
}
