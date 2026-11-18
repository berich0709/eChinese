import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.provider.ListProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.TaskAction

/**
 * 模块依赖规则检查（docs/模块设计.md 2.3 的 R1–R7）。
 * edges 的每一项格式为 "from|to|configuration"；sdkHits 为已经判定违规的第三方 SDK 引用。
 */
abstract class CheckModuleRulesTask : DefaultTask() {
    @get:Input abstract val edges: ListProperty<String>
    @get:Input abstract val sdkHits: ListProperty<String>

    @TaskAction
    fun check() {
        val all = edges.get().distinct()
        val problems = all.mapNotNull { line ->
            val (from, to, conf) = line.split("|")
            ModuleRules.violation(from, to)?.let { "$from → $to（$conf）：$it" }
        } + sdkHits.get().map { "$it：R6 第三方 SDK 只能出现在 androidApp" }
        if (problems.isNotEmpty()) {
            throw GradleException("模块依赖规则检查失败：\n" + problems.joinToString("\n") { "  - $it" })
        }
        logger.lifecycle("模块依赖规则检查通过（${all.size} 条项目依赖）")
    }
}

object ModuleRules {
    val sdkGroups = listOf("com.google.firebase", "com.google.android.gms", "com.android.billingclient", "io.sentry", "com.facebook")

    fun layerOf(path: String) = path.trim(':').substringBefore(':')

    /** 返回违规说明；合法时返回 null。 */
    fun violation(from: String, to: String): String? {
        val toLayer = layerOf(to)
        return when (layerOf(from)) {
            "core" -> when {
                toLayer != "core" -> "R5 core 只能依赖 core"
                from == ":core:model" -> "core:model 不能依赖其他模块"
                else -> null
            }
            "engine" -> when {
                toLayer == "interactions" || toLayer == "feature" -> "R2 engine 不能依赖 interactions / feature"
                toLayer == "shell" || toLayer == "androidApp" -> "engine 不能依赖 shell / androidApp"
                from == ":engine:scoring" && to == ":core:designsystem" -> "R4 engine:scoring 不能依赖界面"
                else -> null
            }
            "interactions" -> when (to) {
                ":engine:step", ":core:designsystem", ":core:model" -> null
                else -> "R3 interactions 只能依赖 engine:step、core:designsystem、core:model"
            }
            "feature" -> when (toLayer) {
                "core", "engine" -> null
                "feature" -> "R1 feature 之间不能互相依赖"
                "interactions" -> "R7 只有 shell 可以引用 interactions"
                else -> "feature 只能依赖 core、engine"
            }
            "shell" -> if (toLayer == "androidApp") "shell 不能依赖 androidApp" else null
            "androidApp" -> if (toLayer == "shell" || toLayer == "core") null else "androidApp 只能依赖 shell 与 core"
            else -> "未知的模块层：${layerOf(from)}"
        }
    }
}
