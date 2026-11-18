package com.echinese.core.model

/** 读取 commonTest/resources 下的示例 JSON（协议契约）。 */
object Samples {
    fun text(path: String): String =
        requireNotNull(Samples::class.java.classLoader.getResource(path)) { "找不到示例：$path" }.readText()

    fun list(dir: String): List<String> =
        requireNotNull(Samples::class.java.classLoader.getResource(dir)) { "找不到目录：$dir" }
            .let { java.io.File(it.toURI()).listFiles().orEmpty().filter { f -> f.name.endsWith(".json") }.map { f -> "$dir/${f.name}" }.sorted() }
}
